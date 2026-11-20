package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import org.springframework.stereotype.Component;

/** DDL 命名规范：新表与新列使用 snake_case，并且必须带 COMMENT。 */
@Component
public class DdlNamingRule implements AuditRule {

    @Override
    public String code() { return "DDL_NAMING"; }

    @Override
    public String name() { return "DDL 命名与注释规范"; }

    @Override
    public AuditFinding check(AuditContext context) {
        if (context.sqlType() != SqlType.DDL) {
            return AuditFinding.pass(code(), name(), "非 DDL 语句，跳过");
        }
        String sql = context.sql();
        String addedColumn = SqlStatementParser.extractAddedColumn(sql);
        boolean isCreateTable = sql.toUpperCase().startsWith("CREATE TABLE");

        if (!addedColumn.isEmpty() && !SqlStatementParser.isSnakeCase(addedColumn)) {
            return AuditFinding.block(code(), name(), "新增列名 " + addedColumn + " 不符合 snake_case 规范");
        }
        if (isCreateTable && !SqlStatementParser.isSnakeCase(context.table())) {
            return AuditFinding.block(code(), name(), "新建表名 " + context.table() + " 不符合 snake_case 规范");
        }
        if ((!addedColumn.isEmpty() || isCreateTable) && !SqlStatementParser.hasComment(sql)) {
            return AuditFinding.warn(code(), name(), "新建表或新增列缺少 COMMENT，建议补充字段说明");
        }
        return AuditFinding.pass(code(), name(), "命名与注释检查通过");
    }
}
