package cn.ricegriffin.sqlops.datasource;

/**
 * 数据源连接信息。口令只在注册中心内部持有，不会出现在接口返回值里。
 */
public record ConnectionProfile(
        String name,
        DataSourceType type,
        String host,
        int port,
        String schemaName,
        String username,
        String password
) {

    public String jdbcUrl() {
        return "jdbc:mysql://" + host + ":" + port + "/" + schemaName
                + "?useUnicode=true&characterEncoding=utf8&connectTimeout=3000"
                + "&socketTimeout=10000&serverTimezone=Asia/Shanghai";
    }
}
