# 第三方资源声明（THIRD-PARTY NOTICES）

本项目为 Java 课程设计，自身源码以 [MIT License](LICENSE) 发布。
`src/main/resources/static/vendor/` 下为**本地化**的第三方前端资源（为满足"运行时不依赖 CDN"的约束），
其版权归各自作者所有，按原许可证分发。

| 资源 | 路径 | 版本 | 许可证 | 版权 |
|---|---|---|---|---|
| Bootstrap | `static/vendor/bootstrap.min.css`、`bootstrap.bundle.min.js` | 5.3.x | MIT | © The Bootstrap Authors |
| Bootstrap Icons | `static/vendor/bootstrap-icons.min.css`、`fonts/bootstrap-icons.woff{,2}` | 1.x | MIT | © The Bootstrap Authors |
| Apache ECharts | `static/vendor/echarts.min.js` | 5.5.x | Apache-2.0 | © Apache Software Foundation |

后端依赖（由 Maven 在构建时解析，不随仓库分发）：

| 依赖 | 许可证 |
|---|---|
| Spring Boot / Spring Framework | Apache-2.0 |
| Hibernate ORM | LGPL-2.1 |
| H2 Database | MPL-2.0 或 EPL-1.0 |
| Thymeleaf | Apache-2.0 |
| MySQL Connector/J（预留，未启用） | GPL-2.0 with FOSS exception |
| ZXing（依赖已引入，V0.1 未启用） | Apache-2.0 |
| Lombok | MIT |

> 许可证原文以各项目官方发布为准。若要把本项目用于商业用途，请自行复核上表。
