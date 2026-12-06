# 开发日志（DEVELOPMENT_LOG）

> 项目：黄牛蓄养管理与屠宰溯源系统（CHMSTS）V0.1 Demo
> 环境：Windows 11 · JDK 21（Microsoft OpenJDK 21.0.7）· Maven 3.9.9（项目内 `.tools/`）· Windows PowerShell 5.1
> 记录原则：只写**真实执行过**的动作与**真实出现**的问题，不事后美化。

---

## 阶段 0：环境检查与工程设计

### 已完成

- 阅读任务书 `黄牛蓄养开发任务书.md`，并复制为 `docs/DEVELOPMENT_TASK.md`。
- 工作目录 `D:\Codec\java-design` 检查：初始只有任务书一个文件，**无任何课程既有工程或代码**。
- 环境探测结论：
  - `java` / `javac` 为 **JDK 27.0.1**（`C:\Program Files\Java\jdk-27.0.1.0.3`）；
  - 另有 **Microsoft OpenJDK 21.0.7**（`C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot`）；
  - **未安装 Maven**，无 `.m2` 本地仓库，无 Gradle；
  - Maven Central 可访问（HTTP 200）；阿里云镜像返回 404（未使用）；
  - Git 2.52 可用。
- 决策：**装 Maven 到项目内** `.tools/apache-maven-3.9.9`（不改全局环境），
  构建运行统一使用 **JDK 21**（Spring Boot 3.3 的稳妥版本，JDK 27 过于超前）。
- 执行 `git init`（仅初始化仓库，**未创建提交**）。
- 建立目录骨架、`.gitignore`（忽略 `target/`、`.tools/`、`data/db/`、日志、IDE 文件）。
- 下载前端静态资源到 `static/vendor/`：Bootstrap 5.3.3、Bootstrap Icons 1.11.3、ECharts 5.5.1，
  **运行时不依赖 CDN**。
- 编写：`AGENTS.md`、`docs/SYSTEM_DESIGN.md`、`docs/DATABASE_DESIGN.md`、`README.md`、
  `docs/DEMO_GUIDE.md`、本日志。

### 技术决策

| 决策 | 说明 |
|---|---|
| Spring Boot 3.3.5 | 与 JDK 21 匹配，依赖齐全，无版本兼容风险 |
| 源码级别 Java 17 | 尊重任务书；本机 JDK 21 编译（`release 17` 语义） |
| 实体只用 `@ManyToOne` | 配合 `open-in-view=false`，避免模板渲染懒加载异常 |
| 屠宰计划与屠宰记录合表 | 同一条业务单的三个阶段，天然满足"一牛最多一条完成记录" |
| 转栏写 0 成本蓄养记录 | 不新增表即可保留栏舍变化历史 |
| 业务编号由 `CodeService` 生成 | 无数据库序列依赖，重置后不撞号 |

---

## 阶段 1：后端基础与合成数据

### 已完成

- `pom.xml`：web / data-jpa / thymeleaf / validation / h2 / mysql-connector-j / zxing / lombok / test。
- 16 个实体（`entity`）、16 个 Repository、11 个枚举、11 个 DTO 表单。
- 服务层 15 个：`CattleService`、`CattleStatusService`、`PenService`、`HoldingService`、
  `BreedingService`、`SlaughterService`、`MeatService`、`DeliveryService`、`OrderService`、
  `TraceService`、`DashboardService`、`ConfigService`、`CodeService`、`DemoDataService`、
  `ReferenceDataService`；另有 `FreshnessService`、`ViewHelper`。
- H2 文件库配置：`jdbc:h2:file:./data/db/chmsts`，`ddl-auto=update`，`open-in-view=false`。
- `SyntheticDataGenerator`：固定种子生成 100 头黄牛及全部关联数据，
  七类演示场景**确定性构造**；`ConsistencyValidator` 20 项校验；
  `DatasetExporter` 输出 12 个 CSV + `dataset.json` + `dataset_summary.json` + 校验报告。
- `DemoDataInitializer`：首次启动自动生成；已有数据跳过；`demo` profile 强制重建。

### 遇到的问题与修复

1. **javac 报"非法字符 '\ufeff'"（整个文件 60+ 行全部解析失败）**
   原因：用 Windows PowerShell 5.1 `Set-Content -Encoding UTF8` 回写 Java 源文件时写入了 UTF-8 BOM。
   修复：统一用 .NET `UTF8Encoding($false)` 去 BOM，并约定 **Java/YAML/HTML 源文件一律 UTF-8 无 BOM**。
   （后续发现 PowerShell 5.1 读取**无 BOM 的 .ps1** 会按 ANSI 解码导致中文乱码，
   所以 **.ps1 脚本必须带 BOM**，两种规则并存，已记录在文档里。）

2. **`TrendSeries` 编译错误：找不到 `setSeriesAName`**
   原因：DTO 只有 `@Getter`。修复：补 `@Setter`。

3. **`result.statusCounts().put(...)` 无法编译**
   原因：Lombok 生成的是 `getStatusCounts()`，且我误留了一个同名私有方法。
   修复：改为 `getStatusCounts()`，删除冗余方法。

4. **生成器首次跑通前调整**：常规称重要在屠宰后停止，
   因此给 `createRoutineWeight` 增加 `limit` 参数，屠宰链传入 `slaughterTime - 10min`。

### 阶段验收（真实执行）

