package cn.ricegriffin.sqlops.alert;

/** 告警事件，healAction 记录自愈动作的执行结果。 */
public record AlertEvent(
        String ruleCode,
        String level,
        String datasource,
        double metricValue,
        String message,
        String healAction,
        long timestamp
) {
}
