package cn.ricegriffin.sqlops.audit;

import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * 规则链执行器。所有实现 AuditRule 的 Bean 会自动进入链中，
 * 按 code 排序保证输出顺序稳定；只要有一条 BLOCK 未通过就整体驳回。
 */
@Component
public class SqlAuditEngine {

    private final List<AuditRule> rules;

    public SqlAuditEngine(List<AuditRule> rules) {
        this.rules = rules.stream()
                .sorted(Comparator.comparing(AuditRule::code))
                .toList();
    }

    public AuditResult audit(AuditContext context) {
        List<AuditFinding> findings = rules.stream()
                .map(rule -> rule.check(context))
                .toList();

        boolean hasBlock = findings.stream()
                .anyMatch(f -> !f.passed() && f.level() == RiskLevel.BLOCK);
        boolean hasWarn = findings.stream()
                .anyMatch(f -> !f.passed() && f.level() == RiskLevel.WARN);

        RiskLevel maxRisk = hasBlock ? RiskLevel.BLOCK : (hasWarn ? RiskLevel.WARN : RiskLevel.INFO);
        String summary = findings.stream()
                .filter(f -> !f.passed())
                .map(AuditFinding::message)
                .reduce((left, right) -> left + "；" + right)
                .orElse("审核通过，共检查 " + findings.size() + " 条规则");

        return new AuditResult(!hasBlock, maxRisk, findings, summary);
    }

    public List<String> ruleCodes() {
        return rules.stream().map(AuditRule::code).toList();
    }
}