```
mvn -B test  →  Tests run: 6, Failures: 0, Errors: 0
```

生成结果（seed=42）：

| 表 | 行数 |
|---|---|
| cattle | 100 |
| supplier / transport_batch / pen / merchant | 8 / 12 / 8 / 12 |
| holding_record | 1211 |
| health_record | 198 |
| weight_record | 91 |
| cattle_status_log | 175 |
| breeding_record | 5 |
| slaughter_record | 29（25 完成 + 4 计划） |
| meat_batch | 159 |
| delivery_record | 134 |

一致性校验 **20/20 通过**（报告：`data/reports/consistency_report.md`）。
`mvn package` 生成 `target/chmsts-0.1.0-SNAPSHOT.jar`（55 MB）。

---

## 阶段 2：核心业务页面

### 已完成

- 11 个控制器：Dashboard / Cattle / TransportBatch / Holding / Breeding / Slaughter /
  Meat / Merchant / Delivery / Trace / DemoData。
- 14 个页面 + 布局片段 + 2 个错误页：总览、黄牛列表/表单/详情（时间轴）、批次列表/详情、
  蓄养总览/明细/隔离、留种、屠宰列表/计划/详情、肉品列表/分割、商户列表/订单表单/详情、
  配送、溯源搜索/结果/批次结果、Demo 管理。
- 前端：本地 Bootstrap 5 + 图标 + ECharts；`app.css` 统一后台风格（侧边栏、指标卡、
  表格、状态标签、时间轴、进度条），无渐变与装饰动画。
- 交互细节：供应商 → 调运批次联动过滤、栏舍下拉显示"空余 n"、分割页合计实时提示。

### 遇到的问题与修复

1. **首个 JAR 启动时使用 `Start-Process` 重定向管道导致挂起**
   原因：`RedirectStandardOutput` 后未读取流，缓冲区写满阻塞 JVM。
   修复：改用文件重定向（`logs/app.out.log`）。

2. **全部页面 200 但 POST 表单一直落回表单页**
   根因是**脚本**取下拉值时正则匹配到占位空 option，选了 `supplierId=1` 却配 `transportBatchId=12`
   （广东批次），被 `CattleService` 的"批次必须属于该供应商"校验拦下。
   修复：页面 option 增加 `data-supplier`，并新增供应商→批次联动过滤（真实 UX 改进）；
   脚本改为按 `data-supplier` 取匹配批次。

3. **创建黄牛报"栏舍 PEN-01 已满（12/12）"**
   这是正确的业务拦截，但界面没有提示剩余容量。
   修复：栏舍下拉改为 `PenView` 渲染并显示"容量 / 空余"，脚本据此选择有空位的栏舍。

4. **访问不存在的路径返回 500**
   原因：`@ExceptionHandler(Exception.class)` 把 `NoResourceFoundException` 也接住了。
   修复：新增 404 处理器 + `error/not-found.html`（现在返回真正的 404）。

5. **表单缺参数（`meatBatchId=` 空值）返回 500**
   修复：`GlobalExceptionHandler` 增加 `MissingServletRequestParameterException` /
   `MethodArgumentTypeMismatchException` 处理，给出中文提示而不是 500。

6. **端到端脚本自身的问题（记录以免复现）**
   - `$home` 与 PowerShell 只读自动变量 `$HOME` 冲突 → 改名 `$homePage`；
   - PS 5.1 中 `Invoke-WebRequest` 不保持 Cookie，flash 提示丢失 → 统一使用 `WebSession`；
   - 待出库表其实在 `/delivery` 而不是 `/meat` → 修正取数页面；
   - 传入"未来时间"会触发后端时间校验 → 改为省略参数由服务端取当前时间。

### 阶段验收（真实执行）

- 应用启动成功（`Started ChmstsApplication in 7.5 seconds`），首次初始化生成 100 头牛。
- 15 个页面 HTTP 200（无 WhiteLabel / 500）。
- `scripts/verify-flows.ps1` 端到端 **21 项全部通过**：

```
新增入场登记 → 编号生成 → 饲喂登记 → 成本汇总 → 在栏→待屠宰 →
状态留痕 → 非法转换被阻止 → 计划 → 宰前检查 → 屠宰完成 → 状态同步 →
重复屠宰被阻止 → 分割批次 → 超量分割被阻止 → 出库配送 → 签收 → 上桌 →
按肉品批次溯源 → 按黄牛编号溯源
```

---

## 阶段 3：演示完善与测试

### 已完成

- 新增 `BusinessRulesTest`（16 项）与 `WebPageSmokeTest`（7 项），覆盖：
  状态机 7 条合法边与非法拦截、已屠宰终态、栏舍容量、重复屠宰、宰前检查前置、
  分割上限、配送时间链、鲜度分档（179/180/239/240/241）、无上桌时间不冒充、
  溯源（肉品批次/耳标）、状态留痕完整性、成本非负、页面渲染、表单校验、404、统计接口。
- `mvn test`：**29 项全部通过**（期间有 1 次失败：`redirectedUrlPattern("**/cattle/22")`
  不匹配 `/cattle/22`，改用 `redirectedUrl` 后通过）。
- 真实截图：用本机 Microsoft Edge 158 无头模式生成 10 张 PNG（`artifacts/screenshots/`），
  脚本 `scripts/capture-screenshots.ps1` 会做像素多样性检查，避免保存空白页。
