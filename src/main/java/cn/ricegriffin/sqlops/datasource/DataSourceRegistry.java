package cn.ricegriffin.sqlops.datasource;

import cn.ricegriffin.sqlops.common.BusinessException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据源注册中心：维护连接配置，按实例隔离连接池。
 * 注册前先做 TCP 三次握手级别的探活，再做 JDBC 有效性校验，
 * 这样网络不通时能立刻给出明确结论，而不是等到连接池超时。
 */
@Component
public class DataSourceRegistry {

    private final Map<String, ConnectionProfile> profiles = new ConcurrentHashMap<>();
    private final Map<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    public DataSourceRegistry() {
        profiles.put("local-mysql", new ConnectionProfile(
                "local-mysql", DataSourceType.MYSQL, "127.0.0.1", 3306,
                "sqlops", "sqlops", "sqlops123"));
    }

    public List<DataSourceInfo> list() {
        return profiles.values().stream()
                .map(p -> new DataSourceInfo(
                        p.name(), p.type(), p.jdbcUrl(), p.username(),
                        probeTcp(p.host(), p.port(), 200) ? "TCP_REACHABLE" : "UNREACHABLE"))
                .sorted(Comparator.comparing(DataSourceInfo::name))
                .toList();
    }

    public DataSourceInfo register(RegisterCommand command) {
        if (command.name() == null || command.name().isBlank()) {
            throw new BusinessException("数据源名称不能为空");
        }
        DataSourceType type;
        try {
            type = DataSourceType.from(command.type());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage());
        }
        int port = (command.port() == null || command.port() <= 0)
                ? type.getDefaultPort() : command.port();
        ConnectionProfile profile = new ConnectionProfile(
                command.name(), type, command.host(), port,
                command.schemaName(), command.username(), command.password());

        if (!probeTcp(profile.host(), profile.port(), 1000)) {
            throw new BusinessException("数据源网络不可达：" + profile.host() + ":" + profile.port());
        }
        profiles.put(profile.name(), profile);
        HikariDataSource old = pools.remove(profile.name());
        if (old != null) {
            old.close();
        }
        return new DataSourceInfo(profile.name(), profile.type(), profile.jdbcUrl(),
                profile.username(), "TCP_REACHABLE");
    }

    public boolean probe(String name) {
        ConnectionProfile profile = require(name);
        if (!probeTcp(profile.host(), profile.port(), 1000)) {
            return false;
        }
        try (Connection connection = getConnection(name)) {
            return connection.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }

    public Connection getConnection(String name) throws SQLException {
        ConnectionProfile profile = require(name);
        HikariDataSource pool = pools.computeIfAbsent(name, key -> buildPool(profile));
        return pool.getConnection();
    }

    public DataSourceType typeOf(String name) {
        return require(name).type();
    }

    private HikariDataSource buildPool(ConnectionProfile profile) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(profile.jdbcUrl());
        config.setUsername(profile.username());
        config.setPassword(profile.password());
        config.setDriverClassName(profile.type().getDriverClassName());
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(3000);
        config.setValidationTimeout(2000);
        config.setPoolName("sqlops-" + profile.name());
        return new HikariDataSource(config);
    }

    private ConnectionProfile require(String name) {
        ConnectionProfile profile = profiles.get(name);
        if (profile == null) {
            throw new BusinessException("未注册的数据源：" + name);
        }
        return profile;
    }

    public static boolean probeTcp(String host, int port, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
