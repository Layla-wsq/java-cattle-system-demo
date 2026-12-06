# 数据库设计说明（CHMSTS V0.1）

- 数据库：H2 2.x 文件模式（`jdbc:h2:file:./data/db/chmsts`），生产可切换 MySQL 8.x
- 表数量：16 张（含 1 张配置表）
- 主键：所有表使用自增 `BIGINT id`
- 公共字段：`created_at`（落库时间，`@PrePersist` 填充）、`updated_at`（`@PreUpdate` 刷新）
- 金额：`DECIMAL(12,2)` + Java `BigDecimal`
- 重量：`DECIMAL(10,2)`
- 时间：`TIMESTAMP` + `LocalDateTime`；日期：`DATE` + `LocalDate`
- 枚举：以 `VARCHAR` 存**枚举名**（`EnumType.STRING`），便于阅读与后续扩展
- 命名：Java 驼峰 → 数据库下划线（Hibernate 默认策略）

---

## 1. 表清单

| # | 表名 | 实体 | 说明 |
|---|---|---|---|
| 1 | `supplier` | Supplier | 供应商（虚构主体） |
| 2 | `transport_batch` | TransportBatch | 外地调运批次 |
| 3 | `pen` | Pen | 栏舍 |
| 4 | `cattle` | Cattle | 黄牛档案（主体表） |
| 5 | `holding_record` | HoldingRecord | 蓄养/饲喂/转栏记录 |
| 6 | `health_record` | HealthRecord | 健康观察记录 |
| 7 | `weight_record` | WeightRecord | 体重记录 |
| 8 | `cattle_status_log` | CattleStatusLog | 状态变更留痕 |
| 9 | `breeding_record` | BreedingRecord | 留种决策记录 |
| 10 | `merchant` | Merchant | 餐饮商户 |
| 11 | `supply_order` | SupplyOrder | 供货订单 |
| 12 | `supply_order_item` | SupplyOrderItem | 订单明细（按部位需求） |
| 13 | `slaughter_record` | SlaughterRecord | 屠宰计划/记录 |
| 14 | `meat_batch` | MeatBatch | 肉品批次 |
| 15 | `delivery_record` | DeliveryRecord | 配送记录 |
| 16 | `system_config` | SystemConfig | 系统配置（键值） |

---

## 2. 表结构

### 2.1 supplier 供应商

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| code | VARCHAR(32) | UNIQUE, NOT NULL | SUP01… |
| name | VARCHAR(64) | NOT NULL | 虚构企业名称 |
| contact_name | VARCHAR(32) | | 联系人代号 |
| phone | VARCHAR(32) | | 演示电话 |
| province / city | VARCHAR(32) | | 所在地 |
| address | VARCHAR(128) | | 演示地址 |
| note | VARCHAR(255) | | |

### 2.2 transport_batch 调运批次

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| batch_no | VARCHAR(32) | UNIQUE, NOT NULL | TB-20261128-01 |
| supplier_id | BIGINT | FK → supplier, NOT NULL | 一个供应商多个批次 |
| origin_province / origin_city | VARCHAR(32) | NOT NULL | 与本批次黄牛来源一致 |
| vehicle_no | VARCHAR(32) | | 车牌（演示） |
| depart_time | TIMESTAMP | NOT NULL | 发车 |
| arrive_time | TIMESTAMP | NOT NULL | 到场；黄牛入场时间不得早于它 |
| note | VARCHAR(255) | | |

### 2.3 pen 栏舍

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| pen_no | VARCHAR(32) | UNIQUE, NOT NULL | PEN-01… |
| name | VARCHAR(64) | NOT NULL | 1 号栏… |
| capacity | INT | NOT NULL | 最大容量（头） |
| location | VARCHAR(64) | | 东区/西区/隔离区 |
| status | VARCHAR(20) | NOT NULL | ENABLED / DISABLED |
| note | VARCHAR(255) | | |

占用数不落库，按 `cattle.pen_id` 中未屠宰数量实时统计。

