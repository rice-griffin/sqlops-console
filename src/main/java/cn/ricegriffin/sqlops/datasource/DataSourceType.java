package cn.ricegriffin.sqlops.datasource;

/**
 * 纳管的数据源类型。三者都暴露 MySQL 协议端口，因此复用同一套 JDBC 驱动。
 */
public enum DataSourceType {

    MYSQL("MySQL", 3306, "com.mysql.cj.jdbc.Driver"),
    STARROCKS("StarRocks", 9030, "com.mysql.cj.jdbc.Driver"),
    CLICKHOUSE("ClickHouse", 9004, "com.mysql.cj.jdbc.Driver");

    private final String displayName;
    private final int defaultPort;
    private final String driverClassName;

    DataSourceType(String displayName, int defaultPort, String driverClassName) {
        this.displayName = displayName;
        this.defaultPort = defaultPort;
        this.driverClassName = driverClassName;
    }

    public String getDisplayName() { return displayName; }
    public int getDefaultPort() { return defaultPort; }
    public String getDriverClassName() { return driverClassName; }

    public static DataSourceType from(String value) {
        for (DataSourceType type : values()) {
            if (type.name().equalsIgnoreCase(value) || type.displayName.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的数据源类型：" + value);
    }
}
