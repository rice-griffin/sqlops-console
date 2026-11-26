package cn.ricegriffin.sqlops.observability;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SlowLogParserTest {

    private static final String LOG = """
            # Time: 2026-11-20T10:15:03.123456Z
            # User@Host: sqlops[sqlops] @ localhost []  Id:    42
            # Query_time: 2.345678  Lock_time: 0.000123 Rows_sent: 1  Rows_examined: 1200000
            SET timestamp=1732097703;
            SELECT * FROM t_order WHERE user_id = 1001;
            # Time: 2026-11-20T10:16:11.000000Z
            # User@Host: sqlops[sqlops] @ localhost []  Id:    43
            # Query_time: 1.100000  Lock_time: 0.000100 Rows_sent: 1  Rows_examined: 900000
            SET timestamp=1732097771;
            SELECT * FROM t_order WHERE user_id = 2002;
            """;

    @Test
    void 解析出两条慢查询及其耗时字段() {
        List<SlowQuery> queries = SlowLogParser.parse(LOG);
        assertEquals(2, queries.size());
        SlowQuery first = queries.get(0);
        assertEquals("sqlops[sqlops]", first.user());
        assertEquals(2.345678, first.queryTimeSec(), 1e-9);
        assertEquals(0.000123, first.lockTimeSec(), 1e-9);
        assertEquals(1200000L, first.rowsExamined());
        assertEquals("SELECT * FROM t_order WHERE user_id = 1001;", first.sqlText());
    }

    @Test
    void 字面量归一化后同一模板共享指纹() {
        List<SlowQuery> queries = SlowLogParser.parse(LOG);
        assertEquals(queries.get(0).fingerprint(), queries.get(1).fingerprint());
        assertEquals("SELECT * FROM T_ORDER WHERE USER_ID = ?;", queries.get(0).fingerprint());
        assertEquals("SELECT * FROM T_ORDER WHERE USER_NAME = ?",
                SlowLogParser.fingerprint("select * from t_order where user_name = 'alice'"));
    }

    @Test
    void 按总耗时聚合并限制返回条数() {
        List<SlowQueryStat> stats = SlowLogParser.summarize(SlowLogParser.parse(LOG), 10);
        assertEquals(1, stats.size());
        assertEquals(2L, stats.get(0).count());
        assertEquals(3445.678, stats.get(0).totalTimeMs(), 1e-6);
        assertEquals(1200000L, stats.get(0).maxRowsExamined());
        assertTrue(SlowLogParser.summarize(SlowLogParser.parse(LOG), 0).isEmpty());
    }

    @Test
    void 空内容返回空列表() {
        assertTrue(SlowLogParser.parse("").isEmpty());
        assertTrue(SlowLogParser.parse(null).isEmpty());
        assertEquals("", SlowLogParser.fingerprint(null));
    }
}
