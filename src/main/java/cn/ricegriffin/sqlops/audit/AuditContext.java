package cn.ricegriffin.sqlops.audit;

import cn.ricegriffin.sqlops.datasource.DataSourceType;

/**
 * 一次审核的输入快照。estimatedRows 来自 EXPLAIN 预估，
 * statementCount 用于识别一次提交里夹带多条语句的情况。
 */
public record AuditContext(
        String datasource,
        DataSourceType sourceType,
        String sql,
        SqlType sqlType,
        String table,
        long estimatedRows,
        int statementCount
) {
}
