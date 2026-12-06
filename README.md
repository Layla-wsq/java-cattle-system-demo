# CHMSTS · 黄牛蓄养管理与屠宰溯源系统

> Cattle Holding Management and Slaughter Traceability System
>
> Java 课程设计 V0.1 Demo · Spring Boot 3 单体应用 · 附带 100 头黄牛的完整合成业务数据

面向**黄牛蓄养与屠宰经营者（广义屠户）**的经营管理系统。业务主线是
`外地采购运输 → 入场登记 → 过渡蓄养 → 用途分流 → 屠宰 → 肉品分割 → 配送 → 商户签收 → 上桌时效`，
而不是传统的肉牛全生命周期养殖管理系统。

---

## 0. 环境准备（克隆后必读）

本仓库**自带 Maven Wrapper**，只需安装 **JDK 17—23**，Maven 由 wrapper 自动准备（首次运行联网下载约 9 MB）。

| 依赖 | 版本要求 | 说明 |
|---|---|---|
| JDK | **17 – 23**（推荐 21） | `pom.xml` 中 `java.version=17`；JDK 24+ 未验证 |
| Maven | 无需预装 | 使用仓库自带 `./mvnw`（wrapper 3.3.4，`distributionType=only-script`） |

```powershell
# 只需装 JDK
winget install --id EclipseAdoptium.Temurin.21.JDK

# 之后用自带 wrapper 构建，不必安装 Maven
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot'   # 改成你的 JDK 目录
.\mvnw.cmd -B -DskipTests package      # Linux/macOS 用 ./mvnw
.\mvnw.cmd -B test                     # 32 个自动化测试
```

### 关于 `.tools/` 目录

原开发机另有一份独立安装的 Maven（项目内 `.tools/apache-maven-3.9.9/`），**该目录已被 `.gitignore` 排除**，
仓库里不会出现。它只影响 `启动CHMSTS.bat` / `scripts/start-demo.ps1`：这两个脚本优先在 `.tools/` 下找 Maven，
找不到会回退到 `mvnw`，再找不到才提示手动安装。

README / AGENTS 中出现的 `D:\Codec\java-design\.tools\...`、`C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot`
**都是原作者本机示例，请替换为你自己的路径**。

由于 wrapper 已自带，**不需要**再手动准备 Maven；若仍想用独立 Maven 让脚本开箱即用，
把它解压到 `<项目根>/.tools/apache-maven-3.9.9/` 即可被脚本自动识别。

---

## 1. 技术栈

| 层级 | 选型 |
|---|---|
| 语言 | Java 17（源码级别，本机以 JDK 21 编译运行） |
| 框架 | Spring Boot 3.3.5（Web / Data JPA / Validation / Thymeleaf） |
| 构建 | Maven 3.9.9（**仓库自带 `./mvnw` wrapper**，无需预装；见 §0） |
| 数据库 | H2 文件数据库（默认，无需安装）；预留 MySQL 8 驱动 |
| 模板 | Thymeleaf 3 |
| 前端 | Bootstrap 5.3 + Bootstrap Icons + ECharts 5.5（**全部本地静态资源，不依赖 CDN**） |
| 测试 | JUnit 5 + Spring Boot Test + MockMvc |
| 二维码 | ZXing（依赖已引入，V0.1 未启用为验收项） |

---

## 2. 快速启动

### 2.1 双击启动（推荐，Windows）

项目根目录下有三个可直接双击的批处理文件：