- 脚本：`start-demo.ps1`（探测 JDK → 构建 → 启动 → 等端口 → 开浏览器）、
  `reset-demo.ps1`（带 RESET 确认的重置）。
- 文档：README、系统设计、数据库设计、演示指南、开发日志、AGENTS 约束。

### 遇到的问题与修复

1. **Edge 无头截图进程不退出，`Start-Process -Wait` 挂起 10 分钟以上**
   修复：加 `--virtual-time-budget=4000`，用 `Wait-Process -Timeout 45` 兜底并强制清理残留进程。

2. **打包时 `Unable to rename ... .jar to .jar.original`**
   原因：正在运行的应用占用 jar 文件。修复：先停进程再 `mvn package`（脚本里也做了同样处理）。

### 最终数据状态

- 通过 `/demo/reset` 重置为 **恰好 100 头黄牛**（种子 42）；
- 一致性校验 **20/20 通过**；
- 截图取自该最终数据集（首页指标卡显示 100）。

最终数据集规模（`/demo` 页面实测）：

| 表 | 行数 |
|---|---|
| cattle | 100 |
| supplier / transport_batch / pen / merchant | 8 / 12 / 8 / 12 |
| holding_record | 1182 |
| health_record | 190 |
| weight_record | 90 |
| cattle_status_log | 175 |
| breeding_record | 5 |
| supply_order / supply_order_item | 12 / 21 |
| slaughter_record | 29 |
| meat_batch | 169 |
| delivery_record | 129 |

### 收尾修正（最后一次构建）

- 资源不存在（如 `/cattle/999999`）从"业务错误页 200"改为 **真正的 404 页面**，
  与路径不存在的 404 行为统一；
- 重新打包、重启、逐页复验：25 个地址全部 200（`/not-exists` 与不存在的实体 ID 均返回 404）；
- `mvn test` 最终结果：**Tests run: 29, Failures: 0, Errors: 0**；
- 10 张截图在最终构建上重新采集并全部通过像素多样性检查。

---

## 交付后修正：品牌标志替换 + 图标字体修复

### 问题与根因

1. **侧边栏所有 `bi-*` 图标不显示**
   根因：`bootstrap-icons.min.css` 里字体地址是相对路径 `url("fonts/bootstrap-icons.woff2")`，
   而字体文件被放在 `static/vendor/` 根目录下，实际请求 `/vendor/fonts/...` **返回 404**，
   浏览器回退不到字形 → 图标全部空白。
   修复：把 `bootstrap-icons.woff` / `.woff2` 移动到 `static/vendor/fonts/`，与 CSS 引用路径对齐。

2. **左上角品牌位是"圆角矩形 + 牛字"色块**
   修复：改用设计方提供的 `Group 7.svg`（已放入 `static/img/logo.svg`）。

### 关于该 SVG 的适配判断（不是拍脑袋）

用 Edge 无头模式分别渲染到白底与 `#1b2026` 深底，再做像素统计：

