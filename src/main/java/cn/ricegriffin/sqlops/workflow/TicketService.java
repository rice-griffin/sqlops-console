package cn.ricegriffin.sqlops.workflow;

import cn.ricegriffin.sqlops.alert.SelfHealingService;
import cn.ricegriffin.sqlops.audit.*;
import cn.ricegriffin.sqlops.common.BusinessException;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.datasource.DataSourceType;
import cn.ricegriffin.sqlops.datasource.ExecutionResult;
import cn.ricegriffin.sqlops.datasource.SqlExecutor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * 工单主流程：审核 -> 落库 -> 采集快照 -> 异步执行 -> 生成回滚语句。
 * 执行阶段放在独立线程池，避免长事务占满 Web 请求线程。
 */
@Service
public class TicketService {

    private final SqlAuditEngine auditEngine;
    private final SqlExecutor sqlExecutor;
    private final DataSourceRegistry registry;
    private final SqlTicketMapper mapper;
    private final Executor opsExecutor;
    private final SelfHealingService selfHealingService;

    public TicketService(SqlAuditEngine auditEngine,
                         SqlExecutor sqlExecutor,
                         DataSourceRegistry registry,
                         SqlTicketMapper mapper,
                         @Qualifier("opsExecutor") Executor opsExecutor,
                         SelfHealingService selfHealingService) {
        this.auditEngine = auditEngine;
        this.sqlExecutor = sqlExecutor;
        this.registry = registry;
        this.mapper = mapper;
        this.opsExecutor = opsExecutor;
        this.selfHealingService = selfHealingService;
    }

    /** 只返回审核结论，不落库、不执行。 */
    public AuditResult preview(TicketSubmitRequest request) {
        return auditEngine.audit(buildContext(request));
    }

    public SqlTicket submit(TicketSubmitRequest request) {
        List<String> statements = SqlStatementParser.splitStatements(request.sql());
        if (statements.isEmpty()) {
            throw new BusinessException("SQL 内容为空");
        }
        AuditContext context = buildContext(request, statements.size());
        AuditResult result = auditEngine.audit(context);

        SqlTicket ticket = new SqlTicket();
        ticket.setDatasource(request.datasource());
        ticket.setSqlText(SqlStatementParser.normalize(request.sql()));
        ticket.setSqlType(context.sqlType().name());
        ticket.setTargetTable(context.table());
        ticket.setRiskLevel(result.maxRisk().name());
        ticket.setAuditSummary(result.summary());
        ticket.setApplicant(request.applicant());
        ticket.setAffectedRows(0L);
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setStatus(result.approved()
                ? TicketStatus.APPROVED.name()
                : TicketStatus.REJECTED.name());
        mapper.insert(ticket);
        return ticket;
    }

    public List<SqlTicket> recent() {
        return mapper.listRecent();
    }

