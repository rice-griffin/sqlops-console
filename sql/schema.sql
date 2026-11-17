-- 工单元数据库：记录变更工单、审核结论、执行结果与回滚语句
CREATE DATABASE IF NOT EXISTS sqlops DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE sqlops;

CREATE USER IF NOT EXISTS 'sqlops'@'%' IDENTIFIED BY 'sqlops123';
GRANT ALL PRIVILEGES ON sqlops.* TO 'sqlops'@'%';
FLUSH PRIVILEGES;

DROP TABLE IF EXISTS sql_ticket;
CREATE TABLE sql_ticket (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    datasource      VARCHAR(64)  NOT NULL COMMENT '目标数据源名称',
    sql_text        TEXT         NOT NULL COMMENT '待执行 SQL 原文',
    sql_type        VARCHAR(16)  NOT NULL COMMENT 'SELECT/INSERT/UPDATE/DELETE/DDL',
    target_table    VARCHAR(128) DEFAULT NULL COMMENT '解析出的目标表',
    status          VARCHAR(24)  NOT NULL COMMENT '工单状态',
    risk_level      VARCHAR(16)  NOT NULL DEFAULT 'INFO',
    audit_summary   VARCHAR(512) DEFAULT NULL COMMENT '审核结论摘要',
    rollback_sql    TEXT         DEFAULT NULL COMMENT '执行前生成的反向语句',
    affected_rows   BIGINT       NOT NULL DEFAULT 0,
    applicant       VARCHAR(64)  NOT NULL,
    error_message   VARCHAR(512) DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    executed_at     DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_status_created (status, created_at),
    KEY idx_datasource (datasource)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'SQL 变更工单';

DROP TABLE IF EXISTS ds_instance;
CREATE TABLE ds_instance (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    name            VARCHAR(64)  NOT NULL COMMENT '数据源名称',
    ds_type         VARCHAR(24)  NOT NULL COMMENT 'MYSQL/STARROCKS/CLICKHOUSE',
    host            VARCHAR(128) NOT NULL,
    port            INT          NOT NULL,
    schema_name     VARCHAR(64)  NOT NULL,
    username        VARCHAR(64)  NOT NULL,
    password_enc    VARCHAR(256) NOT NULL COMMENT '加密后的口令，生产环境接密钥管理',
    enabled         TINYINT      NOT NULL DEFAULT 1,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '纳管数据源';

DROP TABLE IF EXISTS alert_event;
CREATE TABLE alert_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    rule_code       VARCHAR(64)  NOT NULL,
    level           VARCHAR(16)  NOT NULL,
    datasource      VARCHAR(64)  NOT NULL,
    metric_value    DOUBLE       NOT NULL,
    message         VARCHAR(512) NOT NULL,
    heal_action     VARCHAR(512) DEFAULT NULL COMMENT '自愈动作及结果',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_rule (rule_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '告警与自愈事件';

-- 业务演示表，用于验证审核规则与回滚语句
DROP TABLE IF EXISTS t_order;
CREATE TABLE t_order (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL COMMENT '下单用户',
    amount      DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '订单金额',
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待支付 1 已支付 2 已取消',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_id (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单表';
