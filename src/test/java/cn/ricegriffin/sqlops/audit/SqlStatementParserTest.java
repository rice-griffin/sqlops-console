package cn.ricegriffin.sqlops.audit;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlStatementParserTest {

    @Test
    void 去掉注释与结尾分号并折叠空白() {
        String sql = "  -- 清理历史订单\n DELETE FROM t_order /* 按月清理 */\n WHERE id = 1 ;  ";
        assertEquals("DELETE FROM t_order WHERE id = 1", SqlStatementParser.normalize(sql));
    }

    @Test
    void 拆分多语句时跳过字符串内的分号() {
        List<String> parts = SqlStatementParser.splitStatements(
                "UPDATE t_order SET memo = 'a;b' WHERE id = 1; DELETE FROM t_order WHERE id = 2;");
        assertEquals(2, parts.size());
        assertTrue(parts.get(0).contains("'a;b'"));
        assertEquals("DELETE FROM t_order WHERE id = 2", parts.get(1));
    }

    @Test
    void 识别语句类型() {
        assertEquals(SqlType.UPDATE, SqlStatementParser.detect("UPDATE t_order SET status = 1 WHERE id = 1"));
        assertEquals(SqlType.INSERT, SqlStatementParser.detect("INSERT INTO t_order (user_id) VALUES (1)"));
        assertEquals(SqlType.DELETE, SqlStatementParser.detect("DELETE FROM t_order WHERE id = 1"));
        assertEquals(SqlType.DDL, SqlStatementParser.detect("ALTER TABLE t_order ADD COLUMN memo varchar(200)"));
        assertEquals(SqlType.SELECT, SqlStatementParser.detect("SELECT * FROM t_order LIMIT 10"));
        assertEquals(SqlType.OTHER, SqlStatementParser.detect(""));
    }

    @Test
    void 提取目标表与新增列() {
        assertEquals("t_order", SqlStatementParser.extractTable("UPDATE `sqlops`.`t_order` SET status = 1 WHERE id = 1"));
        assertEquals("t_order", SqlStatementParser.extractTable("INSERT INTO t_order (user_id) VALUES (1)"));
        assertEquals("t_order", SqlStatementParser.extractTable("DELETE FROM t_order WHERE id = 1"));
        assertEquals("t_order", SqlStatementParser.extractTable("CREATE TABLE IF NOT EXISTS t_order (id bigint)"));
        assertEquals("memo", SqlStatementParser.extractAddedColumn("ALTER TABLE t_order ADD COLUMN memo varchar(200)"));
    }

    @Test
    void 判定关键字与命名规范() {
        assertTrue(SqlStatementParser.hasWhere("DELETE FROM t_order WHERE id = 1"));
        assertFalse(SqlStatementParser.hasWhere("DELETE FROM t_order"));
        assertTrue(SqlStatementParser.hasLimit("SELECT * FROM t_order LIMIT 10"));
        assertFalse(SqlStatementParser.hasComment("ALTER TABLE t_order ADD COLUMN memo varchar(200)"));
        assertTrue(SqlStatementParser.hasComment("ALTER TABLE t_order ADD COLUMN memo varchar(200) COMMENT '备注'"));
        assertTrue(SqlStatementParser.isSnakeCase("order_memo_2"));
        assertFalse(SqlStatementParser.isSnakeCase("OrderMemo"));
    }
}