| 文件 | 作用 | 说明 |
|---|---|---|
| `启动CHMSTS.bat` | 一键启动演示系统 | 探测 JDK → 必要时用项目内 Maven 打包 → 后台启动 → 自动打开浏览器 |
| `重置演示数据.bat` | 重新生成 Demo 数据 | 需输入 `RESET` 二次确认；须先启动应用 |
| `停止CHMSTS.bat` | 停止运行中的实例 | 释放 `target\`、`data\db\` 占用；关闭浏览器标签页**不会**停止服务 |
| `快捷方式设置.bat` | 桌面快捷方式 / 开机自启 / 停止服务 | 菜单式：创建桌面快捷方式、安装或取消开机自启、打开项目目录、停止实例 |

参数可透传，例如 `启动CHMSTS.bat -Port 8081`、`重置演示数据.bat -Seed 2026 -Count 120`。

#### 让它在下次开机后"一键可用"

1. 双击 `快捷方式设置.bat` → 选 **1**，桌面出现带品牌图标的「黄牛蓄养与屠宰溯源系统」。
   以后开机后双击该图标即可；脚本若检测到服务已在运行，会直接打开浏览器而不会重复启动。
2. 想做到**零点击**（登录 Windows 就自动运行）→ 同一菜单选 **2**；想取消选 **3**。

> 开机自启只是把一个快捷方式放进当前用户的「启动」文件夹
> （`%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup`），
> 不写注册表、不改系统服务、不需要管理员权限；删除该快捷方式即失效。

脚本选择 JDK 的规则：优先使用 **17—23** 之间的最高版本（Spring Boot 3.3 的稳妥区间），
本机 `JAVA_HOME` 若指向 JDK 27 会被自动跳过并提示，避免"启动即失败"。

### 2.2 命令行启动

```powershell
# 推荐
powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1

# 常用参数
powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1 -Port 8081   # 换端口
powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1 -Rebuild     # 强制重新打包
powershell -ExecutionPolicy Bypass -File scripts\start-demo.ps1 -NoBrowser   # 不自动开浏览器
```

脚本会依次完成：探测 JDK → 必要时打包 → 后台启动 → 等待端口就绪 → 打开浏览器。

**访问地址：<http://127.0.0.1:8080>**

首次启动会自动生成 100 头黄牛及全部关联业务数据，无需手工录入。

### 2.3 手动启动

```powershell
# 1) 指定 JDK 21（下面的路径是原作者本机示例，请替换为你自己的 JDK 目录）
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot'

# 2) 构建（用你自己的 Maven；或按 §0 把它放到 .tools/apache-maven-3.9.9/）
& mvn -B -DskipTests package
#    原作者本机写法：& .\.tools\apache-maven-3.9.9\bin\mvn.cmd -B -DskipTests package

# 3) 运行
& "$env:JAVA_HOME\bin\java.exe" -jar target\chmsts-0.1.0-SNAPSHOT.jar
```

可选参数：

```powershell
# 每次启动都重建演示数据（保证鲜度预警场景始终"新鲜"）
java -jar target\chmsts-0.1.0-SNAPSHOT.jar --spring.profiles.active=demo

