package cn.ricegriffin.sqlops.observability;

/** 一次指标采样的结果。reachable 为 false 时其它数值无意义，用于触发摘除告警。 */
public record MetricPoint(
        String datasource,
        long timestamp,
        double qps,
        int threadsConnected,
        long slowQueries,
        boolean reachable
) {
}