    public SqlTicket find(long id) {
        SqlTicket ticket = mapper.findById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在：" + id);
        }
        return ticket;
    }

    public CompletableFuture<ExecutionResult> executeAsync(long ticketId) {
        return CompletableFuture.supplyAsync(() -> execute(ticketId), opsExecutor);
    }

    private ExecutionResult execute(long ticketId) {
        SqlTicket ticket = find(ticketId);
        if (!TicketStatus.APPROVED.name().equals(ticket.getStatus())) {
            throw new BusinessException("只有审核通过的工单才能执行，当前状态：" + ticket.getStatus());
        }
        if (selfHealingService.isPaused(ticket.getDatasource())) {
            throw new BusinessException("数据源处于告警自愈暂停期，暂不允许执行变更："
                    + ticket.getDatasource());
        }
        mapper.updateStatus(ticketId, TicketStatus.EXECUTING.name());

        String rollbackSql = buildRollbackSql(ticket);
        mapper.updateRollbackSql(ticketId, rollbackSql);

        ExecutionResult result = sqlExecutor.execute(ticket.getDatasource(), ticket.getSqlText());
        mapper.updateExecution(ticketId,
                result.success() ? TicketStatus.SUCCEEDED.name() : TicketStatus.FAILED.name(),
                result.affectedRows(),
                result.success() ? null : result.message(),
                LocalDateTime.now());
        return result;
    }

    /** 执行已保存的回滚语句，并把工单状态置为已回滚。 */
    public ExecutionResult rollback(long ticketId) {
        SqlTicket ticket = find(ticketId);
        if (ticket.getRollbackSql() == null || ticket.getRollbackSql().startsWith("--")) {
            throw new BusinessException("该工单没有可执行的回滚语句");
        }
        List<String> statements = SqlStatementParser.splitStatements(ticket.getRollbackSql());
        long totalRows = 0L;
        long totalElapsed = 0L;
        for (String statement : statements) {
            ExecutionResult step = sqlExecutor.execute(ticket.getDatasource(), statement);
            if (!step.success()) {
                return step;
            }
            totalRows += step.affectedRows();
            totalElapsed += step.elapsedMs();
        }
        mapper.updateStatus(ticketId, TicketStatus.ROLLED_BACK.name());
        return new ExecutionResult(true, totalRows, totalElapsed, "回滚完成，共执行 " + statements.size() + " 条语句");
    }

    private String buildRollbackSql(SqlTicket ticket) {
        SqlType type;
        try {
            type = SqlType.valueOf(ticket.getSqlType());
        } catch (IllegalArgumentException e) {
            return RollbackSqlGenerator.DDL_NOTICE;
        }
        if (type == SqlType.DDL || type == SqlType.OTHER || type == SqlType.SELECT) {
            return RollbackSqlGenerator.DDL_NOTICE;
        }
        List<Map<String, Object>> snapshot = captureBeforeImage(ticket);
        if (snapshot.isEmpty()) {
            return RollbackSqlGenerator.EMPTY_NOTICE;
        }
        List<String> statements = RollbackSqlGenerator.buildRollback(
                type, ticket.getTargetTable(), "id", snapshot);
        return statements.isEmpty()
                ? RollbackSqlGenerator.EMPTY_NOTICE
                : String.join(";\n", statements) + ";";
    }

    /** 用原语句的 WHERE 片段回查变更前数据；只取前 5000 行，避免快照本身拖垮实例。 */
    private List<Map<String, Object>> captureBeforeImage(SqlTicket ticket) {
        String sql = ticket.getSqlText();
        int whereIndex = sql.toUpperCase().indexOf(" WHERE ");
        if (whereIndex < 0 || ticket.getTargetTable() == null || ticket.getTargetTable().isBlank()) {
            return List.of();
        }
        String condition = sql.substring(whereIndex).trim()
                .replaceAll("(?i)\\s+ORDER\\s+BY.*$", "")
                .replaceAll("(?i)\\s+LIMIT\\s+\\d+.*$", "");
        String snapshotSql = "SELECT * FROM " + ticket.getTargetTable()
                + " " + condition + " LIMIT 5000";
        return sqlExecutor.query(ticket.getDatasource(), snapshotSql);
    }

    private AuditContext buildContext(TicketSubmitRequest request) {
        List<String> statements = SqlStatementParser.splitStatements(request.sql());
        return buildContext(request, statements.size());
    }

    private AuditContext buildContext(TicketSubmitRequest request, int statementCount) {
        List<String> statements = SqlStatementParser.splitStatements(request.sql());
        String first = statements.isEmpty() ? "" : statements.get(0);
        String sql = SqlStatementParser.normalize(request.sql());
        SqlType sqlType = SqlStatementParser.detect(first);
        String table = SqlStatementParser.extractTable(first);
        DataSourceType sourceType = registry.typeOf(request.datasource());
        long estimatedRows = estimate(request.datasource(), first, table, sqlType);
        return new AuditContext(request.datasource(), sourceType, sql,
                sqlType, table, estimatedRows, statementCount);
    }

    private long estimate(String datasource, String statement, String table, SqlType sqlType) {
        if (statement.isBlank() || sqlType == SqlType.INSERT || sqlType == SqlType.OTHER) {
            return 0L;
        }
        try {
            return sqlExecutor.estimateAffectedRows(datasource, statement, table);
        } catch (RuntimeException e) {
            // 目标库不可达时不影响审核规则链本身的执行
            return 0L;
        }
    }
}
