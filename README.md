# SQLOps Console

面向 MySQL / StarRocks / ClickHouse 的一站式数据库管控平台。把日常数据库变更从「人工登录实例执行」收敛为「提交工单 → 规则审核 → 受控执行 → 生成回滚语句」的闭环，并配套慢查询分析、性能指标看板、健康巡检和告警自愈。

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring%20Boot](https://img.shields.io/badge/Spring%20Boot-3.2-brightgreen) ![Vue](https://img.shields.io/badge/Vue-3-green) ![CI](https://github.com/rice-griffin/sqlops-console/actions/workflows/ci.yml/badge.svg) ![License](https://img.shields.io/badge/license-MIT-blue)

---

## 为什么做这个

多人共用一个数据库实例时，最容易出问题的不是 SQL 写不出来，而是变更过程缺少约束：一条没有 `WHERE` 的 `UPDATE`、一次没有评估影响行数的大表 DDL、事后无法还原的删数操作。与此同时，慢查询日志散落在各个实例上，DBA 排查问题往往要连多台机器翻文件。

SQLOps Console 把这两件事放到同一个控制台里：

- **变更侧**：所有 DDL / DML 必须走工单，审核规则作为可执行代码落地，执行前留快照、执行后留回滚语句。
- **观测侧**：慢查询日志离线解析成 TopN 指纹，实例指标定时采样成看板，巡检项按阈值自动评级并输出报告。

## 功能

### 1. SQL 工单与自动化审核

- 提交工单时自动识别语句类型（SELECT / INSERT / UPDATE / DELETE / DDL）与目标表。
- 规则链逐条校验，产出 BLOCK / WARN / INFO 三级结论与可读的驳回原因：

  | 规则 | 说明 |
  | --- | --- |
  | `DML_WHERE_REQUIRED` | UPDATE / DELETE 缺少 WHERE 直接拦截 |
  | `DANGEROUS_STATEMENT` | DROP DATABASE / TRUNCATE / 多语句拼接拦截 |
  | `DDL_NAMING` | 新建表、新增列必须符合 snake_case，缺少 COMMENT 给出警告 |
  | `LARGE_TABLE_CHANGE` | 预估行数超过阈值的大表 DDL 提示走在线变更 |
  | `AFFECTED_ROWS` | 影响行数超过阈值时要求分批执行 |
  | `SELECT_LIMIT` | 大表全量扫描且未加 LIMIT 给出警告 |

- 审核通过后才允许执行；执行前采集 before-image，自动生成反向 SQL（`INSERT` ←→ `DELETE`、`UPDATE` 恢复原值），DDL 明确标记为需人工复核。
- 执行动作放到独立线程池，不阻塞 Web 请求线程。

### 2. 多数据源接入

MySQL、StarRocks FE、ClickHouse 均可通过各自的 MySQL 协议端口接入，统一使用 `mysql-connector-j`，避免为每种数据源引入独立驱动。注册时先做 TCP 连通性探测，再做 `Connection.isValid()` 校验，连接池按实例隔离。

| 类型 | 默认端口 | 协议 |
| --- | --- | --- |
| MySQL | 3306 | MySQL Protocol |
| StarRocks | 9030 | MySQL Protocol (FE) |
| ClickHouse | 9004 | MySQL Protocol |

### 3. 可观测性

- **慢查询分析**：解析 MySQL Slow Log，提取 `Query_time` / `Lock_time` / `Rows_examined`，把字面量归一化成 SQL 指纹，按总耗时、平均耗时、扫描行数聚合 TopN。
- **指标看板**：定时采样 `Threads_connected`、`Questions`、`Slow_queries` 等状态变量，换算 QPS / 连接数并保留最近窗口数据，前端用 ECharts 绘制趋势。
- **健康巡检**：连接可用性、连接数水位、大表数量、慢查询数量、无主键表五个检查项，逐项给出实测值、阈值、等级和处理建议，可导出 Markdown 报告。

### 4. 告警自愈

基于指标阈值触发告警事件，按事件类型执行对应动作：连接数打满时回收空闲连接、数据源探活失败时自动摘除并重试、慢查询突增时记录指纹并限制后续工单执行。动作结果写回事件记录，便于复盘。

### 5. 前端控制台

Vue 3 + Element Plus + ECharts，包含总览看板、数据源管理、SQL 工单、慢查询 TopN、健康巡检五个页面。

## 架构

```mermaid
flowchart LR
    U[浏览器 / 控制台] -->|RESTful API| C[Controller 层]
    C --> W[工单服务 TicketService]
    C --> O[观测服务]
    W --> A[SQL 审核引擎]
    W --> R[回滚语句生成]
    W --> E[SQL 执行器]
    A --> P[语句解析器]
    E --> D[(数据源注册中心)]
    O --> D
    O --> S[慢日志解析]
    O --> M[指标采样 / 巡检]
    M --> H[告警自愈]
    D --> DB1[(MySQL)]
    D --> DB2[(StarRocks)]
    D --> DB3[(ClickHouse)]
    W --> X[(工单元数据库)]
```

后端分层：`controller` 只做参数校验与响应封装，`workflow` / `observability` / `alert` 承载业务逻辑，`audit` 与 `datasource` 是可独立测试的基础模块。审核引擎、语句解析器、回滚生成器、慢日志解析器都不依赖 Spring 容器，可以脱离数据库直接跑单元测试。

## 快速开始

### 准备

- JDK 17、Maven 3.8+、Node.js 20+
- MySQL 8.0（也可以使用 `docker compose up -d mysql` 启动本地实例）

### 1. 初始化元数据库

```bash
mysql -h127.0.0.1 -uroot -p < sql/schema.sql
mysql -h127.0.0.1 -uroot -p < sql/seed.sql
```

### 2. 启动后端

```bash
mvn spring-boot:run
# 默认监听 http://localhost:8080
```

数据库连接通过环境变量覆盖：

| 变量 | 默认值 |
| --- | --- |
| `SQLOPS_DB_HOST` | `127.0.0.1` |
| `SQLOPS_DB_PORT` | `3306` |
| `SQLOPS_DB_NAME` | `sqlops` |
| `SQLOPS_DB_USER` | `sqlops` |
| `SQLOPS_DB_PASSWORD` | `sqlops123` |

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
# 打开 http://localhost:5173
```

### 4. 一键启动（可选）

```bash
docker compose up -d --build
```

包含 MySQL 8、后端、前端 Nginx 三个服务，前端通过 `/api` 反向代理到后端。

## 接口示例

提交一条会被拦截的工单：

```bash
curl -X POST http://localhost:8080/api/tickets \
  -H 'Content-Type: application/json' \
  -d '{"datasource":"local-mysql","sql":"UPDATE t_order SET status = 1","applicant":"yuan"}'
```

返回：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "status": "REJECTED",
    "riskLevel": "BLOCK",
    "auditSummary": "UPDATE 语句缺少 WHERE 条件，已拦截",
    "findings": [
      { "code": "DML_WHERE_REQUIRED", "level": "BLOCK", "passed": false }
    ]
  }
}
```

先预览审核结果、不落库不执行：

```bash
curl -X POST http://localhost:8080/api/audit/preview \
  -H 'Content-Type: application/json' \
  -d '{"datasource":"local-mysql","sql":"ALTER TABLE t_order ADD COLUMN memo varchar(200)"}'
```

完整接口清单见 [docs/接口说明.md](docs/接口说明.md)。

## 测试

```bash
mvn test                                  # Java 单元测试
python -m unittest discover -s scripts/tests -v   # 脚本单元测试
```

测试用例覆盖审核规则链、语句解析、回滚语句生成、慢日志归一化、告警阈值判定。CI 会对后端、前端构建和脚本测试分别跑一遍，见 `.github/workflows/ci.yml`。

## 目录

```
sqlops-console/
├── src/main/java/cn/ricegriffin/sqlops/
│   ├── audit/          语句解析、审核规则、规则引擎
│   ├── datasource/     多数据源注册、探活、SQL 执行
│   ├── workflow/       工单状态机、执行、回滚语句生成
│   ├── observability/  慢日志解析、指标采样、健康巡检
│   ├── alert/          告警规则与自愈动作
│   ├── controller/     REST 接口
│   ├── config/         线程池、跨域
│   └── common/         统一响应与异常处理
├── frontend/           Vue 3 控制台
├── sql/                元数据库建表与初始化数据
├── scripts/            压测、巡检、慢日志报表脚本
├── docker/             Dockerfile 与 Nginx 配置
└── docs/               设计、接口、手册与调研记录
```

## 文档

- [架构设计](docs/架构设计.md)
- [接口说明](docs/接口说明.md)
- [使用手册](docs/使用手册.md)
- [技术调研：多数据源 SQL 审核](docs/技术调研-多数据源SQL审核.md)
- [压测与回滚实践](docs/压测与回滚实践.md)
- [巡检与告警自愈](docs/巡检与告警自愈.md)

## 后续计划

- [ ] 引入在线 DDL 工具对接，替换大表变更的人工复核
- [ ] 支持 binlog 解析生成更完整的 DML 回滚语句
- [ ] 工单审批流增加多人会签与执行窗口
- [ ] 指标数据落到时序库，支持更长周期回溯

## License

[MIT](LICENSE)
