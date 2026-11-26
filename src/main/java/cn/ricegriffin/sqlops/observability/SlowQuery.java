package cn.ricegriffin.sqlops.observability;

/** 一条慢查询记录，Query_time / Lock_time 单位为秒。 */
public record SlowQuery(
        String occurTime,
        String user,
        double queryTimeSec,
        double lockTimeSec,
        long rowsSent,
        long rowsExamined,
        String sqlText,
        String fingerprint
) {
}
