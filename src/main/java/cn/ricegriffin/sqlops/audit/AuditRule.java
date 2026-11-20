package cn.ricegriffin.sqlops.audit;

/** 审核规则接口，新增规则只需实现该接口并注册为 Spring Bean。 */
public interface AuditRule {

    String code();

    String name();

    AuditFinding check(AuditContext context);
}
