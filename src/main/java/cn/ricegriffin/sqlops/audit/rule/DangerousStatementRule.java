package cn.ricegriffin.sqlops.audit.rule;

import cn.ricegriffin.sqlops.audit.*;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** 拦截高危语句：一次提交多条语句、DROP / TRUNCATE 类不可逆操作。 */
@Component
public class DangerousStatementRule implements AuditRule {

    private static final Pattern HIGH_RISK = Pattern.compile(
            "(?i)\\bDROP\\s+(?:DATABASE|SCHEMA|TABLE)\\b|\\bTRUNCATE\\s+(?:TABLE\\s+)?\\w+");

    @Override
    public String code() { return "DANGEROUS_STATEMENT"; }

    @Override
    public String name() { return "高危语句拦截"; }

    @Override
    public AuditFinding check(AuditContext context) {
        if (context.statementCount() > 1) {
            return AuditFinding.block(code(), name(),
                    "一次工单只能提交一条语句，当前检测到 " + context.statementCount() + " 条");
        }
        if (HIGH_RISK.matcher(context.sql()).find()) {
            return AuditFinding.block(code(), name(),
                    "DROP / TRUNCATE 属于不可逆操作，请走人工复核流程");
        }
        return AuditFinding.pass(code(), name(), "未检测到高危语句");
    }
}
