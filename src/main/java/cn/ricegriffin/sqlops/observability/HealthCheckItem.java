package cn.ricegriffin.sqlops.observability;

/** 单个巡检项的结论。level 取 PASS / WARN / FAIL / UNKNOWN。 */
public record HealthCheckItem(
        String item,
        String value,
        String threshold,
        String level,
        String advice
) {
}
