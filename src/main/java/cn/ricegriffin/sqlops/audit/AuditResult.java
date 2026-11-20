package cn.ricegriffin.sqlops.audit;

import java.util.List;

/** 整条规则链的审核结果。 */
public record AuditResult(boolean approved, RiskLevel maxRisk, List<AuditFinding> findings, String summary) {
}