### 2.4 cattle 黄牛档案

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_no | VARCHAR(32) | UNIQUE, NOT NULL | CHM-2026-0001（系统编号） |
| ear_tag | VARCHAR(32) | UNIQUE, NOT NULL | DEMO100001 |
| breed | VARCHAR(32) | NOT NULL | 云南黄牛/贵州黄牛/西门塔尔杂交牛… |
| origin_province / origin_city | VARCHAR(32) | NOT NULL | 95% 外省 / 5% 广东 |
| supplier_id | BIGINT | FK → supplier, NOT NULL | |
| transport_batch_id | BIGINT | FK → transport_batch, NOT NULL | |
| sex | VARCHAR(10) | NOT NULL | MALE / FEMALE |
| age_months | INT | NOT NULL | 18—48 |
| arrival_weight | DECIMAL(10,2) | NOT NULL | 入场体重 |
| current_weight | DECIMAL(10,2) | NOT NULL | 当前体重（称重后同步） |
| purchase_price | DECIMAL(12,2) | NOT NULL | 采购金额 |
| arrival_time | TIMESTAMP | NOT NULL | 入场时间 |
| quarantine_no | VARCHAR(32) | NOT NULL | SYN/DEMO 前缀 |
| pen_id | BIGINT | FK → pen, 可空 | 已屠宰必须为 NULL |
| status | VARCHAR(32) | NOT NULL | 见 3.1 |
| intended_use | VARCHAR(32) | NOT NULL | HOLDING/QUARANTINE/BREEDING/SLAUGHTER |
| remarks | VARCHAR(255) | | |

### 2.5 holding_record 蓄养记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_id | BIGINT | FK → cattle, NOT NULL | |
| pen_id | BIGINT | FK → pen, 可空 | 记录当时的栏舍（转栏历史） |
| record_kind | VARCHAR(20) | NOT NULL | FEEDING / TRANSFER / OTHER |
| record_date | DATE | NOT NULL | 记录日期 |
| feed_type | VARCHAR(32) | | 青贮+精料等 |
| feed_kg | DECIMAL(10,2) | | 饲喂量 |
| feed_cost | DECIMAL(12,2) | NOT NULL | 饲料费 |
| care_cost | DECIMAL(12,2) | NOT NULL | 看护费 |
| other_cost | DECIMAL(12,2) | NOT NULL | 其他费用 |
| note | VARCHAR(255) | | |

蓄养成本 = Σ(feed_cost + care_cost + other_cost)；转栏记录的成本全为 0。

### 2.6 health_record 健康记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_id | BIGINT | FK → cattle, NOT NULL | |
| record_time | TIMESTAMP | NOT NULL | |
| record_type | VARCHAR(20) | NOT NULL | ROUTINE / QUARANTINE / ABNORMAL |
| temperature | DECIMAL(4,1) | | 体温 ℃（35—43） |
| condition_desc | VARCHAR(255) | | 状况描述 |
| handler | VARCHAR(32) | | 记录人 |
| note | VARCHAR(255) | | |

### 2.7 weight_record 体重记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_id | BIGINT | FK → cattle, NOT NULL | |
| record_time | TIMESTAMP | NOT NULL | |
| weight_kg | DECIMAL(10,2) | NOT NULL | 50—1200 |
| source | VARCHAR(20) | NOT NULL | INTAKE / ROUTINE / PRE_SLAUGHTER |
| note | VARCHAR(255) | | |

### 2.8 cattle_status_log 状态变更留痕

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_id | BIGINT | FK → cattle, NOT NULL | |
| from_status | VARCHAR(32) | 可空 | 入场初始记录为空 |
| to_status | VARCHAR(32) | NOT NULL | |
| change_time | TIMESTAMP | NOT NULL | |
| reason | VARCHAR(255) | | 变更原因（必填校验在 Service） |
| operator | VARCHAR(32) | | 操作人 |

### 2.9 breeding_record 留种记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| cattle_id | BIGINT | FK → cattle, NOT NULL | |
| decision_date | DATE | NOT NULL | 留种决定日期 |
| reason | VARCHAR(255) | | 留种原因 |
| evaluation | VARCHAR(255) | | 种用评价 |
| planned_mate | VARCHAR(64) | | 计划配种对象 |
| follow_up_note | VARCHAR(255) | | 后续管理备注 |
| operator | VARCHAR(32) | | |

### 2.10 merchant 餐饮商户

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| code | VARCHAR(32) | UNIQUE, NOT NULL | MER01… |
| name | VARCHAR(64) | NOT NULL | 虚构店名（标注"演示店"） |
| contact_name / phone | VARCHAR(32) | | 演示联系人 |
| address | VARCHAR(128) | | 虚构地址 |
| category | VARCHAR(32) | | 牛肉火锅店 / 牛肉档 / 生鲜配送 |
| note | VARCHAR(255) | | |

### 2.11 supply_order 供货订单

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| order_no | VARCHAR(32) | UNIQUE, NOT NULL | ORD-20261130-001 |
| merchant_id | BIGINT | FK → merchant, NOT NULL | |
| order_time | TIMESTAMP | NOT NULL | |
| required_time | TIMESTAMP | NOT NULL | 要求送达时间 |
| status | VARCHAR(20) | NOT NULL | CREATED / CONFIRMED / FULFILLED / CANCELLED |
| total_amount | DECIMAL(12,2) | NOT NULL | 由已分配肉品重量 × 单价累计 |
| note | VARCHAR(255) | | |

