package cn.ricegriffin.sqlops.alert;

import cn.ricegriffin.sqlops.config.SqlOpsProperties;
import cn.ricegriffin.sqlops.datasource.DataSourceRegistry;
import cn.ricegriffin.sqlops.observability.MetricPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SelfHealingServiceTest {

    private SelfHealingService service;

    @BeforeEach
    void setUp() {
        service = new SelfHealingService(new SqlOpsProperties(), new DataSourceRegistry());
    }

    private MetricPoint point(int connections, double qps, long slow, boolean reachable) {
        return new MetricPoint("local-mysql", System.currentTimeMillis(),
                qps, connections, slow, reachable);
    }

    @Test
    void 指标正常时不产生告警且解除暂停() {
        MetricPoint healthy = point(10, 100, 5, true);
        List<AlertEvent> events = service.evaluate(healthy);
        assertTrue(events.isEmpty());
        service.heal(events, healthy);
        assertFalse(service.isPaused("local-mysql"));
    }

    @Test
    void 连接数超阈值触发告警并暂停该实例() {
        MetricPoint high = point(200, 100, 5, true);
        List<AlertEvent> events = service.evaluate(high);
        assertEquals(1, events.size());
        assertEquals(SelfHealingService.CONNECTIONS_HIGH, events.get(0).ruleCode());

        List<AlertEvent> healed = service.heal(events, high);
        assertTrue(healed.get(0).healAction().contains("暂停"));
        assertTrue(service.isPaused("local-mysql"));
        assertEquals(1, service.history(10).size());

        service.heal(service.evaluate(point(10, 100, 5, true)), point(10, 100, 5, true));
        assertFalse(service.isPaused("local-mysql"));
    }

    @Test
    void 同时命中多条规则时逐条产生事件() {
        List<AlertEvent> events = service.evaluate(point(300, 9000, 100, true));
        assertEquals(3, events.size());
        assertTrue(events.stream().anyMatch(e -> SelfHealingService.QPS_SPIKE.equals(e.ruleCode())));
        assertTrue(events.stream().anyMatch(e -> SelfHealingService.SLOW_QUERY_BURST.equals(e.ruleCode())));
    }

    @Test
    void 探活失败产生最高等级事件() {
        List<AlertEvent> events = service.evaluate(point(0, 0, 0, false));
        assertEquals(1, events.size());
        assertEquals("BLOCK", events.get(0).level());
        assertEquals(SelfHealingService.DS_UNREACHABLE, events.get(0).ruleCode());
    }

    @Test
    void 阈值清单可读() {
        assertEquals(180, service.thresholds().get("connectionsThreshold"));
        assertTrue(service.thresholds().containsKey("qpsThreshold"));
    }
}
