package cn.ricegriffin.sqlops.audit;

/** 单条规则的检查结论。 */
public record AuditFinding(String code, String name, RiskLevel level, boolean passed, String message) {

    public static AuditFinding pass(String code, String name, String message) {
        return new AuditFinding(code, name, RiskLevel.INFO, true, message);
    }

    public static AuditFinding warn(String code, String name, String message) {
        return new AuditFinding(code, name, RiskLevel.WARN, false, message);
    }

    public static AuditFinding block(String code, String name, String message) {
        return new AuditFinding(code, name, RiskLevel.BLOCK, false, message);
    }
}
