package cn.ricegriffin.sqlops.audit;

import cn.ricegriffin.sqlops.audit.rule.*;
import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import cn.ricegriffin.sqlops.datasource.DataSourceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlAuditEngineTest {

    private SqlAuditEngine engine;
    private SqlOpsProperties properties;

    @BeforeEach
    void setUp() {
        properties = new SqlOpsProperties();
        engine = new SqlAuditEngine(List.of(
                new DmlWhereRequiredRule(),
                new DangerousStatementRule(),
                new DdlNamingRule(),
                new LargeTableChangeRule(properties),
                new AffectedRowsEstimateRule(properties),
                new SelectLimitRule(properties)));
    }

    private AuditContext context(String sql, SqlType type, String table, long rows, int statements) {
        return new AuditContext("local-mysql", DataSourceType.MYSQL,
                SqlStatementParser.normalize(sql), type, table, rows, statements);
    }

    @Test
    void 无WHERE的UPDATE被拦截() {
        AuditResult result = engine.audit(context(
                "UPDATE t_order SET status = 1", SqlType.UPDATE, "t_order", 10, 1));
        assertFalse(result.approved());
        assertEquals(RiskLevel.BLOCK, result.maxRisk());
        assertTrue(result.findings().stream().anyMatch(f ->
                "DML_WHERE_REQUIRED".equals(f.code()) && f.level() == RiskLevel.BLOCK));
        assertTrue(result.summary().contains("缺少 WHERE"));
    }

    @Test
    void 多条语句拼接被拦截() {
        AuditResult result = engine.audit(context(
                "UPDATE t_order SET status = 1 WHERE id = 1; DELETE FROM t_order WHERE id = 2",
                SqlType.UPDATE, "t_order", 2, 2));
        assertFalse(result.approved());
        assertTrue(result.findings().stream().anyMatch(f ->
                "DANGEROUS_STATEMENT".equals(f.code()) && !f.passed()));
    }

    @Test
    void 不可逆DDL被拦截() {
        AuditResult result = engine.audit(context(
                "DROP TABLE t_order", SqlType.DDL, "t_order", 0, 1));
        assertFalse(result.approved());
        assertTrue(result.summary().contains("不可逆操作"));
    }

    @Test
    void 新列命名不规范被拦截而缺少注释只是警告() {
        AuditResult blocked = engine.audit(context(
                "ALTER TABLE t_order ADD COLUMN UserMemo varchar(200)",
                SqlType.DDL, "t_order", 10, 1));
        assertFalse(blocked.approved());

        AuditResult warned = engine.audit(context(
                "ALTER TABLE t_order ADD COLUMN user_memo varchar(200)",
                SqlType.DDL, "t_order", 10, 1));
        assertTrue(warned.approved());
        assertEquals(RiskLevel.WARN, warned.maxRisk());
        assertTrue(warned.findings().stream().anyMatch(f ->
                "DDL_NAMING".equals(f.code()) && f.level() == RiskLevel.WARN));
    }

    @Test
    void 大表变更与影响行数过大给出警告() {
        AuditResult result = engine.audit(context(
                "ALTER TABLE t_order ADD COLUMN user_memo varchar(200) COMMENT '备注'",
                SqlType.DDL, "t_order", 2_000_000L, 1));
        assertTrue(result.approved());
        assertEquals(RiskLevel.WARN, result.maxRisk());
        assertTrue(result.findings().stream().anyMatch(f ->
                "LARGE_TABLE_CHANGE".equals(f.code()) && !f.passed()));
    }

    @Test
    void 合规语句全部通过() {
        AuditResult result = engine.audit(context(
                "UPDATE t_order SET status = 1 WHERE id = 1001",
                SqlType.UPDATE, "t_order", 1, 1));
        assertTrue(result.approved());
        assertEquals(RiskLevel.INFO, result.maxRisk());
        assertEquals(6, result.findings().size());
        assertTrue(result.findings().stream().allMatch(AuditFinding::passed));
    }

    @Test
    void 规则清单顺序稳定且完整() {
        assertEquals(List.of("AFFECTED_ROWS", "DANGEROUS_STATEMENT", "DDL_NAMING",
                        "DML_WHERE_REQUIRED", "LARGE_TABLE_CHANGE", "SELECT_LIMIT"),
                engine.ruleCodes());
    }
}