- 内容包围盒四角取到的都是**背景色** → 是镂空剪影，不是白底方牌；
- 深底下取样：白 28,968 / 红(#B22222) 11,022 / 黑 5,998 像素，白色占非背景像素 63%；

因此判断该标志是**为深色背景设计的白+红+黑剪影**，直接放在深色侧边栏即可，
**不加任何底板/圆角容器**（正是用户不希望看到的样式）。

### 改动清单

| 文件 | 改动 |
|---|---|
| `static/img/logo.svg` | 新增（来自 `Group 7.svg`，18,658 字节） |
| `static/vendor/fonts/*` | 图标字体移入 `fonts/` 子目录 |
| `templates/fragments/layout.html` | 品牌位 `<div class="logo">牛</div>` → `<img class="logo" src="/img/logo.svg">`；新增 `<link rel="icon">` 使用同一 SVG 作为站点图标 |
| `static/css/app.css` | `.logo` 规则改为图片样式（38×38、`object-fit: contain`、去掉品牌色块与圆角） |

### 验收（真实执行）

```
GET /img/logo.svg                          200  image/svg+xml      18,658 bytes
GET /vendor/fonts/bootstrap-icons.woff2    200  font/woff2        130,396 bytes（修复前 404）
GET /vendor/fonts/bootstrap-icons.woff     200  font/woff         176,032 bytes（修复前 404）
```

页面像素级校验（Edge 无头截图 1680×900 后逐像素统计）：

| 区域 | 结果 | 结论 |
|---|---|---|
| 品牌标志区 x14-62 / y10-60 | 红 145 px、白 224 px | SVG 标志已真实渲染 |
| 导航图标列 x14-38 / y80-560 | 非背景像素 2,890 | Bootstrap Icons 已生效 |
| 对照空白区 x14-38 / y700-830 | 非背景像素 0 | 说明上面的计数确实来自字形 |

10 张交付截图已在新版本上重新采集。

---

## 交付后修正：一键启动 / 重置 / 快捷方式（含三个真实启动故障）

### 新增文件

| 文件 | 作用 |
|---|---|
| `启动CHMSTS.bat` | 双击启动：探测 JDK → 必要时打包 → 后台启动 → 开浏览器 |
| `重置演示数据.bat` | 双击重置（透传 `-Seed/-Count/-Base/-Force`），退出码透传 |
| `快捷方式设置.bat` | 菜单：桌面快捷方式 / 安装开机自启 / 取消自启 / 打开项目目录 |
| `scripts/shortcut-menu.ps1` | 上述菜单的实现；生成带品牌图标的 `.lnk` |
| `artifacts/brand/chmsts.ico` | 由 `logo.svg` 渲染并包装的 256×256 PNG 图标（22,206 字节） |

### 过程中真实踩到并修掉的三个启动故障

1. **JDK 探测会选中 JDK 27，导致"下次开机启动失败"**
   `Resolve-Jdk` 原本优先取 `JAVA_HOME`，而本机 `JAVA_HOME` 指向 JDK 27，
   Spring Boot 3.3 的稳妥区间是 17—23。
   修复：收集所有候选后**优先选 17—23 内的最高版本**，并对被跳过的版本给出黄色提示。
   实测输出：`提示：已跳过 JDK 27（超出 Spring Boot 3.3 的稳妥范围 17—23），改用 JDK 21`。

2. **`java -version` 的 stderr 被当成致命错误**
   脚本里 `$ErrorActionPreference='Stop'` 时，`(& java -version 2>&1)` 会产生
   `NativeCommandError` 并中断整个启动流程（双击后直接 `[FAILED]`）。
   修复：**改为读取 JDK 自带的 `release` 文件**解析 `JAVA_VERSION`，只在缺失时回退到
   `cmd /c "java -version 2>&1"`（由 cmd 归并 stderr），彻底避开该陷阱。

3. **`.bat` 用了 LF 换行，cmd 按 CR 断行 → 注释被当成命令执行**
   报错形如 `'CHMSTS' is not recognized as an internal or external command`。
   同时 `.ps1` 只有 UTF-8 无 BOM，Windows PowerShell 5.1 按 ANSI(GBK) 解码 → 中文全乱 → 解析失败。
   修复并固化为规范：
   - **`.bat`：CRLF + 纯 ASCII 内容**（中文提示统一交给 PowerShell 输出）；
   - **`.ps1`：CRLF + UTF-8 带 BOM**。
   已对 `scripts/` 下 5 个 ps1 统一规范化。

4. **快捷方式图标只有 1,496 字节（纯色底）**
   原因：图标用的 HTML 放在临时目录，`<img src="src/main/...">` 是相对路径，
   被解析成临时目录下的路径 → SVG 404 → 只截到底色。
   修复：改用**绝对 `file:///` URI** 引用 SVG。重生成后 22,206 字节、228 种取样色、红/白像素均在。

### 验收（真实执行）

```
启动CHMSTS.bat -NoBrowser
  → 提示：已跳过 JDK 27 … 改用 JDK 21
  → JDK 21（C:\Program Files\Microsoft\jdk-21.0.7.6-hotspot）
  → 端口 8080 已有实例在运行，直接打开浏览器。
  → exit=0

重置演示数据.bat -Force          （真实重置）
  → 已重新生成 Demo 数据：100 头黄牛，随机种子 42，耗时 1199 ms
  → 数据导出目录：D:\Codec\java-design\data\synthetic
  → exit=0；重置后 /demo 校验 20 项通过、0 失败

重置演示数据.bat -Base http://127.0.0.1:9 -Force
  → 未检测到运行中的实例（…）。请先执行 scripts\start-demo.ps1
  → exit=1（错误码正确透传）

桌面快捷方式
  目标   D:\Codec\java-design\启动CHMSTS.bat
  起始位置 D:\Codec\java-design
  图标   artifacts\brand\chmsts.ico,0
  窗口   7（最小化启动）
  ICO 头 00 00 01 00，256×256，可被 System.Drawing 正常解析

文件编码规范复核
  *.bat  非ASCII=0 / CRLF 全量 / 裸LF=0
  *.ps1  UTF-8 BOM + CRLF
```

10 张交付截图在重置后的最终数据集上重新采集（2026-11-30 22:34）。

---

## 交付后调整：业务时间轴默认最新在前

### 需求

黄牛详情页的「业务时间轴」原来按时间正序（入场在前），不便于一眼看到最新动态。
改为**默认最新在前**。

### 改动

| 文件 | 改动 |
|---|---|
| `service/CattleService.java` | `timeline(id)` 改为委托 `timeline(id, ascending=false)`；排序比较器按方向选择 `naturalOrder` / `reverseOrder`，空时间始终排在末尾 |
| `controller/CattleController.java` | 详情页新增 `order` 参数（默认 `desc`），透传给 Service，并把方向放进模型 |
| `templates/cattle/detail.html` | 时间轴卡片头增加「最新在前 / 最早在前」切换按钮与当前方向提示 |
| `test/service/BusinessRulesTest.java` | 新增用例：默认倒序、`asc` 正序、两方向为同一批数据的正反排列 |

保留正序入口的原因：答辩讲解"从入场到配送"的完整链路时，正序更连贯，所以做成可切换而不是单向写死。

### 验收（真实执行）

```
mvn test                →  Tests run: 30, Failures: 0, Errors: 0   BUILD SUCCESS
                         （BusinessRulesTest 17 项，含新增的时间轴用例）

GET /cattle/289           →  48 条，前 3 条 2026-11-30 21:10 / 21:07 / 21:04
                             末 2 条 2026-11-06 20:25 / 08:00        → 单调不增 ✔
GET /cattle/289?order=asc →  48 条，前 3 条 2026-11-06 08:00 / 20:25 / 20:25
                             末 2 条 2026-11-30 21:07 / 21:10        → 单调不减 ✔
两方向首尾互换、条数一致 → 同一批数据的正反排列 ✔
页面存在「最新在前 / 最早在前」按钮与可用链接 ✔
```

截图 `03-cattle-detail.png` 已按新顺序重拍。

> 注：`/trace` 溯源结果页的状态记录仍是**正序**（产地→入场→…→时效），
> 与顶部"链路条"方向一致；如需一并倒序可再调整。

---

## 交付后补充：停止运行脚本（解决目录被占用）

### 现象

关闭浏览器标签页后，`target\` 与 `data\db\` 仍被占用，重新打包报
`Unable to rename ...jar to ...jar.original`，目录也无法移动/删除。

### 根因

浏览器只是客户端。应用是 `java -jar ...` 的独立进程（本次排查时 PID 4836），
它会持有 jar 文件句柄与 H2 的 `chmsts.mv.db`，进程不退出，占用就不会释放。

### 新增

| 文件 | 作用 |
|---|---|
| `停止CHMSTS.bat` | 双击停止（CRLF + 纯 ASCII） |
| `scripts/stop-demo.ps1` | 停止逻辑：按 `logs/app.pid` → 命令行扫描双重识别，只杀命令行匹配本项目 jar 的 java 进程；等待退出、校验端口与 jar 解锁、清理 pid 文件 |
| `快捷方式设置.bat` | 菜单新增第 5 项「停止正在运行的实例」 |

设计要点：**不做盲目 `taskkill /IM java.exe`**，避免误杀用户其他 Java 程序；
用 `Win32_Process.CommandLine` 匹配 `chmsts-0.1.0-SNAPSHOT.jar`。

### 验收（真实执行）

```
scripts\stop-demo.ps1
  → 正在停止 CHMSTS（PID 4836）…
  → PID 4836 已退出。
  → 端口 8080 已释放。
  → target 目录已解除占用（可重新构建 / 移动 / 删除）。
  → exit=0

独立复核
  无 java 进程 ✔
  8080 无法建立连接 ✔
  target\chmsts-0.1.0-SNAPSHOT.jar 以 ReadWrite + None 共享模式打开成功 ✔
  data\db\chmsts.mv.db 同上 ✔
  logs\app.pid 已清理 ✔
  将 target 重命名为 target_check 再改回成功 → 目录完全解锁 ✔
```

### 说明

`Stop-Process` 属于强制结束（TerminateProcess）。H2 MVStore 具备崩溃恢复能力，
下次启动会回放日志并正常打开；对数据特别谨慎时，可先在「Demo 数据管理」页导出，
或停止后执行 `重置演示数据.bat`。

---

## 交付后修复：宰前检查提交后显示"不能为null"

### 现场

在「屠宰记录详情 → ① 登记宰前检查」填好结论/检查人/检查时间并提交后，
页面顶部弹出红色提示 **"不能为null"**，状态没有推进。

### 根因（三层叠加）

1. `AnteMortemForm.recordId` 上有 **没有写 message 的 `@NotNull`** —— 默认提示语正好是"不能为null"。
2. 页面上**从未提交过 `recordId`**（该值本应从 URL 路径 `/slaughter/{id}/...` 取）。
3. `@Valid` 在进入方法体**之前**就完成校验，而 `form.setRecordId(id)` 写在方法体里 ——
   校验时 `recordId` 必然为 null，于是必然失败。

`SlaughterCompleteForm.recordId` 是同一个坑（屠宰完成那一步也会中招）。

### 为什么自动化测试没发现

`scripts/verify-flows.ps1` 当时**手工传了 `recordId`**，等于替浏览器"补全"了字段，
把最关键的缺失掩盖了。→ 已把脚本改为**与浏览器完全一致**（只提交页面上真实存在的字段）。

### 修复

| 文件 | 改动 |
|---|---|
| `dto/AnteMortemForm.java`、`dto/SlaughterCompleteForm.java` | 去掉 `recordId` 上的 `@NotNull`（该字段来自路径，不是用户输入），加注释说明原因 |
| `templates/slaughter/detail.html` | 两个表单补 `<input type="hidden" th:field="*{recordId}">`，让绑定与路径一致 |
| `scripts/verify-flows.ps1` | 三处 POST 移除 `recordId`，杜绝再次被掩盖 |
| `test/integration/WebPageSmokeTest.java` | 新增回归用例：按浏览器真实字段提交，并**直接断言数据库状态**为 `ANTE_MORTEM_PASSED`、页面不含"不能为null" |

回归用例做了**反向验证**，确认不是"摆设"：

```
A) 临时把 @NotNull 加回 recordId → 用例失败：expected: ANTE_MORTEM_PASSED（状态确实没写库）
B) 还原修复                      → 用例通过
```

> 第一版断言写的是"页面包含『宰前检查合格』"，但该文字也出现在页面帮助卡片里，
> 属于**假通过**；已改为查库状态 + 反向断言，才真正守住这个 bug。

### 顺带修掉的两处问题

1. **未屠宰记录的"剩余可分割"显示 0.00 kg** → 改为 `—（尚未屠宰）`，避免误解。
2. **演示流程死锁**：演示数据的计划屠宰时间在未来（截图里是 18:00），
   而原规则要求「宰前检查时间 ≥ 计划时间」且「实际屠宰时间 ≤ 当前时间」，
   三者叠加导致当天永远无法完成屠宰。
   原规则本身也过严——宰前检查是**已发生的事实**，早于计划时段是正常经营情况。
   改为：
   - 宰前检查时间：不得早于黄牛入场时间，**不得晚于当前时间**（不再强制 ≥ 计划时间）；
   - 计划屠宰时间仅作排期，不再作为硬闸门；
   - 「新建屠宰计划」表单默认时间由 `+6 小时` 调整为 `+30 分钟`，便于连续演示。

### 验收（真实执行）

```
mvn test → Tests run: 32, Failures: 0, Errors: 0   BUILD SUCCESS
          （BusinessRulesTest 18、WebPageSmokeTest 8、生成器 6）

