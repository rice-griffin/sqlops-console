package cn.ricegriffin.sqlops.datasource;

/** SQL 执行结果。 */
public record ExecutionResult(boolean success, long affectedRows, long elapsedMs, String message) {
}
