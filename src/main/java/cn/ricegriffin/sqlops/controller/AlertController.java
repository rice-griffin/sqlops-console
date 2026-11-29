package cn.ricegriffin.sqlops.controller;

import cn.ricegriffin.sqlops.alert.AlertEvent;
import cn.ricegriffin.sqlops.alert.SelfHealingService;
import cn.ricegriffin.sqlops.common.ApiResponse;
import cn.ricegriffin.sqlops.observability.MetricPoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final SelfHealingService selfHealingService;

    public AlertController(SelfHealingService selfHealingService) {
        this.selfHealingService = selfHealingService;
    }

    @GetMapping("/rules")
    public ApiResponse<Map<String, Object>> thresholds() {
        return ApiResponse.ok(selfHealingService.thresholds());
    }

    @GetMapping("/events")
    public ApiResponse<List<AlertEvent>> events(
            @RequestParam(required = false, defaultValue = "50") int limit) {
        return ApiResponse.ok(selfHealingService.history(limit));
    }

    @GetMapping("/paused")
    public ApiResponse<Map<String, String>> paused() {
        return ApiResponse.ok(selfHealingService.pausedSources());
    }

    /** 用一组指标手动触发评估与自愈，便于验证规则。 */
    @PostMapping("/evaluate")
    public ApiResponse<List<AlertEvent>> evaluate(@RequestBody MetricPoint point) {
        List<AlertEvent> events = selfHealingService.evaluate(point);
        return ApiResponse.ok(selfHealingService.heal(events, point));
    }
}
