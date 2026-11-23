package cn.ricegriffin.sqlops.workflow;

/** 工单状态机：提交 -> 审核通过/驳回 -> 执行中 -> 成功/失败 -> 已回滚。 */
public enum TicketStatus {
    PENDING,
    APPROVED,
    REJECTED,
    EXECUTING,
    SUCCEEDED,
    FAILED,
    ROLLED_BACK
}
