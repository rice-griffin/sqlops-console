package cn.ricegriffin.sqlops.observability;

import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** 内存环形窗口，保留最近 windowSize 个采样点供看板读取。 */
@Component
public class MetricsHolder {

    private final Deque<MetricPoint> points = new ArrayDeque<>();
    private final int windowSize;

    public MetricsHolder(SqlOpsProperties properties) {
        this.windowSize = properties.getMetrics().getWindowSize();
    }

    public synchronized void add(MetricPoint point) {
        points.addLast(point);
        while (points.size() > windowSize) {
            points.removeFirst();
        }
    }

    public synchronized List<MetricPoint> recent(int limit) {
        List<MetricPoint> all = new ArrayList<>(points);
        int from = Math.max(0, all.size() - Math.max(limit, 0));
        return new ArrayList<>(all.subList(from, all.size()));
    }

    public synchronized List<MetricPoint> recentByDatasource(String datasource, int limit) {
        List<MetricPoint> filtered = points.stream()
                .filter(p -> datasource == null || datasource.isBlank()
                        || datasource.equals(p.datasource()))
                .toList();
        int from = Math.max(0, filtered.size() - Math.max(limit, 0));
        return new ArrayList<>(filtered.subList(from, filtered.size()));
    }

    public synchronized MetricPoint latest(String datasource) {
        return points.stream()
                .filter(p -> datasource.equals(p.datasource()))
                .reduce((left, right) -> right)
                .orElse(null);
    }
}
