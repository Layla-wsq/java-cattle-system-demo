# 仓库结构与入库审计报告

> 审计对象：本仓库（CHMSTS V0.1）
> 审计方式：全量只读扫描（文件枚举、编码/换行字节级校验、敏感信息匹配、分层与类型约束核查、`git add -An` 试运行）
> 结论：**结构与代码合规，可安全上传至 GitHub**。

---

## 1. 当前入库范围

| 项目 | 数值 |
|---|---|
| 将入库文件数 | 187 |
| 总体积 | 5.16 MB |
| 忽略项 | `target/`、`data/`、`logs/`、`.tools/` |
| 违规项自检（`target/ data/ logs/ .tools/ *.mv.db .env`） | 无 |

体积构成：`src/` 约 2.3 MB（含本地化 vendor 静态资源）、`artifacts/screenshots/` 15 张 PNG 约 2.6 MB、
`docs/` 与源码同级文档约 0.1 MB。规模对公开仓库完全可接受，暂不需要 Git LFS。

## 2. 代码合规核查（全部通过）

| 检查项 | 结果 | 证据 |
|---|---|---|
| Controller 不写业务、不碰仓储 | ✔ 11 个 Controller 零仓储写调用 | 逐个统计 `.save/.delete` 均为 0 |
| 金额一律 `BigDecimal` | ✔ entity 中 14 个 `BigDecimal`，0 个 `double/float` | `entity/` 全量扫描 |
| 业务时间一律 `java.time` | ✔ 33 处 `LocalDateTime/LocalDate`，0 处 `java.util.Date` | 全量扫描 |
| 实体关联只用 `@ManyToOne` | ✔ 0 个 `@OneToMany/@OneToOne/@ManyToMany` | 全量扫描 |
| 状态机唯一入口 | ✔ `CattleStatus` 仅在 `CattleStatusService` 流转 | `Cattle.java` 为字段默认值；`IntendedUse.java` 为枚举映射 |
| 无调试残留 | ✔ 0 处 `System.out` / `printStackTrace` / `Thread.sleep` / `TODO` / `FIXME` | 全量扫描 |
| 统一异常处理 | ✔ 5 类 `@ExceptionHandler`，含兜底 `Exception` | `exception/GlobalExceptionHandler.java` |
| 无 SQL 注入面 | ✔ 全部 `@Query` 使用 JPQL + `:param` 绑定 | `repository/` 全量扫描 |
| 模板无硬编码业务数据 | ✔ 未发现硬编码头数/金额 | 全量模板扫描 |
| 自动化测试 | ✔ 32 个用例全绿（8 + 18 + 6，0 失败） | `target/surefire-reports` |

## 3. 已修复的问题（本次审计）

| 编号 | 问题 | 处理 |
|---|---|---|
| 1 | `README.md` 写「10 张截图」，实际 15 张；`11`–`15` 五张侧边栏验证图无任何文档引用 | README §4 与 §6 已改为 15 张，并补充编号含义说明 |
| 2 | `app.css` 由 521 行增至 678 行（侧边栏折叠样式）、`layout.html` 副标题改动，`DEVELOPMENT_LOG.md` 无记录 | 已补「界面调整与仓库规范化（2026-12-01）」一节 |
| 3 | `scripts/capture-screenshots.ps1` 输出目录写死本机绝对路径 | 改为按 `$PSScriptRoot` 推导；同时修复编辑后丢失的 UTF-8 BOM（缺失会导致 PowerShell 5.1 按 ANSI 解析中文而报语法错） |
| 4 | `AGENTS.md`、`README.md` 中的本机 JDK / Maven 绝对路径会让克隆者照抄失败 | 统一标注为示例路径；README 新增 §0「环境准备」，说明只需 JDK 17—23、Maven 由仓库自带 `./mvnw` 提供，`.tools/` 不入库 |
| 5 | 无 `LICENSE` | 新增 MIT License |
| 6 | 无第三方资源署名 | 新增 `THIRD-PARTY-NOTICES.md`（Bootstrap / Bootstrap Icons / ECharts，及后端依赖许可证清单） |
| 7 | GitHub 语言统计会被 `echarts.min.js`（约 1 MB）带偏 | `.gitattributes` 增加 `static/vendor/** linguist-vendored` |
| 8 | `application.yml` 的 H2 Console + `sa` 空口令 + `ddl-auto: update` 易被误读为生产配置 | 文件顶部增加声明性注释，说明仅本地演示使用（未改动任何键值） |
| 9 | 无 CI | 新增 `.github/workflows/maven.yml`（JDK 17，`mvn -B -q verify`） |
| 10 | 标志源文件名 `Group 7.svg` 含空格且为设计工具默认名 | 重命名为 `artifacts/brand/logo-source.svg` |
| 11 | 根目录曾有 0 字节误建文件 `open`、与 `docs/DEVELOPMENT_TASK.md` 哈希完全重复的 `黄牛蓄养开发任务书.md` | 已删除（重复文档内容零损失） |

## 4. 仍需原作者处理

| 项目 | 说明 |
|---|---|
| **提交作者邮箱** | 全局 `git config user.email` 目前为个人真实邮箱，会写入每个 commit 的元数据并随仓库公开。建议改为 GitHub 的 `用户名@users.noreply.github.com` |
| **Maven Wrapper** | 已补齐：仓库自带 `mvnw` / `mvnw.cmd` / `.mvn/wrapper/maven-wrapper.properties`（wrapper 3.3.4，`distributionType=only-script`，约 20 KB，无需入库 jar）。已验证 `.\mvnw.cmd -v` 与 `.\mvnw.cmd -DskipTests compile` 均成功。 |
| `data/` 是否留档 | 合成数据与一致性报告目前整体忽略，克隆后首次启动会自动重建。若需把校验报告作为证据入库，注释掉 `.gitignore` 中的 `data/` 一行即可 |
| `docs/REPO_AUDIT.md` 是否公开 | 内部审计记录，公开无害；若不想展示可直接删除本文件 |

## 5. 上传前自检

```powershell
git add -An | Measure-Object -Line                                  # 期望约 187
git add -An | Select-String 'target/|data/|logs/|\.tools/|\.mv\.db' # 期望：无输出
git status --porcelain --ignored=matching                           # 期望：仅 !! 四项
```

首次 `git add` 出现 `LF will be replaced by CRLF` 提示属正常（`.gitattributes` 生效）。
