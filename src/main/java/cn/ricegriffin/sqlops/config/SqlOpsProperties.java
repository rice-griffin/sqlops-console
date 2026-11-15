package cn.ricegriffin.sqlops.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * application.yml 中 sqlops.* 配置的强类型映射。
 */
@Component
@ConfigurationProperties(prefix = "sqlops")
public class SqlOpsProperties {

    private Audit audit = new Audit();
    private Metrics metrics = new Metrics();
    private Alert alert = new Alert();
    private Observability observability = new Observability();

    public Audit getAudit() { return audit; }
    public void setAudit(Audit audit) { this.audit = audit; }
    public Metrics getMetrics() { return metrics; }
    public void setMetrics(Metrics metrics) { this.metrics = metrics; }
    public Alert getAlert() { return alert; }
    public void setAlert(Alert alert) { this.alert = alert; }
    public Observability getObservability() { return observability; }
    public void setObservability(Observability observability) { this.observability = observability; }

    public static class Audit {
        private long largeTableThreshold = 1_000_000L;
        private long affectedRowsThreshold = 5_000L;
        private long selectLimitThreshold = 100_000L;

        public long getLargeTableThreshold() { return largeTableThreshold; }
        public void setLargeTableThreshold(long v) { this.largeTableThreshold = v; }
        public long getAffectedRowsThreshold() { return affectedRowsThreshold; }
        public void setAffectedRowsThreshold(long v) { this.affectedRowsThreshold = v; }
        public long getSelectLimitThreshold() { return selectLimitThreshold; }
        public void setSelectLimitThreshold(long v) { this.selectLimitThreshold = v; }
    }

    public static class Metrics {
        private long sampleIntervalMs = 10_000L;
        private int windowSize = 360;

        public long getSampleIntervalMs() { return sampleIntervalMs; }
        public void setSampleIntervalMs(long v) { this.sampleIntervalMs = v; }
        public int getWindowSize() { return windowSize; }
        public void setWindowSize(int v) { this.windowSize = v; }
    }

    public static class Alert {
        private int connectionsThreshold = 180;
        private long qpsThreshold = 5_000L;
        private int slowQueryThreshold = 50;

        public int getConnectionsThreshold() { return connectionsThreshold; }
        public void setConnectionsThreshold(int v) { this.connectionsThreshold = v; }
        public long getQpsThreshold() { return qpsThreshold; }
        public void setQpsThreshold(long v) { this.qpsThreshold = v; }
        public int getSlowQueryThreshold() { return slowQueryThreshold; }
        public void setSlowQueryThreshold(int v) { this.slowQueryThreshold = v; }
    }

    public static class Observability {
        private String slowLogPath = "/var/log/mysql/slow.log";

        public String getSlowLogPath() { return slowLogPath; }
        public void setSlowLogPath(String v) { this.slowLogPath = v; }
    }
}
