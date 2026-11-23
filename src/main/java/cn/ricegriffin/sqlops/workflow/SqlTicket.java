package cn.ricegriffin.sqlops.workflow;

import java.time.LocalDateTime;

/** SQL 变更工单实体，与 sql_ticket 表一一对应。 */
public class SqlTicket {

    private Long id;
    private String datasource;
    private String sqlText;
    private String sqlType;
    private String targetTable;
    private String status;
    private String riskLevel;
    private String auditSummary;
    private String rollbackSql;
    private long affectedRows;
    private String applicant;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime executedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDatasource() { return datasource; }
    public void setDatasource(String datasource) { this.datasource = datasource; }
    public String getSqlText() { return sqlText; }
    public void setSqlText(String sqlText) { this.sqlText = sqlText; }
    public String getSqlType() { return sqlType; }
    public void setSqlType(String sqlType) { this.sqlType = sqlType; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getAuditSummary() { return auditSummary; }
    public void setAuditSummary(String auditSummary) { this.auditSummary = auditSummary; }
    public String getRollbackSql() { return rollbackSql; }
    public void setRollbackSql(String rollbackSql) { this.rollbackSql = rollbackSql; }
    public long getAffectedRows() { return affectedRows; }
    public void setAffectedRows(long affectedRows) { this.affectedRows = affectedRows; }
    public String getApplicant() { return applicant; }
    public void setApplicant(String applicant) { this.applicant = applicant; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getExecutedAt() { return executedAt; }
    public void setExecutedAt(LocalDateTime executedAt) { this.executedAt = executedAt; }
}
