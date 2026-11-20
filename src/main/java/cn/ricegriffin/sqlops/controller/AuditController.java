package cn.ricegriffin.sqlops.controller;

import cn.ricegriffin.sqlops.audit.AuditResult;
import cn.ricegriffin.sqlops.audit.SqlAuditEngine;
import cn.ricegriffin.sqlops.common.ApiResponse;
import cn.ricegriffin.sqlops.workflow.TicketService;
import cn.ricegriffin.sqlops.workflow.TicketSubmitRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final TicketService ticketService;
    private final SqlAuditEngine auditEngine;

    public AuditController(TicketService ticketService, SqlAuditEngine auditEngine) {
        this.ticketService = ticketService;
        this.auditEngine = auditEngine;
    }

    /** 只做规则校验，不写工单、不执行 SQL。 */
    @PostMapping("/preview")
    public ApiResponse<AuditResult> preview(@Valid @RequestBody TicketSubmitRequest request) {
        return ApiResponse.ok(ticketService.preview(request));
    }

    @GetMapping("/rules")
    public ApiResponse<List<String>> rules() {
        return ApiResponse.ok(auditEngine.ruleCodes());
    }
}
