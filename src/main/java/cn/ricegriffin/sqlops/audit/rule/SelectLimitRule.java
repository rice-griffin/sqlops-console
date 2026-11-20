package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import org.springframework.stereotype.Component;

/** 大表查询未加 LIMIT 时给出提示，防止控制台查询拖垮实例。 */
@Component
public class SelectLimitRule implements AuditRule {

    private final SqlOpsProperties properties;

    public SelectLimitRule(SqlOpsProperties properties) {
        this.properties = properties;
    }

    @Override
    public String code() { return "SELECT_LIMIT"; }

    @Override
    public String name() { return "查询范围限制"; }

    @Override
    public AuditFinding check(AuditContext context) {
        long threshold = properties.getAudit().getSelectLimitThreshold();
        if (context.sqlType() == SqlType.SELECT
                && !SqlStatementParser.hasLimit(context.sql())
                && context.estimatedRows() > threshold) {
            return AuditFinding.warn(code(), name(),
                    "目标表预估 " + context.estimatedRows() + " 行且未加 LIMIT，建议限制返回范围");
        }
        return AuditFinding.pass(code(), name(), "查询范围检查通过");
    }
}
