# 技术调研：多数据源 SQL 审核

> 记录于平台开发前期，用于确定「一套规则链如何覆盖 MySQL / StarRocks / ClickHouse」。

## 1. 问题

平台要纳管三类数据源，如果为每种数据源写一套审核逻辑，会出现三份规则代码、三份测试、三套结论格式，后续加一条规则要改三处。需要先确认三者在「连接」和「语句形态」上的共性有多大。

## 2. 连接层调研

| 方案 | 做法 | 结论 |
| --- | --- | --- |
| A. 各自原生驱动 | MySQL 用 `mysql-connector-j`，StarRocks 复用 MySQL 驱动，ClickHouse 用 `clickhouse-jdbc` | 引入两套驱动，连接参数、超时、元数据接口都不同 |
| B. 统一 MySQL 协议 | 三者都连各自的 MySQL 协议端口，只用 `mysql-connector-j` | 连接层统一；代价是放弃 ClickHouse 原生协议的批量写入特性 |
| C. 中间层代理 | 前面放一个 Proxy，平台只连代理 | 多一跳，运维成本高，小项目不必要 |

选 B。管控平台执行的是低频的审核、DDL、巡检查询，不需要 ClickHouse 原生协议的高吞吐写入能力。实际端口：

| 数据源 | MySQL 协议端口 | 开启方式 |
| --- | --- | --- |
| MySQL | 3306 | 默认 |
| StarRocks | 9030 | FE 的 `query_port` |
| ClickHouse | 9004 | `mysql_port` 配置项 |

统一之后 `ConnectionProfile.jdbcUrl()` 只有 host / port / schema 三个变量，`DataSourceRegistry` 里每个实例一个 Hikari 连接池，驱动类固定为 `com.mysql.cj.jdbc.Driver`。

验证方法：分别用 `SHOW GLOBAL STATUS`、`SELECT 1`、`information_schema.TABLES` 在三类实例上跑一遍。StarRocks 与 ClickHouse 对部分 MySQL 系统表和状态变量支持不完整，所以巡检项里对读不到的情况一律返回 `UNKNOWN`，不能当成 `PASS` — 这一条写进了 `HealthInspectionService` 的实现。

## 3. 语句解析方案对比

| 方案 | 优点 | 缺点 |
| --- | --- | --- |
| 完整 SQL Parser（ANTLR / Alibaba Druid） | 语法树精确，能拿到列、表达式、子查询 | 三种方言语法不同，要维护三套 grammar；依赖体积大 |
| 正则 + 轻量词法分析 | 无额外依赖，规则改动成本低 | 复杂嵌套语句可能误判 |
| 交给目标库 `EXPLAIN` 判定 | 方言由数据库自己处理 | 需要先连库，且 DDL 的 EXPLAIN 支持不一致 |

选第二种，并用两条约束兜住误判风险：

1. 一次工单只允许一条语句（`DANGEROUS_STATEMENT` 规则拦截多语句），从源头降低解析复杂度。
2. 解析结果只用于「判定类型 / 定位目标表 / 判断是否带 WHERE、LIMIT」，不用于改写 SQL，误判最多影响规则结论，不会改写用户语句。

`SqlStatementParser` 实现要点：

- 先去 `--` 行注释和 `/* */` 块注释，避免注释里的关键字干扰判断。
- 拆句时维护单引号、双引号、反引号三个状态位，跳过字符串里的分号。
- 目标表支持 `db.table` 与反引号写法，取最后一段并剥掉括号。
- `CREATE TABLE IF NOT EXISTS` 之类的噪声词用跳过集合处理。

## 4. 规则设计

规则统一抽象为 `AuditRule`，输出 `BLOCK / WARN / INFO` 三级结论。分级依据是「是否可逆」和「影响面」：

| 规则 | 等级 | 判定依据 |
| --- | --- | --- |
| `DML_WHERE_REQUIRED` | BLOCK | 无 WHERE 的 UPDATE / DELETE 会全表生效 |
| `DANGEROUS_STATEMENT` | BLOCK | DROP / TRUNCATE 不可逆；多语句绕过单条审核 |
| `DDL_NAMING` | BLOCK / WARN | 命名不合规 BLOCK，缺 COMMENT 只 WARN |
| `LARGE_TABLE_CHANGE` | WARN | EXPLAIN 预估行数超过 100 万，可能长锁表 |
| `AFFECTED_ROWS` | WARN | DML 影响超过 5000 行，建议分批 |
| `SELECT_LIMIT` | WARN | 大表查询无 LIMIT，可能拖垮实例 |

阈值放在 `application.yml` 的 `sqlops.audit.*`，通过 `SqlOpsProperties` 注入，改配置不用改代码。

影响行数预估的处理：`SqlExecutor.estimateAffectedRows()` 先跑 `EXPLAIN` 取 `rows` 列；StarRocks / ClickHouse 的 EXPLAIN 输出没有这一列时，退化为 `SELECT COUNT(*) FROM <table>` 作为保守上界。目标库不可达时返回 0，不让探活失败阻断规则链本身。

## 5. 方言差异清单

| 能力 | MySQL | StarRocks | ClickHouse | 平台处理 |
| --- | --- | --- | --- | --- |
| `EXPLAIN` 返回 `rows` | 支持 | 部分版本不支持 | 不支持 | 退化成表行数统计 |
| `information_schema.STATISTICS` | 支持 | 部分支持 | 不支持 | 巡检项标记 UNKNOWN |
| `SHOW GLOBAL STATUS` | 支持 | 变量集合不同 | 不支持 | 采不到时保持空窗口 |
| DDL 在线变更语法 | 多样 | 自有语法 | 自有语法 | 只给 WARN，不自动生成 DDL |
| 多语句执行 | 需显式开启 | 不支持 | 不支持 | 平台逐条执行回滚语句 |

## 6. 结论与后续

统一 MySQL 协议 + 轻量解析 + 分级规则链，覆盖了三类数据源的共性场景，代码量约为三套独立实现的一半。方言差异集中在「预估行数」和「巡检元数据读取」两处，用降级策略处理，不让个别能力缺失影响主流程。

后续可补充：

- 按数据源类型启用不同的规则子集（例如 ClickHouse 的 MergeTree 建表规范）。
- 引入方言感知的 AST，把列级权限、索引建议等细粒度规则加进来。
- 把 `ds_instance.password_enc` 接到密钥管理，去掉本地明文配置。