# 换端口
java -jar target\chmsts-0.1.0-SNAPSHOT.jar --server.port=8081
```

### 2.4 重置演示数据

```powershell
# 双击 重置演示数据.bat，或：
powershell -ExecutionPolicy Bypass -File scripts\reset-demo.ps1
# 或：在「Demo 数据管理」页面输入 RESET 后点击重置
```

### 2.5 停止运行（释放目录占用）

**关闭浏览器标签页不会停止后端服务。** Java 进程仍在运行，`target\` 与 `data\db\` 会被锁住，
于是重新打包、移动或删除目录都会失败（例如报 `Unable to rename ...jar`）。

| 方式 | 操作 |
|---|---|
| 推荐 | 双击 `停止CHMSTS.bat`，或运行 `快捷方式设置.bat` 选 **5** |
| 命令行 | `powershell -ExecutionPolicy Bypass -File scripts\stop-demo.ps1` |
| 任务管理器 | 结束命令行中含 `chmsts-0.1.0-SNAPSHOT.jar` 的 `java.exe` |

停止脚本只会结束**命令行匹配本项目 jar** 的 java 进程，不会误杀其他 Java 程序；
停止后会自动校验端口是否释放、jar 是否已解锁。

> `Stop-Process` 是强制结束。H2 的 MVStore 具备崩溃恢复能力，下次启动会自动回放日志正常打开；
> 如果对数据特别谨慎，可先在「Demo 数据管理」页导出，或停止后执行 `重置演示数据.bat`。

### 2.6 测试与验收

```powershell
# JDK 路径为原作者本机示例，请替换；Maven 用你自己的（见 §0）
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot'
& mvn -B test                                                          # 32 个自动化测试
powershell -ExecutionPolicy Bypass -File scripts\verify-flows.ps1      # 21 项端到端验证（需先启动）
powershell -ExecutionPolicy Bypass -File scripts\capture-screenshots.ps1  # 真实页面截图
```
## 3. 功能一览

| 模块 | 路径 | 说明 |
|---|---|---|
| 经营总览 | `/` | 8 个核心指标、5 张图表（状态/产地/七日趋势/成本/去向）、待办与预警 |
| 黄牛档案 | `/cattle` | 多条件筛选、分页、新增入场、编辑、详情时间轴、状态转换、栏舍分配 |
| 调运批次 | `/transport-batches` | 批次列表、批次详情与批次内黄牛 |
| 蓄养管理 | `/holding` | 栏舍容量与占用、饲喂记录、健康观察、体重记录、转栏、隔离登记、成本汇总 |
| 留种管理 | `/breeding` | 留种决定登记（日期/原因/评价/计划配种）、取消留种 |
| 屠宰管理 | `/slaughter` | 屠宰计划 → 宰前检查 → 屠宰完成（胴体重量）、取消计划 |
| 肉品管理 | `/meat` | 按部位分割登记（9 个部位）、合计不超胴体、商户分配、鲜度展示 |
| 商户与订单 | `/merchants` | 12 家商户、按部位需求下单、确认/取消、订单履约金额 |
| 配送管理 | `/delivery` | 出库配送、商户签收、上桌登记、四小时鲜度三档预警 |
| 溯源查询 | `/trace` | 黄牛编号 / 耳标 / 调运批次 / 屠宰记录 / 肉品批次 五种入口反查 |
| Demo 数据管理 | `/demo` | 数据规模、20 项一致性校验、导出 CSV/JSON、显式重置、时效阈值配置 |

**界面说明**

- 左侧导航可折叠：**把鼠标移到左侧深色导航栏上**，其右侧中部会浮现一个带 `<` / `>` 的拉手，
  点击即可折叠/展开；不悬停时拉手自动渐隐。**收起后只保留图标（水平居中）**，
  鼠标悬停仍显示页面名称；折叠状态记在浏览器本地，翻页后保持。
- 顶栏右侧始终显示当前鲜度时效目标（默认 240 分钟）。

> V0.1 为经营者单角色系统，不含登录与 RBAC（任务书明确排除）。

---

## 4. 数据与文件位置

| 内容 | 路径 |
|---|---|
| H2 数据库文件 | `data/db/chmsts.mv.db` |
| 合成数据导出（12 个 CSV + `dataset.json` + `dataset_summary.json`） | `data/synthetic/` |
| 一致性校验报告（`.json` / `.md`） | `data/reports/` |
| 运行日志 | `logs/app.out.log`、`logs/chmsts.log` |
| 页面截图（15 张，Edge 无头真实渲染） | `artifacts/screenshots/` |

截图编号含义：`01`–`10` 为主体业务页面（经营总览 / 黄牛档案 / 蓄养 / 屠宰 / 肉品 / 配送超时 / 溯源 / Demo 数据）；
`11`–`15` 为侧边栏交互验证（折叠态、展开态、过渡 60 ms、过渡 120 ms、折叠手柄可见性）。
重新生成：`powershell -ExecutionPolicy Bypass -File scripts\capture-screenshots.ps1`（默认输出到本仓库 `artifacts/screenshots/`）。

CSV 为 UTF-8（带 BOM），Excel 可直接双击打开中文内容。

---

## 5. 核心业务约束（由 Service 层强制）

- 状态机仅允许 7 条边：在栏⇄隔离、在栏⇄留种、在栏⇄待宰、待宰→已屠宰；
  每次变更写入 `cattle_status_log`（时间 + 原因 + 操作人）。
- 隔离观察中的黄牛**不能直接屠宰**；已屠宰黄牛为终态，不能复活、不能新增饲喂/健康/体重记录。
- 一头黄牛最多一条已完成的屠宰记录，**禁止重复屠宰**；屠宰完成自动释放栏舍。
- 栏舍占用不得超过容量；已屠宰黄牛不占用栏舍。
- 肉品分割重量合计 **≤ 胴体重量**；时间链 分割 ≤ 出库 ≤ 配送 ≤ 签收 ≤ 上桌。
- 鲜度时效默认 240 分钟（可在 `/demo` 修改），分为正常 / 临近上限 / 已达到 / 超出；
  **没有上桌时间不得用签收时间冒充**，且该指标不作为食品安全判定依据。
- 金额使用 `BigDecimal`，时间使用 `java.time`，全部正数校验。

---

## 6. 工程结构

```text
CHMSTS/
├── pom.xml
├── README.md / AGENTS.md / .gitignore
├── docs/            DEVELOPMENT_TASK · SYSTEM_DESIGN · DATABASE_DESIGN · DEMO_GUIDE · DEVELOPMENT_LOG
├── data/            synthetic/（导出数据） reports/（校验报告） db/（H2 文件库）
├── 启动CHMSTS.bat        一键启动（双击）
├── 重置演示数据.bat      重置 Demo 数据（双击）
├── 停止CHMSTS.bat        停止运行中的实例（双击）
├── 快捷方式设置.bat      桌面快捷方式 / 开机自启 / 停止服务（双击）
├── scripts/         start-demo · stop-demo · reset-demo · shortcut-menu · verify-flows · capture-screenshots
├── artifacts/       screenshots/（15 张真实截图）· brand/（chmsts.ico 快捷方式图标、logo-source.svg 标志源文件）
├── src/main/java/com/chmsts/
│   ├── ChmstsApplication.java
│   ├── config/      配置属性、Demo 初始化、视图助手、全局模型属性
│   ├── controller/  11 个控制器
│   ├── service/     15 个业务服务（含状态机、鲜度、生成、导出）
│   ├── repository/  16 个 Spring Data JPA 接口
│   ├── entity/      16 张表对应实体
│   ├── dto/         表单与视图模型
│   ├── enums/       11 个业务枚举（含中文标签）
│   ├── exception/   业务异常与全局处理
│   └── synthetic/   合成数据生成器、一致性校验器、数据集导出器
├── src/main/resources/
│   ├── application.yml / application-demo.yml
│   ├── templates/   14 个页面 + 布局片段 + 错误页
│   └── static/      css/app.css · vendor/（Bootstrap、ECharts、图标，本地化）
└── src/test/java/com/chmsts/  service/ · synthetic/ · integration/
```

---

## 7. 常见问题

**Q：端口 8080 被占用？**
`scripts\start-demo.ps1 -Port 8081`，或 `java -jar ... --server.port=8081`。

**Q：提示找不到 JDK？**
安装 JDK 21（本项目已在 `C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot` 验证），
或设置 `JAVA_HOME` 指向任意 JDK 17+（源码 `java.version=17`）。

**Q：想换成 MySQL？**
`pom.xml` 已包含 `mysql-connector-j`。改 `spring.datasource.url/username/password`
并设置 `spring.jpa.hibernate.ddl-auto=update` 即可；表结构由 JPA 自动创建。

**Q：演示数据里的时间为什么会"变旧"？**
数据按生成时刻向前推算。若过了一两天看到鲜度预警变多，执行 `scripts\reset-demo.ps1`
重新生成即可（种子固定，结构完全一致）。

**Q：为什么没有删除黄牛的功能？**
任务书要求"已经产生后续业务记录的黄牛档案不得直接物理删除"，因此系统只提供状态流转
（如转入留种、待屠宰），不提供物理删除。

---

## 8. V0.1 明确不做

AI 疾病诊断、物联网设备接入、区块链溯源、完整遗传育种分析、自动化屠宰机械控制、
政府检疫平台对接、实时物流定位、支付系统、多租户、生产级食品安全认证、复杂登录与 RBAC。

---

## 9. 文档索引

- [任务书](docs/DEVELOPMENT_TASK.md)
- [系统设计](docs/SYSTEM_DESIGN.md)
- [数据库设计](docs/DATABASE_DESIGN.md)
- [演示指南](docs/DEMO_GUIDE.md)
- [开发日志](docs/DEVELOPMENT_LOG.md)
- [开发约束](AGENTS.md)
