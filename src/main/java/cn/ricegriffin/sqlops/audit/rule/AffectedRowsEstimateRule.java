package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import org.springframework.stereotype.Component;

/** DML 影响行数过大时要求分批执行，减小锁范围与回滚代价。 */
@Component
public class AffectedRowsEstimateRule implements AuditRule {

    private final SqlOpsProperties properties;

    public AffectedRowsEstimateRule(SqlOpsProperties properties) {
        this.properties = properties;
    }

    @Override
    public String code() { return "AFFECTED_ROWS"; }

    @Override
    public String name() { return "影响行数评估"; }

    @Override
    public AuditFinding check(AuditContext context) {
        long threshold = properties.getAudit().getAffectedRowsThreshold();
        boolean isWrite = context.sqlType() == SqlType.UPDATE
                || context.sqlType() == SqlType.DELETE
                || context.sqlType() == SqlType.INSERT;
        if (isWrite && context.estimatedRows() > threshold) {
            return AuditFinding.warn(code(), name(),
                    "预估影响 " + context.estimatedRows() + " 行，超过阈值 " + threshold + "，建议分批提交");
        }
        return AuditFinding.pass(code(), name(), "影响行数检查通过");
    }
}
