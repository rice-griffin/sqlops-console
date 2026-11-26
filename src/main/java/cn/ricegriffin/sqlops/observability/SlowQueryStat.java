package cn.ricegriffin.sqlops.observability;

/** 按 SQL 指纹聚合后的统计项。 */
public record SlowQueryStat(
        String fingerprint,
        long count,
        double totalTimeMs,
        double avgTimeMs,
        long maxRowsExamined,
        String sampleSql
) {
}
