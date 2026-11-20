package cn.ricegriffin.sqlops.audit;

/** 审核结论等级。BLOCK 级未通过会直接拦截工单。 */
public enum RiskLevel {
    INFO, WARN, BLOCK
}