### 2.12 supply_order_item 订单明细

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| order_id | BIGINT | FK → supply_order, NOT NULL | |
| cut_type | VARCHAR(32) | NOT NULL | 部位枚举 |
| demand_weight | DECIMAL(10,2) | NOT NULL | 需求重量 |
| note | VARCHAR(255) | | |

### 2.13 slaughter_record 屠宰记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| record_no | VARCHAR(32) | UNIQUE, NOT NULL | SL-20261130-001 |
| cattle_id | BIGINT | FK → cattle, NOT NULL | 一牛最多一条 COMPLETED |
| supply_order_id | BIGINT | FK → supply_order, 可空 | 关联商户订单 |
| plan_time | TIMESTAMP | NOT NULL | 计划屠宰时间 |
| status | VARCHAR(24) | NOT NULL | PLANNED / ANTE_MORTEM_PASSED / COMPLETED / CANCELLED |
| ante_mortem_result | VARCHAR(128) | | 宰前检查结论 |
| ante_mortem_inspector | VARCHAR(32) | | 检查人 |
| ante_mortem_time | TIMESTAMP | | 检查时间 |
| slaughter_time | TIMESTAMP | | 实际屠宰时间 |
| carcass_weight | DECIMAL(10,2) | | 胴体重量 ≤ 活体体重 |
| operator | VARCHAR(32) | | |
| note | VARCHAR(255) | | |

### 2.14 meat_batch 肉品批次

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| batch_no | VARCHAR(40) | UNIQUE, NOT NULL | MB-20261130-0001 |
| cattle_id | BIGINT | FK → cattle, NOT NULL | 来源黄牛 |
| slaughter_record_id | BIGINT | FK → slaughter_record, NOT NULL | |
| cut_type | VARCHAR(32) | NOT NULL | 吊龙/匙柄/匙仁/嫩肉/五花趾/三花趾/胸口朥/牛腩/其他 |
| weight_kg | DECIMAL(10,2) | NOT NULL | 同一屠宰记录合计 ≤ 胴体重量 |
| merchant_id | BIGINT | FK → merchant, 可空 | 供应商户 |
| order_item_id | BIGINT | FK → supply_order_item, 可空 | 履约关联 |
| split_time | TIMESTAMP | NOT NULL | 分割时间 |
| outbound_time | TIMESTAMP | | 出库时间 |
| status | VARCHAR(20) | NOT NULL | SPLIT / DISPATCHED / SIGNED / SERVED |
| unit_price | DECIMAL(10,2) | | 演示单价（元/kg） |
| note | VARCHAR(255) | | |

### 2.15 delivery_record 配送记录

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| delivery_no | VARCHAR(40) | UNIQUE, NOT NULL | DL-20261130-0001 |
| meat_batch_id | BIGINT | FK → meat_batch, NOT NULL | |
| merchant_id | BIGINT | FK → merchant, NOT NULL | 配送去向 |
| dispatch_time | TIMESTAMP | | 配送发出 |
| signed_time | TIMESTAMP | | 商户签收 |
| served_time | TIMESTAMP | 可空 | 上桌（不得用签收时间代替） |
| receiver_name | VARCHAR(32) | | 收货人 |
| status | VARCHAR(20) | NOT NULL | 与 meat_batch.status 同步 |
| remark | VARCHAR(255) | | |

### 2.16 system_config 系统配置

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | PK | |
| config_key | VARCHAR(64) | UNIQUE, NOT NULL | 见下表 |
| config_value | VARCHAR(255) | NOT NULL | |
| description | VARCHAR(255) | | |

内置配置项：

| key | 默认值 | 说明 |
|---|---|---|
| `freshness.limit.minutes` | 240 | 经营时效目标，可在 `/demo` 修改 |
| `freshness.near.limit.minutes` | 180 | 临近阈值，必须小于上限 |
| `demo.seed` | 42 | 合成数据随机种子 |
| `demo.cattle.count` | 100 | 合成黄牛数量 |
| `demo.generated.at` | — | 最近一次生成时间 |
| `demo.dataset.version` | 1 | 数据集版本 |

---

## 3. 枚举取值

### 3.1 CattleStatus 牛只状态

| 值 | 中文 | 语义 |
|---|---|---|
| HOLDING | 在栏蓄养 | 默认状态，占用栏舍 |
| QUARANTINED | 隔离观察 | 禁止直接屠宰 |
| RESERVED_FOR_BREEDING | 留种繁育 | 预设拓展场景 |
| PENDING_SLAUGHTER | 待屠宰 | 可创建屠宰计划 |
| SLAUGHTERED | 已屠宰 | 终态，不占用栏舍 |

