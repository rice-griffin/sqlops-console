package cn.ricegriffin.sqlops.workflow;

import jakarta.validation.constraints.NotBlank;

/** 工单提交与审核预览共用入参。 */
public record TicketSubmitRequest(
        @NotBlank(message = "数据源不能为空") String datasource,
        @NotBlank(message = "SQL 不能为空") String sql,
        @NotBlank(message = "提交人不能为空") String applicant
) {
}
