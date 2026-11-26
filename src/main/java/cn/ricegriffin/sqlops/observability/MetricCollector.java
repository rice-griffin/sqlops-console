package cn.ricegriffin.sqlops.observability;

import cn.ricegriffin.sqlops.alert.SelfHealingService;
import cn.ricegriffin.sqlops.datasource.DataSourceInfo;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.datasource.SqlExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 定时采集实例状态变量，换算成 QPS 后写入内存窗口。
 * 单次采样只读 SHOW GLOBAL STATUS，不对业务表产生压力。
 */
@Component
public class MetricCollector {

    private static final Logger log = LoggerFactory.getLogger(MetricCollector.class);
    private static final String STATUS_SQL = "SHOW GLOBAL STATUS WHERE Variable_name IN "
            + "('Threads_connected', 'Questions', 'Slow_queries', 'Uptime')";

    private final DataSourceRegistry registry;
    private final SqlExecutor sqlExecutor;
    private final MetricsHolder holder;
    private final SelfHealingService selfHealingService;
    private final Map<String, Long> lastQuestions = new ConcurrentHashMap<>();
    private final Map<String, Long> lastSampleAt = new ConcurrentHashMap<>();

    public MetricCollector(DataSourceRegistry registry,
                           SqlExecutor sqlExecutor,
                           MetricsHolder holder,
                           SelfHealingService selfHealingService) {
        this.registry = registry;
        this.sqlExecutor = sqlExecutor;
        this.holder = holder;
        this.selfHealingService = selfHealingService;
    }

    @Scheduled(fixedDelayString = "${sqlops.metrics.sample-interval-ms:10000}")
    public void sample() {
        for (DataSourceInfo info : registry.list()) {
            MetricPoint point = collect(info);
            holder.add(point);
            selfHealingService.heal(selfHealingService.evaluate(point), point);
        }
    }

    private MetricPoint collect(DataSourceInfo info) {
        long now = System.currentTimeMillis();
        if (!"TCP_REACHABLE".equals(info.status())) {
            return new MetricPoint(info.name(), now, 0, 0, 0, false);
        }
        Map<String, Long> status = new HashMap<>();
        for (Map<String, Object> row : sqlExecutor.query(info.name(), STATUS_SQL)) {
            Object name = row.get("Variable_name");
            Object value = row.get("Value");
            if (name == null || value == null) {
                continue;
            }
            try {
                status.put(String.valueOf(name), Long.parseLong(String.valueOf(value)));
            } catch (NumberFormatException ignored) {
                status.put(String.valueOf(name), 0L);
            }
        }
        if (status.isEmpty()) {
            return new MetricPoint(info.name(), now, 0, 0, 0, false);
        }

        long questions = status.getOrDefault("Questions", 0L);
        long previousQuestions = lastQuestions.getOrDefault(info.name(), questions);
        long previousAt = lastSampleAt.getOrDefault(info.name(), now);
        double seconds = Math.max((now - previousAt) / 1000.0, 0.001);
        double qps = Math.max((questions - previousQuestions) / seconds, 0);
        lastQuestions.put(info.name(), questions);
        lastSampleAt.put(info.name(), now);

        return new MetricPoint(
                info.name(),
                now,
                qps,
                status.getOrDefault("Threads_connected", 0L).intValue(),
                status.getOrDefault("Slow_queries", 0L),
                true);
    }

    /** 供接口手动触发一次采样，便于演示。 */
    public List<MetricPoint> sampleOnce() {
        sample();
        return holder.recent(registry.list().size());
    }
}
