package cn.ricegriffin.sqlops.workflow;

import cn.ricegriffin.sqlops.audit.SqlType;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 由执行前的 before-image 生成反向语句。
 * DELETE 还原为 INSERT，UPDATE 还原为按主键写回原值的 UPDATE，
 * INSERT 按新写入的主键生成 DELETE。DDL 不自动生成，交由人工复核。
 */
public final class RollbackSqlGenerator {

    public static final String DDL_NOTICE = "-- DDL 变更不自动生成回滚语句，需人工复核后执行反向 DDL";
    public static final String EMPTY_NOTICE = "-- 未采集到变更前数据，无法生成回滚语句";

    private RollbackSqlGenerator() {
    }

    public static List<String> buildRollback(SqlType type, String table, String pkColumn,
                                            List<Map<String, Object>> beforeImage) {
        if (beforeImage == null || beforeImage.isEmpty()) {
            return List.<String>of();
        }
        return switch (type) {
            case DELETE -> beforeImage.stream().map(row -> insertStatement(table, row)).toList();
            case UPDATE -> beforeImage.stream()
                    .map(row -> updateStatement(table, pkColumn, row)).toList();
            default -> List.<String>of();
        };
    }

    /** INSERT 类型没有 before-image，用执行后拿到的自增主键生成反向 DELETE。 */
    public static List<String> buildInsertRollback(String table, String pkColumn, List<Object> insertedKeys) {
        if (insertedKeys == null || insertedKeys.isEmpty()) {
            return List.<String>of();
        }
        return insertedKeys.stream()
                .map(key -> "DELETE FROM " + table + " WHERE " + pkColumn + " = " + literal(key))
                .toList();
    }

    private static String insertStatement(String table, Map<String, Object> row) {
        String columns = String.join(", ", row.keySet());
        String values = row.values().stream()
                .map(RollbackSqlGenerator::literal)
                .collect(Collectors.joining(", "));
        return "INSERT INTO " + table + " (" + columns + ") VALUES (" + values + ")";
    }

    private static String updateStatement(String table, String pkColumn, Map<String, Object> row) {
        Object pkValue = row.get(pkColumn);
        if (pkValue == null) {
            return "-- 快照缺少主键 " + pkColumn + "，无法生成该行的回滚语句";
        }
        String sets = row.entrySet().stream()
                .filter(entry -> !entry.getKey().equalsIgnoreCase(pkColumn))
                .map(entry -> entry.getKey() + " = " + literal(entry.getValue()))
                .collect(Collectors.joining(", "));
        return "UPDATE " + table + " SET " + sets + " WHERE " + pkColumn + " = " + literal(pkValue);
    }

    /** 把 JDBC 返回值转成 SQL 字面量，字符串中的单引号与反斜杠做转义。 */
    private static String literal(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        String escaped = value.toString().replace("\\", "\\\\").replace("'", "''");
        return "'" + escaped + "'";
    }
}
