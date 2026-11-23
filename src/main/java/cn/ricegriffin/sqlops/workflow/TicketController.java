package cn.ricegriffin.sqlops.workflow;

import cn.ricegriffin.sqlops.audit.AuditResult;
import cn.ricegriffin.sqlops.common.ApiResponse;
import cn.ricegriffin.sqlops.datasource.ExecutionResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public ApiResponse<List<SqlTicket>> list() {
        return ApiResponse.ok(ticketService.recent());
    }

    @GetMapping("/{id}")
    public ApiResponse<SqlTicket> detail(@PathVariable long id) {
        return ApiResponse.ok(ticketService.find(id));
    }

    @PostMapping
    public ApiResponse<SqlTicket> submit(@Valid @RequestBody TicketSubmitRequest request) {
        return ApiResponse.ok(ticketService.submit(request));
    }

    /** 异步执行，返回一个 CompletableFuture，Spring MVC 会自动适配成异步响应。 */
    @PostMapping("/{id}/execute")
    public CompletableFuture<ApiResponse<ExecutionResult>> execute(@PathVariable long id) {
        return ticketService.executeAsync(id).thenApply(result -> ApiResponse.ok(result));
    }

    @PostMapping("/{id}/rollback")
    public ApiResponse<ExecutionResult> rollback(@PathVariable long id) {
        return ApiResponse.ok(ticketService.rollback(id));
    }

    @PostMapping("/preview")
    public ApiResponse<AuditResult> preview(@Valid @RequestBody TicketSubmitRequest request) {
        return ApiResponse.ok(ticketService.preview(request));
    }
}
