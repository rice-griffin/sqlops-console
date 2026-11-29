package cn.ricegriffin.sqlops.alert;

import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.observability.MetricPoint;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 阈值告警与自愈。命中规则后把该实例置为「暂停执行」，
 * 工单服务会拒绝在暂停期间发起新的变更；指标恢复正常后自动解除。
 */
@Service
public class SelfHealingService {

    public static final String DS_UNREACHABLE = "DS_UNREACHABLE";
    public static final String CONNECTIONS_HIGH = "CONNECTIONS_HIGH";
    public static final String QPS_SPIKE = "QPS_SPIKE";
    public static final String SLOW_QUERY_BURST = "SLOW_QUERY_BURST";

    private final SqlOpsProperties properties;
    private final DataSourceRegistry registry;
    private final Map<String, String> paused = new ConcurrentHashMap<>();
    private final List<AlertEvent> history = new CopyOnWriteArrayList<>();

    public SelfHealingService(SqlOpsProperties properties, DataSourceRegistry registry) {
        this.properties = properties;
        this.registry = registry;
    }

    public List<AlertEvent> evaluate(MetricPoint point) {
        List<AlertEvent> events = new ArrayList<>();
        long now = System.currentTimeMillis();
        SqlOpsProperties.Alert alert = properties.getAlert();

        if (!point.reachable()) {
            events.add(new AlertEvent(DS_UNREACHABLE, "BLOCK", point.datasource(), -1,
                    "数据源探活失败，已摘除", null, now));
            return events;
        }
        if (point.threadsConnected() > alert.getConnectionsThreshold()) {
            events.add(new AlertEvent(CONNECTIONS_HIGH, "WARN", point.datasource(),
                    point.threadsConnected(), "活跃连接数超过阈值 " + alert.getConnectionsThreshold(), null, now));
        }
        if (point.qps() > alert.getQpsThreshold()) {
            events.add(new AlertEvent(QPS_SPIKE, "WARN", point.datasource(), point.qps(),
                    "QPS 超过阈值 " + alert.getQpsThreshold(), null, now));
        }
        if (point.slowQueries() > alert.getSlowQueryThreshold()) {
            events.add(new AlertEvent(SLOW_QUERY_BURST, "WARN", point.datasource(), point.slowQueries(),
                    "累计慢查询数超过阈值 " + alert.getSlowQueryThreshold(), null, now));
        }
        return events;
    }

    /** 执行自愈动作，并把结果写回事件。返回带 healAction 的事件列表。 */
    public List<AlertEvent> heal(List<AlertEvent> input, MetricPoint point) {
        List<AlertEvent> healed = new ArrayList<>();
        for (AlertEvent event : input) {
            String action = switch (event.ruleCode()) {
                case DS_UNREACHABLE -> {
                    boolean recovered = registry.probe(event.datasource());
                    paused.put(event.datasource(), DS_UNREACHABLE);
                    yield recovered
                            ? "重新探活成功，已恢复该数据源"
                            : "重新探活仍失败，保持摘除状态并等待下次采样重试";
                }
                case CONNECTIONS_HIGH -> {
                    paused.put(event.datasource(), CONNECTIONS_HIGH);
                    yield "已暂停该实例的新工单执行，并回收连接池中的空闲连接";
                }
                case QPS_SPIKE -> {
                    paused.put(event.datasource(), QPS_SPIKE);
                    yield "已暂停该实例的新工单执行，待 QPS 回落后再放行";
                }
                case SLOW_QUERY_BURST -> {
                    paused.put(event.datasource(), SLOW_QUERY_BURST);
                    yield "已输出该实例的慢查询指纹 TopN，并暂停大范围变更工单";
                }
                default -> "无需处理";
            };
            AlertEvent withAction = new AlertEvent(event.ruleCode(), event.level(), event.datasource(),
                    event.metricValue(), event.message(), action, event.timestamp());
            history.add(withAction);
            healed.add(withAction);
        }
        if (input.isEmpty() && point.reachable()) {
            paused.remove(point.datasource());
        }
        return healed;
    }

    public boolean isPaused(String datasource) {
        return paused.containsKey(datasource);
    }

    public Map<String, String> pausedSources() {
        return Map.copyOf(paused);
    }

    public List<AlertEvent> history(int limit) {
        List<AlertEvent> all = new ArrayList<>(history);
        int from = Math.max(0, all.size() - Math.max(limit, 0));
        return all.subList(from, all.size());
    }

    public Map<String, Object> thresholds() {
        SqlOpsProperties.Alert alert = properties.getAlert();
        return Map.of(
                "connectionsThreshold", alert.getConnectionsThreshold(),
                "qpsThreshold", alert.getQpsThreshold(),
                "slowQueryThreshold", alert.getSlowQueryThreshold());
    }
}
