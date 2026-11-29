package cn.ricegriffin.sqlops.observability;

import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.datasource.SqlExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 数据库健康巡检：五个检查项 + Markdown 报告导出。 */
@Service
public class HealthInspectionService {

    private static final String LARGE_TABLE_SQL = "SELECT COUNT(*) AS cnt FROM information_schema.TABLES "
            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_ROWS > 1000000";
    private static final String NO_PK_SQL = "SELECT COUNT(*) AS cnt FROM information_schema.TABLES t "
            + "WHERE t.TABLE_SCHEMA = DATABASE() AND NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS s "
            + "WHERE s.TABLE_SCHEMA = t.TABLE_SCHEMA AND s.TABLE_NAME = t.TABLE_NAME "
            + "AND s.INDEX_NAME = 'PRIMARY')";

    private final DataSourceRegistry registry;
    private final SqlExecutor executor;
    private final MetricsHolder holder;
    private final SqlOpsProperties properties;

    public HealthInspectionService(DataSourceRegistry registry,
                                   SqlExecutor executor,
                                   MetricsHolder holder,
                                   SqlOpsProperties properties) {
        this.registry = registry;
        this.executor = executor;
        this.holder = holder;
        this.properties = properties;
    }

    public List<HealthCheckItem> inspect(String datasource) {
        List<HealthCheckItem> items = new ArrayList<>();
        items.add(checkConnectivity(datasource));
        items.add(checkConnections(datasource));
        items.add(checkLargeTables(datasource));
        items.add(checkSlowQueries(datasource));
        items.add(checkNoPrimaryKey(datasource));
        return items;
    }

    public String report(String datasource) {
        List<HealthCheckItem> items = inspect(datasource);
        StringBuilder builder = new StringBuilder();
        builder.append("# 数据库健康巡检报告\n\n");
        builder.append("- 数据源：").append(datasource).append('\n');
        builder.append("- 生成时间：")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .append("\n\n");
        builder.append("| 检查项 | 实测值 | 阈值 | 结论 | 处理建议 |\n");
        builder.append("| --- | --- | --- | --- | --- |\n");
        for (HealthCheckItem item : items) {
            builder.append("| ").append(item.item())
                    .append(" | ").append(item.value())
                    .append(" | ").append(item.threshold())
                    .append(" | ").append(item.level())
                    .append(" | ").append(item.advice())
                    .append(" |\n");
        }
        long warn = items.stream().filter(i -> !"PASS".equals(i.level())).count();
        builder.append("\n共检查 ").append(items.size()).append(" 项，需关注 ").append(warn).append(" 项。\n");
        return builder.toString();
    }

    private HealthCheckItem checkConnectivity(String datasource) {
        boolean ok = registry.probe(datasource);
        return new HealthCheckItem("连接可用性", ok ? "正常" : "不可用", "TCP + JDBC 均可连通",
                ok ? "PASS" : "FAIL", ok ? "无需处理" : "检查实例端口、账号口令与网络策略");
    }

    private HealthCheckItem checkConnections(String datasource) {
        MetricPoint point = holder.latest(datasource);
        int threshold = properties.getAlert().getConnectionsThreshold();
        if (point == null) {
            return new HealthCheckItem("活跃连接数", "无采样数据", "< " + threshold,
                    "UNKNOWN", "等待指标采集任务运行后再巡检");
        }
        int value = point.threadsConnected();
        return new HealthCheckItem("活跃连接数", String.valueOf(value), "< " + threshold,
                value >= threshold ? "FAIL" : "PASS",
                value >= threshold ? "回收空闲会话并检查连接池上限" : "无需处理");
    }

    private HealthCheckItem checkLargeTables(String datasource) {
        long value = count(datasource, LARGE_TABLE_SQL);
        if (value < 0) {
            return new HealthCheckItem("百万行以上大表", "无法读取", "= 0",
                    "UNKNOWN", "确认 information_schema 访问权限");
        }
        return new HealthCheckItem("百万行以上大表", value + " 张", "= 0",
                value > 0 ? "WARN" : "PASS",
                value > 0 ? "评估归档与分区策略，DDL 走在线变更" : "无需处理");
    }

    private HealthCheckItem checkSlowQueries(String datasource) {
        MetricPoint point = holder.latest(datasource);
        int threshold = properties.getAlert().getSlowQueryThreshold();
        if (point == null) {
            return new HealthCheckItem("累计慢查询数", "无采样数据", "< " + threshold,
                    "UNKNOWN", "等待指标采集任务运行后再巡检");
        }
        long value = point.slowQueries();
        return new HealthCheckItem("累计慢查询数", String.valueOf(value), "< " + threshold,
                value > threshold ? "WARN" : "PASS",
                value > threshold ? "导出慢查询指纹 TopN，优先补充索引" : "无需处理");
    }

    private HealthCheckItem checkNoPrimaryKey(String datasource) {
        long value = count(datasource, NO_PK_SQL);
        if (value < 0) {
            return new HealthCheckItem("无主键表", "无法读取", "= 0",
                    "UNKNOWN", "确认 information_schema 访问权限");
        }
        return new HealthCheckItem("无主键表", value + " 张", "= 0",
                value > 0 ? "WARN" : "PASS",
                value > 0 ? "补充主键，否则无法生成行级回滚语句" : "无需处理");
    }

    private long count(String datasource, String sql) {
        List<Map<String, Object>> rows = executor.query(datasource, sql);
        if (rows.isEmpty()) {
            return -1L;
        }
        Object value = rows.get(0).get("cnt");
        return value instanceof Number number ? number.longValue() : -1L;
    }
}
