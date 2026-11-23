package cn.ricegriffin.sqlops.workflow;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/** 工单持久化。列名到驼峰属性的映射由 application.yml 中的 map-underscore-to-camel-case 开启。 */
@Mapper
public interface SqlTicketMapper {

    @Select("SELECT id, datasource, sql_text, sql_type, target_table, status, risk_level, "
            + "audit_summary, rollback_sql, affected_rows, applicant, error_message, created_at, executed_at "
            + "FROM sql_ticket ORDER BY id DESC LIMIT 100")
    List<SqlTicket> listRecent();

    @Select("SELECT id, datasource, sql_text, sql_type, target_table, status, risk_level, "
            + "audit_summary, rollback_sql, affected_rows, applicant, error_message, created_at, executed_at "
            + "FROM sql_ticket WHERE id = #{id}")
    SqlTicket findById(long id);

    @Insert("INSERT INTO sql_ticket (datasource, sql_text, sql_type, target_table, status, risk_level, "
            + "audit_summary, rollback_sql, affected_rows, applicant, error_message) VALUES ("
            + "#{datasource}, #{sqlText}, #{sqlType}, #{targetTable}, #{status}, #{riskLevel}, "
            + "#{auditSummary}, #{rollbackSql}, #{affectedRows}, #{applicant}, #{errorMessage})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(SqlTicket ticket);

    @Update("UPDATE sql_ticket SET status = #{status}, affected_rows = #{affectedRows}, "
            + "error_message = #{errorMessage}, executed_at = #{executedAt} WHERE id = #{id}")
    int updateExecution(@Param("id") long id,
                        @Param("status") String status,
                        @Param("affectedRows") long affectedRows,
                        @Param("errorMessage") String errorMessage,
                        @Param("executedAt") LocalDateTime executedAt);

    @Update("UPDATE sql_ticket SET rollback_sql = #{rollbackSql} WHERE id = #{id}")
    int updateRollbackSql(@Param("id") long id, @Param("rollbackSql") String rollbackSql);

    @Update("UPDATE sql_ticket SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") long id, @Param("status") String status);
}