浏览器等价复现（只提交页面三个字段，不含 recordId）
  POST /slaughter/129/ante-mortem
    → 跳转 /slaughter/129；含"不能为null" = False
    → 状态徽章 = 宰前检查合格；检查人 = 屠宰检验员；检查时间 = 2026-12-01 12:40（已写库）
  POST /slaughter/129/complete（默认胴体 277.67kg）
    → 跳转 /meat/split/129；状态 = 屠宰完成

scripts/verify-flows.ps1（已改为浏览器等价）→ 通过 21 项，失败 0 项
数据重置 → 100 头黄牛，一致性校验 20/20 通过
10 张截图已按最终数据集重拍
```

---

## 交付后增强：侧边栏可折叠（折叠后仅显示图标）

### 需求

左侧导航可折叠，收起后仍保留图标，用来给宽表格让出横向空间。

### 实现

| 文件 | 改动 |
|---|---|
| `static/css/app.css` | 新增 `--sidebar-width-collapsed: 64px`；`html.sidebar-collapsed` 下收窄侧栏、隐藏文字/分组标题/页脚、图标居中；宽度与内容区左边距加 0.16s 过渡；新增 `.sidebar-toggle` 按钮样式 |
| `templates/fragments/layout.html` | ① `<head>` 内联脚本在**首帧前**读取 `localStorage` 并加类，避免"先展开再收起"的闪动；② 顶栏加入折叠按钮（带 `aria-expanded` / `aria-controls`）；③ 品牌文字包进 `.brand-text`；④ 脚本片段绑定点击、写 `localStorage`、切换图标方向、广播 `resize` 让 ECharts 重算尺寸；⑤ 自动把导航文字写入 `title`，折叠后悬停仍能看到页面名 |
| `README.md` / `docs/DEMO_GUIDE.md` | 补充界面说明与演示提示 |

设计取舍：
- 用 `html` 根元素上的 class 而非 JS 改元素样式——CSS 一条规则管全部，不需要给每个子元素写逻辑；
- 状态存 `localStorage`（键 `chmsts.sidebar`），因为每个页面都是整页刷新，内存变量无法跨页保持；
- 折叠后靠原生 `title` 做提示，不引入 tooltip 库；
- 图表容器宽度会变，故在切换后 180ms 广播一次 `resize`。

### 验收（真实执行，像素级）

```
mvn test → Tests run: 32, Failures: 0, Errors: 0   BUILD SUCCESS

