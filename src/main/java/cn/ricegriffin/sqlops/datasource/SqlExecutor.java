package cn.ricegriffin.sqlops.datasource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 受控 SQL 执行器。所有变更语句都要经过工单服务的审核，
 * 这里只负责执行、统计影响行数以及执行前的行数预估。
 */
@Component
public class SqlExecutor {

    private static final Logger log = LoggerFactory.getLogger(SqlExecutor.class);

    private final DataSourceRegistry registry;

    public SqlExecutor(DataSourceRegistry registry) {
        this.registry = registry;
    }

    public ExecutionResult execute(String datasource, String sql) {
        long start = System.currentTimeMillis();
        try (Connection connection = registry.getConnection(datasource);
             Statement statement = connection.createStatement()) {
            boolean hasResultSet = statement.execute(sql);
            long affected = hasResultSet ? 0L : Math.max(statement.getUpdateCount(), 0);
            return new ExecutionResult(true, affected,
                    System.currentTimeMillis() - start, "执行成功");
        } catch (SQLException e) {
            log.warn("SQL 执行失败, datasource={}, sql={}", datasource, sql, e);
            return new ExecutionResult(false, 0L,
                    System.currentTimeMillis() - start, e.getMessage());
        }
    }

    /** 执行只读查询并把结果转成列名 -> 值的映射，用于快照采集与巡检。 */
    public List<Map<String, Object>> query(String datasource, String sql) {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = registry.getConnection(datasource);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            ResultSetMetaData metaData = resultSet.getMetaData();
            int columnCount = metaData.getColumnCount();
            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columnCount; i++) {
                    row.put(metaData.getColumnLabel(i), resultSet.getObject(i));
                }
                rows.add(row);
            }
        } catch (SQLException e) {
            log.warn("只读查询失败, datasource={}, sql={}", datasource, sql, e);
        }
        return rows;
    }

    /**
     * 用 EXPLAIN 预估影响行数。部分数据源的 EXPLAIN 输出不含 rows 列，
     * 此时退化为按目标表统计总行数，作为规则判定的保守上界。
     */
    public long estimateAffectedRows(String datasource, String sql, String table) {
        List<Map<String, Object>> plan = query(datasource, "EXPLAIN " + sql);
        if (!plan.isEmpty() && plan.get(0).containsKey("rows")) {
            Object value = plan.get(0).get("rows");
            if (value instanceof Number number) {
                return number.longValue();
            }
        }
        if (table == null || table.isBlank()) {
            return 0L;
        }
        List<Map<String, Object>> count = query(datasource, "SELECT COUNT(*) AS cnt FROM " + table);
        if (!count.isEmpty() && count.get(0).get("cnt") instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }
}
