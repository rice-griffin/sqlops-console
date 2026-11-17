package cn.ricegriffin.sqlops.datasource;

/** 数据源注册请求。port 留空时使用各类型的默认端口。 */
public record RegisterCommand(
        String name,
        String type,
        String host,
        Integer port,
        String schemaName,
        String username,
        String password
) {
}