### 3.2 其他枚举

- `CattleSex`：MALE 公牛 / FEMALE 母牛
- `IntendedUse`：HOLDING / QUARANTINE / BREEDING / SLAUGHTER
- `MeatCut`：DIAOLONG 吊龙、SHIBING 匙柄、SHIREN 匙仁、NENROU 嫩肉、WUHUA_ZHI 五花趾、
  SANHUA_ZHI 三花趾、XIONGKOU_LAO 胸口朥、NIUNAN 牛腩、OTHER 其他肉品
- `MeatStatus`：SPLIT 已分割待出库 / DISPATCHED 配送中 / SIGNED 已签收 / SERVED 已上桌
- `SlaughterStatus`：PLANNED / ANTE_MORTEM_PASSED / COMPLETED / CANCELLED
- `OrderStatus`：CREATED / CONFIRMED / FULFILLED / CANCELLED
- `HealthRecordType`：ROUTINE / QUARANTINE / ABNORMAL
- `WeightSource`：INTAKE / ROUTINE / PRE_SLAUGHTER
- `HoldingRecordKind`：FEEDING / TRANSFER / OTHER
- `PenStatus`：ENABLED / DISABLED
- `FreshnessLevel`（不落库，运行时计算）：NORMAL / NEAR_LIMIT / AT_LIMIT / OVERDUE

---

## 4. 关系与完整性

| 关系 | 基数 | 实现 |
|---|---|---|
| 供应商 → 调运批次 | 1 : N | `transport_batch.supplier_id` |
| 调运批次 → 黄牛 | 1 : N | `cattle.transport_batch_id` |
| 栏舍 → 黄牛 | 1 : N（仅活体） | `cattle.pen_id`，已屠宰置 NULL |
| 黄牛 → 蓄养/健康/体重/状态日志 | 1 : N | 各子表 `cattle_id` |
| 黄牛 → 留种记录 | 1 : N（演示为 1 : 1） | `breeding_record.cattle_id` |
| 黄牛 → 屠宰记录 | 1 : 0..1 已完成 | 由 Service 校验唯一性 |
| 屠宰记录 → 肉品批次 | 1 : N | `meat_batch.slaughter_record_id` |
| 商户 → 订单 | 1 : N | `supply_order.merchant_id` |
| 订单 → 订单明细 | 1 : N | `supply_order_item.order_id` |
| 订单明细 → 肉品批次 | 1 : 0..1 | `meat_batch.order_item_id` |
| 肉品批次 → 配送记录 | 1 : 0..1 | `delivery_record.meat_batch_id` |

未在数据库层强制、但由 Service 保证的约束：

1. 一牛最多一条 `COMPLETED` 屠宰记录（`existsByCattleIdAndStatus` 预检）；
2. 同一屠宰记录的分割重量合计 ≤ `carcass_weight`（写入前累加校验）；
3. 栏舍占用 ≤ `capacity`（分配/转栏前统计）；
4. 已屠宰黄牛不得新增蓄养类记录、不得占用栏舍；
5. 时间链单调：入场 ≤ 蓄养 ≤ 屠宰 ≤ 分割 ≤ 出库 ≤ 配送 ≤ 签收 ≤ 上桌；
6. 所有重量、金额、容量非负。

> 之所以把上述规则放在 Service 而不是数据库约束：需要给出**中文可读原因**并写入状态留痕，
> 数据库 CHECK 约束无法表达"谁在什么时候因为什么被拒绝"。

---

## 5. 索引建议

JPA 自动为唯一键建唯一索引；`ddl-auto=update` 下 H2 会按实体注解创建。建议在 MySQL 环境补充：

| 表 | 索引 | 用途 |
|---|---|---|
| cattle | (status) | 状态计数与列表筛选 |
| cattle | (arrival_time) | 七日趋势与入场筛选 |
| cattle | (pen_id) | 栏舍占用统计 |
| holding_record | (cattle_id, record_date) | 蓄养历史与成本汇总 |
| meat_batch | (cattle_id), (status), (slaughter_record_id) | 溯源、待配送、分割校验 |
| delivery_record | (meat_batch_id), (status) | 时效预警与签收操作 |

---

## 6. 切换 MySQL 的步骤

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/chmsts?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: chmsts
    password: ******
    driver-class-name: com.mysql.cj.jdbc.Driver
  jpa:
    hibernate:
      ddl-auto: update
```

`pom.xml` 已包含 `mysql-connector-j`（`runtime`, optional），无需改代码。