无头 Edge（同一 profile，先用同源种子页写入 localStorage，再截图对比）
  展开态侧边栏宽度：232 px        （与 --sidebar-width 一致）
  折叠态侧边栏宽度： 64 px        （与 --sidebar-width-collapsed 一致）
  折叠收窄：168 px

折叠态图像分析
  图标列 (x6-58, y80-600) 非背景像素：3,822   → 图标仍在显示
  对照空白 (x6-58, y640-760)         ：0      → 证明上面计数确实来自图标
  品牌标志 (x6-58, y8-64)            ：851    → 折叠后仍显示 SVG 标志

页面结构校验
  #sidebarToggle 存在 ✔   .brand-text 存在 ✔   预置状态脚本存在 ✔
  bi-layout-sidebar-inset-reverse 图标存在 ✔
  CSS 含 html.sidebar-collapsed .sidebar ✔  含 --sidebar-width-collapsed: 64px ✔
```

折叠/展开对照图已留档：`artifacts/screenshots/11-sidebar-collapsed.png`、`12-sidebar-expanded.png`；
其余 10 张业务截图按默认（展开）状态重拍。

> 第一次测量脚本写错了（一碰到图标就当作边界，量出 23px），改成识别"侧栏深色 → 页面浅灰"的分界后才得到正确值。

### 顺带修掉：启动脚本会留下挂住的控制台窗口

在验证"双击 bat 完整启动"时发现：`Start-Process` 启动的 java 会**继承启动脚本的控制台**，
脚本退出后窗口仍被 java 占着不关（我把它接到管道里测时甚至直接卡死不返回）。

修复：`scripts/start-demo.ps1` 改用 **WMI `Win32_Process.Create`** 拉起
`cmd /c java ... 1>app.out.log 2>err.log`，进程不再继承当前控制台；同时通过
`ParentProcessId` 精确定位 java 的 PID 写入 `logs/app.pid`（WMI 不可用时自动回退到原方式）。

```
冷启动（端口空闲）双击 启动CHMSTS.bat -NoBrowser
  → 12.1 秒返回（含 JVM 启动与就绪等待），控制台可正常关闭
  → app HTTP 200，logs/app.pid = 32312（java 进程），父进程为 WMI 拉起的 cmd 包装
