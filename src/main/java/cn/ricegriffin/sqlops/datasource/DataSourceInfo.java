package cn.ricegriffin.sqlops.datasource;

/** 对外展示的数据源摘要，不包含口令。 */
public record DataSourceInfo(
        String name,
        DataSourceType type,
        String jdbcUrl,
        String username,
        String status
) {
}
