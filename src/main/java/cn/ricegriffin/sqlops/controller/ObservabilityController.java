package cn.ricegriffin.sqlops.controller;

import cn.ricegriffin.sqlops.common.ApiResponse;
import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import cn.ricegriffin.sqlops.observability.HealthCheckItem;
import cn.ricegriffin.sqlops.observability.HealthInspectionService;
import cn.ricegriffin.sqlops.observability.MetricCollector;
import cn.ricegriffin.sqlops.observability.MetricPoint;
import cn.ricegriffin.sqlops.observability.MetricsHolder;
import cn.ricegriffin.sqlops.observability.SlowLogParser;
import cn.ricegriffin.sqlops.observability.SlowQuery;
import cn.ricegriffin.sqlops.observability.SlowQueryStat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@RestController
public class ObservabilityController {

    private static final String DEFAULT_DATASOURCE = "local-mysql";

    private final MetricsHolder holder;
    private final MetricCollector collector;
    private final HealthInspectionService inspectionService;
    private final SqlOpsProperties properties;

    public ObservabilityController(MetricsHolder holder,
                                   MetricCollector collector,
                                   HealthInspectionService inspectionService,
                                   SqlOpsProperties properties) {
        this.holder = holder;
        this.collector = collector;
        this.inspectionService = inspectionService;
        this.properties = properties;
    }

    @GetMapping("/api/metrics")
    public ApiResponse<List<MetricPoint>> metrics(
            @RequestParam(required = false, defaultValue = "") String datasource,
            @RequestParam(required = false, defaultValue = "60") int limit) {
        return ApiResponse.ok(holder.recentByDatasource(datasource, limit));
    }

    @PostMapping("/api/metrics/sample")
    public ApiResponse<List<MetricPoint>> sampleOnce() {
        return ApiResponse.ok(collector.sampleOnce());
    }

    /** 读取服务端配置的慢日志文件并聚合；文件不存在时返回空列表而不是报错。 */
    @GetMapping("/api/observability/slow-queries")
    public ApiResponse<List<SlowQueryStat>> slowQueries(
            @RequestParam(required = false, defaultValue = "10") int limit) {
        Path path = Path.of(properties.getObservability().getSlowLogPath());
        if (!Files.isReadable(path)) {
            return ApiResponse.ok(List.<SlowQueryStat>of());
        }
        try {
            List<SlowQuery> queries = SlowLogParser.parseFile(path);
            return ApiResponse.ok(SlowLogParser.summarize(queries, limit));
        } catch (Exception e) {
            return ApiResponse.ok(List.<SlowQueryStat>of());
        }
    }

    /** 直接提交日志文本做聚合，便于在没有服务器文件权限时演示。 */
    @PostMapping(value = "/api/observability/slow-queries/parse",
            consumes = MediaType.TEXT_PLAIN_VALUE)
    public ApiResponse<List<SlowQueryStat>> parseSlowLog(
            @RequestBody String content,
            @RequestParam(required = false, defaultValue = "10") int limit) {
        return ApiResponse.ok(SlowLogParser.summarize(SlowLogParser.parse(content), limit));
    }

    @GetMapping("/api/health/inspection")
    public ApiResponse<List<HealthCheckItem>> inspection(
            @RequestParam(required = false, defaultValue = DEFAULT_DATASOURCE) String datasource) {
        return ApiResponse.ok(inspectionService.inspect(datasource));
    }

    @GetMapping(value = "/api/health/report", produces = "text/markdown;charset=UTF-8")
    public ResponseEntity<String> report(
            @RequestParam(required = false, defaultValue = DEFAULT_DATASOURCE) String datasource) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/markdown;charset=UTF-8"))
                .body(inspectionService.report(datasource));
    }
}
