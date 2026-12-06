# AGENTS.md — CHMSTS 开发约束

本文件是**黄牛蓄养管理与屠宰溯源系统（CHMSTS）**的强制开发约束。任何后续修改都必须遵守。
完整需求见 [docs/DEVELOPMENT_TASK.md](docs/DEVELOPMENT_TASK.md)，设计与进度见 `docs/`。

---

## 1. 项目定位（最容易做错的地方）

- 服务对象是**黄牛蓄养及屠宰经营者（广义屠户）**，不是传统肉牛养殖场。
- 业务主线：**外地采购运输 → 入场登记 → 过渡蓄养 → 用途分流 → 屠宰 → 分割 → 配送 → 签收 → 上桌时效**。
- **不得**把系统做成"肉牛全生命周期养殖管理系统"（不要疫苗/繁育/犊牛/牧场草料那一套）。
- 蓄养周期以 **2—14 天**为主，少量可达 30 天；这是**过渡性蓄养**，不是长周期育肥。

## 2. 技术栈（不得擅自替换）

| 层级 | 选型 |
|---|---|
| 语言 | Java 17（源码级别；本机用 JDK 21 编译运行） |
| 框架 | Spring Boot 3.3.x 单体应用 |
| 构建 | Maven |
| 持久化 | Spring Data JPA + H2 文件数据库（默认）；后续可切 MySQL 8 |
| 模板 | Thymeleaf |
| 样式 | Bootstrap 5（**本地静态资源**，`src/main/resources/static/vendor/`） |
| 图表 | ECharts 5（本地静态资源） |
| 二维码 | ZXing（可选功能） |
| 测试 | JUnit 5 |

禁止：微服务、Redis、消息队列、Docker、付费 API、大模型 API、独立前端开发服务器、运行时 CDN 依赖。

## 3. 分层与代码约定

```
com.chmsts
├── ChmstsApplication
├── config/        # 配置类、Demo 初始化、全局异常处理、数据格式化
├── controller/    # 只做参数绑定、调用 Service、选模板；不写业务规则
├── service/       # 全部业务规则、状态机校验、事务边界
├── repository/    # Spring Data JPA 接口
├── entity/        # JPA 实体
├── dto/           # 视图/接口传输对象
├── enums/         # 业务枚举（含中文 label）
├── exception/     # 业务异常 + 统一错误页
└── synthetic/     # SyntheticDataGenerator 及其校验器
```

- **金额一律 `BigDecimal`**（`@Column(precision = 12, scale = 2)`），禁止 `double/float`。
- **业务时间一律 `java.time`**（`LocalDateTime` / `LocalDate`）。
- 业务编号使用业务字面量（`cattleNo`、`batchNo`、`recordNo`…），数据库主键只用于内部关联。
- 实体关联**只使用 `@ManyToOne`**（默认 EAGER）；不建 `@OneToMany` 集合，子记录通过 Repository 查询。
  这样 `spring.jpa.open-in-view=false` 也不会触发懒加载异常。
- 模板中**不得硬编码业务数据**；所有统计必须来自数据库实时计算。

## 4. 状态机（唯一入口：`CattleStatusService`）

`CattleStatus`：`HOLDING` 在栏蓄养 / `QUARANTINED` 隔离观察 / `RESERVED_FOR_BREEDING` 留种繁育 /
`PENDING_SLAUGHTER` 待屠宰 / `SLAUGHTERED` 已屠宰。

允许的转换**仅限**以下 7 条：

```
HOLDING              -> QUARANTINED
QUARANTINED          -> HOLDING
HOLDING              -> RESERVED_FOR_BREEDING
RESERVED_FOR_BREEDING-> HOLDING
HOLDING              -> PENDING_SLAUGHTER
PENDING_SLAUGHTER    -> HOLDING
PENDING_SLAUGHTER    -> SLAUGHTERED
```

硬性禁止：隔离直接屠宰、已屠宰复活、对已屠宰牛新增饲喂/体重/健康记录、重复屠宰、
超出栏舍容量、负数重量/金额/库存。每次状态变更必须写 `cattle_status_log`（时间 + 原因）。

肉品配送状态 `MeatStatus`（`SPLIT/DISPATCHED/SIGNED/SERVED`）**独立枚举**，不得混入 `CattleStatus`。

## 5. 数据约束（Service 层强制，不能只靠界面）

- 分割重量合计 ≤ 对应胴体重量。
- 时间链：入场 < 蓄养记录 < 屠宰；屠宰 ≤ 分割 ≤ 出库 ≤ 配送 ≤ 签收 ≤ 上桌。
- 已屠宰黄牛 `pen = null` 且必须释放栏舍占用；未屠宰黄牛不得存在屠宰/肉品记录。
- 一头黄牛最多一条 `COMPLETED` 屠宰记录。
- 栏舍占用数 = 该栏舍下未屠宰黄牛数，必须 ≤ `pen.capacity`。

## 6. 鲜度时效

- 默认目标 **240 分钟**，存于 `system_config`（key `freshness.limit.minutes`），可在系统配置页修改。
- 分档：`< 180` 正常；`180 ≤ x < 240` 临近时效上限；`= 240` 已达到；`> 240` 超出。
- 分别计算：屠宰→当前、屠宰→签收、屠宰→上桌。
- **无上桌时间不得用签收时间冒充**；四小时仅为经营指标，不得表述为食品安全判定。

## 7. 合成数据

- 独立 `SyntheticDataGenerator`，**首次启动自动初始化**，已有数据不重复生成，可显式重置。
- 固定随机种子（默认 **42**，可配置），100 头黄牛主体记录。
- 状态分布精确：在栏 50 / 待宰 15 / 隔离 5 / 留种 5 / 已屠宰 25。
- 必须**确定性构造**（非概率碰运气）：正常配送完成、配送中、临近 60 分钟、已超时、
  待宰前检查、隔离中、留种中，每种场景都真实存在。
- 必须在生成后跑**一致性校验**并输出报告；导出 CSV（UTF-8）与 JSON 到 `data/synthetic/`。
- 严禁手工编写固定记录冒充生成器；严禁把 demo 比例说成真实产业统计。

## 8. 验收纪律

- 每个阶段必须**真实执行** `mvn test` / 启动 / 页面访问，禁止编造结果、日志或截图。
- 不得以"接口存在"作为功能完成的唯一依据；必须有实际操作证据。
- 未验证的功能不得宣称完成。
- 不得破坏工作目录内与本项目无关的文件；不得修改全局环境配置（Maven 装在项目 `.tools/` 内）。

## 9. 本地构建与运行（已验证）

```powershell
# 路径按本机实际替换：JDK 需 17—23，Maven 3.9.x（可解压到项目 .tools/apache-maven-3.9.9/）
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot'   # 示例路径
$mvn = '.\.tools\apache-maven-3.9.9\bin\mvn.cmd'                     # 相对项目根
& $mvn -q -DskipTests package
java -jar target\chmsts-0.1.0-SNAPSHOT.jar
```

- 访问地址：<http://localhost:8080>
- H2 文件数据库：`data/db/chmsts.mv.db`
- 合成数据导出：`data/synthetic/`，校验报告：`data/reports/`
- 启动脚本：`scripts\start-demo.ps1`；重置脚本：`scripts\reset-demo.ps1`

## 10. 明确排除（V0.1 不做）

AI 疾病诊断、物联网、区块链溯源、完整遗传育种、屠宰机械控制、政府检疫对接、实时物流定位、
支付、多租户、生产级食品安全认证、复杂登录与 RBAC。