```

---

## 交付后修正：折叠动画不平滑（展开瞬间文字挤出、图标错位）

### 现象

从折叠状态点开展开时，文字**一瞬间全部出现**，与正在变宽的侧栏挤在一起，
图标出现一次肉眼可见的错位跳动，整体过渡不顺。

### 根因（三个不同步）

1. 文字用 `display: none` 收起 —— 展开时是**瞬间恢复**，而宽度是 180ms 过渡，两者不同步；
2. 图标位置靠 `justify-content: center → flex-start` 切换 —— 属性不能过渡，**瞬间跳位**；
3. 分组标题（`.sidebar-section`）也是 `display: none` —— 导航项整体**上下跳一下**。

### 修复思路：让所有会变的量用同一时长同步过渡

| 改法 | 说明 |
|---|---|
| 文字改为 `max-width + opacity` 收起 | `max-width: 168px ⇄ 0`，配合 `overflow: hidden; white-space: nowrap`，展开时是"逐渐露出"而非"突然出现"，且不会换行挤压 |
| 图标槽位固定 `flex: 0 0 18px` | 过渡期间图标不会被文字挤压变形 |
| 位置改用 `padding-left` 过渡 | 展开 `12px` ⇄ 折叠 `23px`（`(64-18)/2`），图标连续滑动而不是跳位 |
| 间距改用子元素 `margin-left` | `gap` 不参与过渡，改为 `span/.brand-text` 的 `margin-left: 10px ⇄ 0`，跟着一起收 |
| 分组标题改为 `max-height` 收起 | `max-height: 34px ⇄ 0` + `padding` 归零，导航项平滑上移 |
| 导航项 `overflow: hidden` | 过渡期间文字被裁切，绝不溢出到侧栏外 |
| 统一变量 | `--sidebar-duration: .18s`、`--sidebar-easing: cubic-bezier(.4,0,.2,1)`，全部动画共用 |

### 验收（真实执行，抓的是过渡中间帧）

用同源 iframe 种子页自动点击折叠按钮，配合 `--virtual-time-budget` 在过渡途中截图：

| 虚拟时间 | 侧栏实测宽度 | 含义 |
|---|---|---|
| 60 ms | **180 px** | 已离开起点 232，处于中间态 |
| 120 ms | **79 px** | 继续收窄 |
| 300 ms | **64 px** | 终态 |
| 起点 | 232 px | — |

宽度随时间**单调递减、无跳变**；展开终态复测为 232px 且文字区非背景像素 9,920（标签正常显示）。

静态复查：
- CSS 中已无任何 `sidebar-collapsed` 规则使用 `display: none` ✔
- 已无折叠态 `justify-content` 切换 ✔
- 统一时长变量被 14 处引用 ✔

过渡帧已留档：`13-sidebar-transition-60ms.png`、`14-sidebar-transition-120ms.png`。

---

## 交付后修正：折叠态图标偏右 + 折叠入口改为侧栏边缘拉手

### 问题 1：折叠后图标明显偏右

**量化**（直接量用户提供的实机截图 936×990）：

| 指标 | 数值 |
|---|---|
| 侧栏宽度（图像像素） | 109 px（≈1.7 倍缩放 → 64 CSS px） |
| 图标浅色像素跨度 | 57 – 83 |
| 图标质心 | 70.3 |
| 侧栏几何中心 | 54.5 |
| **偏移** | **+15.8 图像 px ≈ +9.3 CSS px（偏右）** |
| 品牌 logo 质心（对照） | 52.6（基本居中） |

**根因**：折叠内边距写死为 `23px`，是按"图标在 64px 里居中"算的，
但**导航容器 `.sidebar-nav` 自身还有 10px 左右内边距**，两者叠加后
图标实际落在 `10 + 23 = 33` 起，整体右移 10px。

**修复**：把内边距改成按侧栏真实宽度计算，扣掉容器内边距与图标宽度：

```css
--sidebar-nav-pad-x: 10px;
--sidebar-item-pad-collapsed: calc((var(--sidebar-width-collapsed) - 2 * var(--sidebar-nav-pad-x) - 18px) / 2);
/* (64 - 20 - 18)/2 = 13px，加上容器 10px 后正好 23..41，居中 */
```

**验收**：折叠态实测侧栏 64 px，图标跨度 10–53，质心 31.6、几何中心 32，
**偏移 −0.4 px**，左右留白 10 / 10 对称。

> 教训：我之前留档的 `11-sidebar-collapsed.png` 是**旧实现**（当时用 `justify-content: center`）拍的，
> 看起来居中，掩盖了改成 `padding-left` 之后的偏移。留档截图必须与当前代码同步重拍。

### 问题 2：折叠入口不直观

原先是顶栏左侧一个小方按钮，不显眼，也不符合"操作对象就在侧栏上"的直觉。

**改为**：侧栏右侧中部突出的一个矩形拉手（`.sidebar-handle`）

- 位置：`position: absolute; top: 50%; right: -15px;`，像从深色侧栏"长出来"的一小片；
- 形态：15×58px，右侧圆角，与侧栏同底色，内含 `<`（展开时，提示向左收起）或 `>`（折叠时，提示向右展开）；
- 显示规则：**默认 `opacity: 0; pointer-events: none`**，鼠标悬停侧栏（`.sidebar:hover`）、
  键盘聚焦（`:focus-within` / `:focus-visible`）或脚本加 `.is-visible` 时才渐显，
  离开即渐隐（0.18s 过渡）；
- 顶栏那个小按钮已移除，避免两个入口并存。

**验收**（无头 Edge，同源 iframe 注入状态）：

| 检查 | 结果 |
|---|---|
| 拉手可见时（`.is-visible`）右侧中部区域非底色像素 | **2,660** → 拉手确实绘制在侧栏右缘 |
| 未悬停时同区域像素 | **0** → 默认完全渐隐 |
| 折叠态图标偏移 | **−0.4 px**（居中） |

对照图：`11-sidebar-collapsed.png`（已按当前代码重拍）、`15-sidebar-handle-visible.png`。

---

## 未完成 / 未验证事项（如实记录）

| 项 | 状态 | 说明 |
|---|---|---|
| ZXing 二维码溯源 | **未实现** | 依赖已引入，任务书列为可选，不作为 V0.1 验收项 |
| MySQL 实际连接 | **未验证** | 仅完成配置与驱动准备，本机未安装 MySQL |
| 登录与 RBAC | **按设计不做** | 任务书明确 V0.1 为单角色 |
| 留种遗传分析/繁育 | **按设计不做** | 只登记经营决策（日期/原因/评价/配种对象/备注） |
| Excel 导出 | **未实现** | 任务书只要求 CSV 与 JSON |
| 并发压测 | **未验证** | 课程演示规模，未做并发与性能测试 |
| Git 提交 | **未执行** | 仅 `git init`；按项目约定不擅自创建提交 |

---

## 已知问题

1. **演示数据会随时间"变旧"**：鲜度场景按生成时刻推算，隔一两天后"已超时"会明显增多。
   解决办法：`scripts\reset-demo.ps1` 或 `/demo` 页面重置（种子固定，结构一致）。
2. **H2 单文件库不适合并发写**：同时启动两个实例会锁住数据库文件。
3. **数字精度**：重量与金额保留 2 位小数，四舍五入；分割重量按"胴体 × 比例"分配，
   极端情况下最后一块会被压缩以保底不超胴体重量。
4. **列表未做服务端全量排序切换**：肉品/配送列表默认按时间倒序，未提供多列排序。
5. **图片来源**：截图是 Edge 无头真实渲染，1680px 宽、纵向按页面高度截取，未做整页拼接。

---

## 界面调整与仓库规范化（2026-12-01）

### 1. 侧边栏折叠

- `app.css` 由 521 行扩充到 678 行，新增侧边栏折叠/展开状态、过渡动画与折叠手柄样式。
- 折叠状态记在浏览器本地存储中，翻页后保持；折叠时只留图标，悬停仍显示页面名称。

### 2. 品牌区文案

- `templates/fragments/layout.html:20` 的副标题由 `CHMSTS · V0.1 Demo` 改为
  `现场演示版 · V0.1 Demo`。该行位于公共 fragment，全站 25 个页面同时生效。

### 3. 仓库规范化

- 重写 `.gitignore`：`target/`、`data/`、`logs/`、`.tools/`、本地配置与密钥文件全部排除。
- 新增 `.gitattributes`：文本入库统一 LF，`.bat/.cmd/.ps1` 检出为 CRLF，
  图片/字体/归档标记 binary；`static/vendor/` 标注 `linguist-vendored`，避免语言统计被 ECharts 带偏。
- 新增 `LICENSE`（MIT）与 `THIRD-PARTY-NOTICES.md`（Bootstrap / Bootstrap Icons / ECharts 等署名）。
- `scripts/capture-screenshots.ps1` 的输出目录改为按脚本位置推导，不再写死本机绝对路径。
- `README.md` 新增 §0「环境准备」：明确 JDK 17—23 即可，Maven 由仓库自带 wrapper 提供。
- 新增 Maven Wrapper（`mvnw` / `mvnw.cmd` / `.mvn/wrapper/maven-wrapper.properties`，3.3.4 `only-script` 模式）；
  已验证 `.\mvnw.cmd -v` 与 `.\mvnw.cmd -B -DskipTests compile` 成功，克隆后无需预装 Maven。
- 截图由 10 张增至 15 张，新增 `11`–`15` 侧边栏交互验证图，README §4 已补编号说明。
- 标志源文件 `Group 7.svg` 重命名为 `artifacts/brand/logo-source.svg`（内容未改）。

### 4. 审计结论

- 分层、`BigDecimal`、`java.time`、`@ManyToOne`、状态机唯一入口等硬约束全部通过核查；
  32 个自动化测试全绿。详细记录见 `docs/REPO_AUDIT.md`。

---

## 推荐的后续开发方向

1. **二维码溯源**：用 ZXing 生成肉品批次二维码，扫码进入 `/trace?keyword=`。
2. **移动端适配**：侧边栏折叠 + 表格卡片化，方便档口/配送人员手机登记。
3. **打印与单据**：屠宰记录、配送单的可打印视图（已有 `@media print` 基础样式）。
4. **经营分析增强**：按供应商统计到场损耗、按商户统计时效达标率、按部位统计毛利。
5. **权限与操作审计**：引入 Spring Security，按角色（经营者/蓄养员/屠宰班组）限制操作。
6. **MySQL + 索引优化**：上量前补索引与分页优化，必要时引入读写分离。
7. **对接与自动化**：商户订单 Excel 导入、电子秤串口读数、配送状态短信通知（任务书 V0.1 排除，
   可在 V0.2 评估）。
