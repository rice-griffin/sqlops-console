package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import org.springframework.stereotype.Component;

/** UPDATE / DELETE 必须带 WHERE，防止全表误更新。 */
@Component
public class DmlWhereRequiredRule implements AuditRule {

    @Override
    public String code() { return "DML_WHERE_REQUIRED"; }

    @Override
    public String name() { return "DML 必须带 WHERE"; }

    @Override
    public AuditFinding check(AuditContext context) {
        boolean isDml = context.sqlType() == SqlType.UPDATE || context.sqlType() == SqlType.DELETE;
        if (isDml && !SqlStatementParser.hasWhere(context.sql())) {
            return AuditFinding.block(code(), name(),
                    context.sqlType() + " 语句缺少 WHERE 条件，已拦截");
        }
        return AuditFinding.pass(code(), name(), "WHERE 条件检查通过");
    }
}
