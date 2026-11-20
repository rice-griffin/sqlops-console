package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import org.springframework.stereotype.Component;

/** 大表 DDL 需要评估执行方式，避免长时间锁表。 */
@Component
public class LargeTableChangeRule implements AuditRule {

    private final SqlOpsProperties properties;

    public LargeTableChangeRule(SqlOpsProperties properties) {
        this.properties = properties;
    }

    @Override
    public String code() { return "LARGE_TABLE_CHANGE"; }

    @Override
    public String name() { return "大表变更评估"; }

    @Override
    public AuditFinding check(AuditContext context) {
        long threshold = properties.getAudit().getLargeTableThreshold();
        if (context.sqlType() == SqlType.DDL && context.estimatedRows() > threshold) {
            return AuditFinding.warn(code(), name(),
                    context.table() + " 预估 " + context.estimatedRows() + " 行，超过阈值 "
                            + threshold + "，建议走在线变更并避开业务高峰");
        }
        return AuditFinding.pass(code(), name(), "表规模检查通过");
    }
}
