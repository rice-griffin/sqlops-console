package cn.ricegriffin.sqlops.workflow;

import cn.ricegriffin.sqlops.audit.SqlType;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RollbackSqlGeneratorTest {

    private Map<String, Object> row() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 1001L);
        row.put("user_id", 8L);
        row.put("amount", 39.90);
        row.put("memo", "it's ok");
        row.put("deleted", null);
        return row;
    }

    @Test
    void DELETE的回滚是INSERT且字符串正确转义() {
        List<String> statements = RollbackSqlGenerator.buildRollback(
                SqlType.DELETE, "t_order", "id", List.of(row()));
        assertEquals(1, statements.size());
        String sql = statements.get(0);
        assertTrue(sql.startsWith("INSERT INTO t_order (id, user_id, amount, memo, deleted) VALUES ("));
        assertTrue(sql.contains("'it''s ok'"));
        assertTrue(sql.contains("NULL"));
    }

    @Test
    void UPDATE的回滚按主键写回原值() {
        List<String> statements = RollbackSqlGenerator.buildRollback(
                SqlType.UPDATE, "t_order", "id", List.of(row()));
        String sql = statements.get(0);
        assertTrue(sql.startsWith("UPDATE t_order SET user_id = 8"));
        assertTrue(sql.endsWith("WHERE id = 1001"));
        assertFalse(sql.contains("SET id ="));
    }

    @Test
    void 快照缺少主键时不生成错误语句() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("user_id", 8L);
        List<String> statements = RollbackSqlGenerator.buildRollback(
                SqlType.UPDATE, "t_order", "id", List.of(row));
        assertTrue(statements.get(0).startsWith("--"));
    }

    @Test
    void INSERT按新增主键生成DELETE() {
        List<String> statements = RollbackSqlGenerator.buildInsertRollback(
                "t_order", "id", List.of(101L, 102L));
        assertEquals(List.of(
                "DELETE FROM t_order WHERE id = 101",
                "DELETE FROM t_order WHERE id = 102"), statements);
    }

    @Test
    void 空快照与非DML类型返回空列表() {
        assertTrue(RollbackSqlGenerator.buildRollback(SqlType.DELETE, "t_order", "id", List.of()).isEmpty());
        assertTrue(RollbackSqlGenerator.buildRollback(SqlType.DDL, "t_order", "id", List.of(row())).isEmpty());
        assertTrue(RollbackSqlGenerator.buildInsertRollback("t_order", "id", List.of()).isEmpty());
    }
}
