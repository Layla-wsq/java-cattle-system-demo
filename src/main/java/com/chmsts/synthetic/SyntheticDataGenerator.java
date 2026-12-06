package com.chmsts.synthetic;

import com.chmsts.entity.BreedingRecord;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.CattleStatusLog;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.HealthRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.Pen;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.Supplier;
import com.chmsts.entity.SupplyOrder;
import com.chmsts.entity.SupplyOrderItem;
import com.chmsts.entity.TransportBatch;
import com.chmsts.entity.WeightRecord;
import com.chmsts.enums.CattleSex;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.HealthRecordType;
import com.chmsts.enums.HoldingRecordKind;
import com.chmsts.enums.IntendedUse;
import com.chmsts.enums.MeatCut;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.OrderStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.enums.WeightSource;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.SupplyOrderItemRepository;
import com.chmsts.repository.SupplyOrderRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.WeightRecordRepository;
import com.chmsts.service.MeatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 合成数据生成器（任务书第 9 章）。
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>固定随机种子（默认 42），同一 seed 得到完全一致的数据集；</li>
 *   <li>不依赖概率"碰运气"构造演示场景，而是<b>确定性指定</b>若干头牛的时间点，
 *       保证正常配送 / 配送中 / 临近 60 分钟 / 已超时 / 待宰前检查 / 隔离 / 留种
 *       七类场景一定存在；</li>
 *   <li>所有时间链由"入场时间"向前推导，因此入场 &lt; 蓄养 &lt; 屠宰 &lt; 分割 &lt; 配送 &lt; 签收 &lt; 上桌
 *       在构造上天然成立；</li>
 *   <li>重量约束：分割重量合计 ≤ 胴体重量（生成时按比例分配，且有总量上限）。</li>
 * </ul>
 */
@Component
public class SyntheticDataGenerator {

    private static final Logger log = LoggerFactory.getLogger(SyntheticDataGenerator.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter YEAR = DateTimeFormatter.ofPattern("yyyy");

    // ---- 30 家虚构主体名称，不含任何真实个人或企业信息 ----
    private static final String[][] SUPPLIER_SEEDS = {
            {"云南", "曲靖", "滇东黄牛调运合作联社"},
            {"云南", "昭通", "乌蒙山肉牛贸易行"},
            {"贵州", "毕节", "黔西北黄牛集散中心"},
            {"贵州", "安顺", "黔中牲畜调运商行"},
            {"四川", "凉山", "凉山州黄牛贸易公司"},
            {"四川", "宜宾", "川南活牛调运站"},
            {"广西", "百色", "桂西黄牛交易商行"},
            {"广东", "湛江", "粤西本地黄牛供应点"},
    };

    private static final String[][] MERCHANT_SEEDS = {
            {"金平牛肉火锅（演示店）", "牛肉火锅店"},
            {"潮味轩牛肉火锅（演示店）", "牛肉火锅店"},
            {"老市区牛庄（演示店）", "牛肉火锅店"},
            {"侨乡牛肉城（演示店）", "牛肉火锅店"},
            {"濠江鲜牛馆（演示店）", "牛肉火锅店"},
            {"龙湖牛肉档（演示店）", "牛肉档"},
            {"澄海鲜肉档（演示店）", "牛肉档"},
            {"南澳海鲜火锅（演示店）", "牛肉火锅店"},
            {"潮阳牛味小馆（演示店）", "牛肉火锅店"},
            {"揭阳牛肉铺（演示店）", "牛肉档"},
            {"汕尾生鲜配送（演示店）", "生鲜配送"},
            {"潮安生鲜集配（演示店）", "生鲜配送"},
    };

    private static final Map<MeatCut, Double> CUT_SHARE = new LinkedHashMap<>();

    static {
        CUT_SHARE.put(MeatCut.DIAOLONG, 0.07);
        CUT_SHARE.put(MeatCut.SHIBING, 0.05);
        CUT_SHARE.put(MeatCut.SHIREN, 0.05);
        CUT_SHARE.put(MeatCut.NENROU, 0.18);
        CUT_SHARE.put(MeatCut.WUHUA_ZHI, 0.045);
        CUT_SHARE.put(MeatCut.SANHUA_ZHI, 0.045);
        CUT_SHARE.put(MeatCut.XIONGKOU_LAO, 0.08);
        CUT_SHARE.put(MeatCut.NIUNAN, 0.22);
        CUT_SHARE.put(MeatCut.OTHER, 0.14);
    }

    private final SupplierRepository supplierRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final PenRepository penRepository;
    private final MerchantRepository merchantRepository;
    private final CattleRepository cattleRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final CattleStatusLogRepository statusLogRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final SupplyOrderItemRepository orderItemRepository;

    public SyntheticDataGenerator(SupplierRepository supplierRepository,
                                  TransportBatchRepository transportBatchRepository,
                                  PenRepository penRepository,
                                  MerchantRepository merchantRepository,
                                  CattleRepository cattleRepository,
                                  HoldingRecordRepository holdingRecordRepository,
                                  HealthRecordRepository healthRecordRepository,
                                  WeightRecordRepository weightRecordRepository,
                                  CattleStatusLogRepository statusLogRepository,
                                  BreedingRecordRepository breedingRecordRepository,
                                  SlaughterRecordRepository slaughterRecordRepository,
                                  MeatBatchRepository meatBatchRepository,
                                  DeliveryRecordRepository deliveryRecordRepository,
                                  SupplyOrderRepository supplyOrderRepository,
                                  SupplyOrderItemRepository orderItemRepository) {
        this.supplierRepository = supplierRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.penRepository = penRepository;
        this.merchantRepository = merchantRepository;
        this.cattleRepository = cattleRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.statusLogRepository = statusLogRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    // ================================================================== 主流程

    @Transactional
    public GenerationResult generate(long seed, int cattleCount) {
        long startMillis = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        Random rnd = new Random(seed);
        GenerationResult result = new GenerationResult();
        result.setSeed(seed);
        result.setRequestedCattleCount(cattleCount);
        result.setReferenceTime(now);

        Counters c = new Counters();

        // 1) 供应商
        List<Supplier> suppliers = createSuppliers();
        result.put("suppliers", supplierRepository.count());

        // 2) 调运批次（到达时间覆盖最近 30 天）
        List<TransportBatch> batches = createBatches(suppliers, now, rnd);
        result.put("transport_batches", transportBatchRepository.count());

        // 3) 栏舍
        List<Pen> pens = createPens();
        result.put("pens", penRepository.count());

        // 4) 商户
        List<Merchant> merchants = createMerchants();
        result.put("merchants", merchantRepository.count());

        // 5) 黄牛主体
        List<Cattle> cattleList = createCattle(batches, cattleCount, now, rnd);
        result.put("cattle", cattleRepository.count());

        // 6) 状态分层（确定性比例）
        int slaughtered = (int) Math.round(cattleCount * 0.25);
        int pending = (int) Math.round(cattleCount * 0.15);
        int quarantined = (int) Math.round(cattleCount * 0.05);
        int breeding = (int) Math.round(cattleCount * 0.05);
        int holding = cattleCount - slaughtered - pending - quarantined - breeding;

        List<Cattle> pool = new ArrayList<>(cattleList);
        pool.sort(Comparator.comparing(Cattle::getArrivalTime));

        // 已屠宰优先取最早到达的牛（保证有足够蓄养时间）
        List<Cattle> slaughterGroup = new ArrayList<>(pool.subList(0, slaughtered));
        List<Cattle> rest = new ArrayList<>(pool.subList(slaughtered, pool.size()));
        Collections.shuffle(rest, new Random(seed * 31 + 7));

        List<Cattle> pendingGroup = new ArrayList<>(rest.subList(0, pending));
        List<Cattle> quarantineGroup = new ArrayList<>(rest.subList(pending, pending + quarantined));
        List<Cattle> breedingGroup = new ArrayList<>(rest.subList(pending + quarantined,
                pending + quarantined + breeding));
        List<Cattle> holdingGroup = new ArrayList<>(rest.subList(pending + quarantined + breeding, rest.size()));

        // 7) 栏舍分配（活体）
        List<Cattle> alive = new ArrayList<>();
        alive.addAll(holdingGroup);
        alive.addAll(pendingGroup);
        alive.addAll(quarantineGroup);
        alive.addAll(breedingGroup);
        alive.sort(Comparator.comparing(Cattle::getCattleNo));
        Map<Long, Integer> occupancy = new LinkedHashMap<>();
        assignPens(alive, pens, occupancy);

        // 8) 在栏蓄养类记录（饲喂 / 健康 / 体重 / 状态日志）
        for (Cattle cattle : holdingGroup) {
            createStatusLog(cattle, null, CattleStatus.HOLDING, cattle.getArrivalTime(), "入场登记");
            createHoldingRecords(cattle, now, rnd, c);
            createHealthRecords(cattle, now, rnd, c);
            createRoutineWeight(cattle, now, rnd, now);
        }
        for (Cattle cattle : pendingGroup) {
            createStatusLog(cattle, null, CattleStatus.HOLDING, cattle.getArrivalTime(), "入场登记");
            createHoldingRecords(cattle, now, rnd, c);
            createHealthRecords(cattle, now, rnd, c);
            createRoutineWeight(cattle, now, rnd, now);
            LocalDateTime changeTime = now.minusHours(6 + rnd.nextInt(30));
            if (changeTime.isBefore(cattle.getArrivalTime())) {
                changeTime = cattle.getArrivalTime().plusHours(2);
            }
            createStatusLog(cattle, CattleStatus.HOLDING, CattleStatus.PENDING_SLAUGHTER, changeTime,
                    "按当日消费订单安排屠宰");
            cattle.setIntendedUse(IntendedUse.SLAUGHTER);
            cattle.setStatus(CattleStatus.PENDING_SLAUGHTER);
        }
        for (Cattle cattle : quarantineGroup) {
            createStatusLog(cattle, null, CattleStatus.HOLDING, cattle.getArrivalTime(), "入场登记");
            createHoldingRecords(cattle, now, rnd, c);
            createHealthRecords(cattle, now, rnd, c);
            LocalDateTime changeTime = now.minusHours(8 + rnd.nextInt(40));
            if (changeTime.isBefore(cattle.getArrivalTime())) {
                changeTime = cattle.getArrivalTime().plusHours(3);
            }
            createStatusLog(cattle, CattleStatus.HOLDING, CattleStatus.QUARANTINED, changeTime,
                    "到场观察发现轻微应激，转入隔离栏观察");
            HealthRecord hr = new HealthRecord();
            hr.setCattle(cattle);
            hr.setRecordTime(changeTime.plusMinutes(30));
            hr.setRecordType(HealthRecordType.QUARANTINE);
            hr.setTemperature(money(38.5 + rnd.nextDouble() * 0.8));
            hr.setConditionDesc("转入隔离观察：食欲下降、精神偏弱，持续监测体温");
            hr.setHandler("蓄养员");
            healthRecordRepository.save(hr);
            cattle.setIntendedUse(IntendedUse.QUARANTINE);
            cattle.setStatus(CattleStatus.QUARANTINED);
        }
        for (Cattle cattle : breedingGroup) {
            createStatusLog(cattle, null, CattleStatus.HOLDING, cattle.getArrivalTime(), "入场登记");
            createHoldingRecords(cattle, now, rnd, c);
            createHealthRecords(cattle, now, rnd, c);
            createRoutineWeight(cattle, now, rnd, now);
            LocalDateTime changeTime = now.minusDays(1 + rnd.nextInt(5));
            if (changeTime.isBefore(cattle.getArrivalTime())) {
                changeTime = cattle.getArrivalTime().plusDays(1);
            }
            createStatusLog(cattle, CattleStatus.HOLDING, CattleStatus.RESERVED_FOR_BREEDING, changeTime,
                    "体型与毛色表现良好，决定留种观察");
            BreedingRecord br = new BreedingRecord();
            br.setCattle(cattle);
            br.setDecisionDate(changeTime.toLocalDate());
            br.setReason("体况良好、骨架结构优，具备留种观察价值");
            br.setEvaluation("背部平直，四肢结实，采食稳定（演示评价）");
            br.setPlannedMate("计划与场内优质种公牛配对观察");
            br.setFollowUpNote("保持过渡期饲喂方案，观察 2 周后再评估");
            br.setOperator("经营者");
            breedingRecordRepository.save(br);
            cattle.setIntendedUse(IntendedUse.BREEDING);
            cattle.setStatus(CattleStatus.RESERVED_FOR_BREEDING);
        }

        // 9) 已屠宰：屠宰记录 + 蓄养 + 肉品 + 配送
        createSlaughterChain(slaughterGroup, merchants, now, rnd, c);
        result.scenario("已超出时效目标的配送中肉品（头）", c.scenarioOverdue);
        result.scenario("临近时效上限的配送中肉品（头）", c.scenarioNear);
        result.scenario("正常时效内的配送中肉品（头）", c.scenarioNormalTransit);
        result.scenario("正常完成配送并上桌的肉品（头）", c.scenarioServed);

        // 10) 订单与履约关系
        createOrders(merchants, now, rnd, c);

        // 11) 部分待宰黄牛创建屠宰计划（等待宰前检查场景）
        int planned = 0;
        for (Cattle cattle : pendingGroup) {
            if (planned >= Math.min(4, pendingGroup.size())) {
                break;
            }
            SlaughterRecord record = new SlaughterRecord();
            record.setRecordNo("SL-" + now.format(DAY) + "-P" + String.format("%02d", planned + 1));
            record.setCattle(cattle);
            record.setPlanTime(now.plusHours(4 + planned * 3L));
            record.setStatus(SlaughterStatus.PLANNED);
            record.setNote("按商户预订单安排的屠宰计划（等待宰前检查）");
            slaughterRecordRepository.save(record);
            planned++;
        }
        result.scenario("等待宰前检查的屠宰计划", planned);
        result.scenario("隔离观察黄牛", quarantineGroup.size());
        result.scenario("留种繁育黄牛", breedingGroup.size());

        // 12) 保存状态
        cattleRepository.saveAll(cattleList);

        // 13) 统计
        result.put("holding_record", holdingRecordRepository.count());
        result.put("health_record", healthRecordRepository.count());
        result.put("weight_record", weightRecordRepository.count());
        result.put("cattle_status_log", statusLogRepository.count());
        result.put("breeding_record", breedingRecordRepository.count());
        result.put("slaughter_record", slaughterRecordRepository.count());
        result.put("meat_batch", meatBatchRepository.count());
        result.put("delivery_record", deliveryRecordRepository.count());
        result.put("supply_order", supplyOrderRepository.count());
        result.put("supply_order_item", orderItemRepository.count());

        result.getStatusCounts().put(CattleStatus.HOLDING.name(), (long) holdingGroup.size());
        result.getStatusCounts().put(CattleStatus.PENDING_SLAUGHTER.name(), (long) pendingGroup.size());
        result.getStatusCounts().put(CattleStatus.QUARANTINED.name(), (long) quarantineGroup.size());
        result.getStatusCounts().put(CattleStatus.RESERVED_FOR_BREEDING.name(), (long) breedingGroup.size());
        result.getStatusCounts().put(CattleStatus.SLAUGHTERED.name(), (long) slaughterGroup.size());

        result.setElapsedMillis(System.currentTimeMillis() - startMillis);
        log.info("合成数据生成完成：{} 头黄牛，耗时 {} ms", cattleList.size(), result.getElapsedMillis());
        return result;
    }


    // ================================================================== 主数据

    private List<Supplier> createSuppliers() {
        List<Supplier> list = new ArrayList<>();
        for (int i = 0; i < SUPPLIER_SEEDS.length; i++) {
            String[] seed = SUPPLIER_SEEDS[i];
            Supplier supplier = new Supplier();
            supplier.setCode("SUP" + String.format("%02d", i + 1));
            supplier.setName(seed[2]);
            supplier.setContactName("联系人" + (char) ('A' + i));
            supplier.setPhone("1380000" + String.format("%04d", 1000 + i));
            supplier.setProvince(seed[0]);
            supplier.setCity(seed[1]);
            supplier.setAddress(seed[0] + seed[1] + "活牛交易市场（演示地址）");
            supplier.setNote("演示用虚构供应商，不代表真实主体");
            list.add(supplierRepository.save(supplier));
        }
        return list;
    }

    private List<TransportBatch> createBatches(List<Supplier> suppliers, LocalDateTime now, Random rnd) {
        List<TransportBatch> list = new ArrayList<>();
        // 12 个批次：第 0—10 批来自 7 家外省供应商，第 11 批来自广东本地供应商
        for (int i = 0; i < 12; i++) {
            Supplier supplier;
            if (i == 11) {
                // 广东本地（8 家中的第 8 家，索引 7）
                supplier = suppliers.get(7);
            } else {
                supplier = suppliers.get(i % 7);
            }
            long daysAgo = 2 + (11 - i) * 2L;   // 从 27 天前到 2 天前
            LocalDateTime arrive = now.minusDays(daysAgo).minusHours(rnd.nextInt(8));
            LocalDateTime depart = arrive.minusHours(12 + rnd.nextInt(12));
            TransportBatch batch = new TransportBatch();
            batch.setBatchNo("TB-" + arrive.format(DAY) + "-" + String.format("%02d", i + 1));
            batch.setSupplier(supplier);
            batch.setOriginProvince(supplier.getProvince());
            batch.setOriginCity(supplier.getCity());
            batch.setVehicleNo("粤D" + (char) ('A' + rnd.nextInt(6)) + String.format("%04d", 1000 + rnd.nextInt(8999)));
            batch.setDepartTime(depart);
            batch.setArriveTime(arrive);
            batch.setNote(i == 11 ? "本地补充货源（演示）" : "跨省调运，运输时长约 12—24 小时（演示）");
            list.add(transportBatchRepository.save(batch));
        }
        return list;
    }

    private List<Pen> createPens() {
        int[] capacities = {12, 12, 11, 11, 10, 10, 10, 9};
        String[] zones = {"东区", "东区", "东区", "西区", "西区", "西区", "隔离区", "隔离区"};
        List<Pen> list = new ArrayList<>();
        for (int i = 0; i < capacities.length; i++) {
            Pen pen = new Pen();
            pen.setPenNo("PEN-" + String.format("%02d", i + 1));
            pen.setName((i + 1) + "号栏");
            pen.setCapacity(capacities[i]);
            pen.setLocation(zones[i]);
            pen.setStatus(com.chmsts.enums.PenStatus.ENABLED);
            pen.setNote(zones[i].equals("隔离区") ? "隔离观察专用栏（演示）" : "普通蓄养栏（演示）");
            list.add(penRepository.save(pen));
        }
        return list;
    }

    private List<Merchant> createMerchants() {
        List<Merchant> list = new ArrayList<>();
        for (int i = 0; i < MERCHANT_SEEDS.length; i++) {
            Merchant merchant = new Merchant();
            merchant.setCode("MER" + String.format("%02d", i + 1));
            merchant.setName(MERCHANT_SEEDS[i][0]);
            merchant.setCategory(MERCHANT_SEEDS[i][1]);
            merchant.setContactName("店长" + (char) ('A' + i));
            merchant.setPhone("1390000" + String.format("%04d", 2000 + i));
            merchant.setAddress("汕头市演示路 " + (10 + i) + " 号（虚构地址）");
            merchant.setNote("演示用虚构商户");
            list.add(merchantRepository.save(merchant));
        }
        return list;
    }

    // ================================================================== 黄牛

    private List<Cattle> createCattle(List<TransportBatch> batches, int cattleCount,
                                      LocalDateTime now, Random rnd) {
        List<Cattle> list = new ArrayList<>();
        // 分配头数：批次 0—6 各 9 头，批次 7—10 各 8 头，批次 11（广东本地）5 头
        int[] counts;
        if (cattleCount == 100) {
            counts = new int[]{9, 9, 9, 9, 9, 9, 9, 8, 8, 8, 8, 5};
        } else {
            counts = new int[12];
            int base = cattleCount / 12;
            int extra = cattleCount % 12;
            for (int i = 0; i < 12; i++) {
                counts[i] = base + (i < extra ? 1 : 0);
            }
        }

        int seq = 0;
        for (int b = 0; b < batches.size() && seq < cattleCount; b++) {
            TransportBatch batch = batches.get(b);
            for (int k = 0; k < counts[b] && seq < cattleCount; k++) {
                seq++;
                LocalDateTime arrival = batch.getArriveTime().plusMinutes(15 + rnd.nextInt(200));
                if (arrival.isAfter(now.minusHours(2))) {
                    arrival = now.minusHours(2);
                }
                Cattle cattle = new Cattle();
                cattle.setCattleNo("CHM-" + arrival.format(YEAR) + "-" + String.format("%04d", seq));
                cattle.setEarTag("DEMO" + String.format("%06d", 100000 + seq));
                cattle.setBreed(breedOf(batch.getOriginProvince()));
                cattle.setOriginProvince(batch.getOriginProvince());
                cattle.setOriginCity(batch.getOriginCity());
                cattle.setSupplier(batch.getSupplier());
                cattle.setTransportBatch(batch);
                cattle.setSex(rnd.nextDouble() < 0.82 ? CattleSex.MALE : CattleSex.FEMALE);
                cattle.setAgeMonths(18 + rnd.nextInt(31));
                BigDecimal weight = money(250 + rnd.nextDouble() * 300);
                cattle.setArrivalWeight(weight);
                cattle.setCurrentWeight(weight);
                double unitPrice = 36.0 + rnd.nextDouble() * 6.0;
                cattle.setPurchasePrice(weight.multiply(BigDecimal.valueOf(unitPrice))
                        .setScale(2, RoundingMode.HALF_UP));
                cattle.setArrivalTime(arrival);
                cattle.setQuarantineNo("SYN" + arrival.format(DAY) + String.format("%03d", seq % 1000));
                cattle.setStatus(CattleStatus.HOLDING);
                cattle.setIntendedUse(IntendedUse.HOLDING);
                cattle.setRemarks("演示数据：由 SyntheticDataGenerator 生成");
                list.add(cattleRepository.save(cattle));
            }
        }
        return list;
    }

    private String breedOf(String province) {
        return switch (province) {
            case "云南" -> "云南黄牛";
            case "贵州" -> "贵州黄牛";
            case "四川" -> "西门塔尔杂交牛";
            case "广西" -> "地方黄牛（桂西型）";
            case "广东" -> "本地黄牛（雷琼型）";
            default -> "地方黄牛";
        };
    }

    private void assignPens(List<Cattle> alive, List<Pen> pens, Map<Long, Integer> occupancy) {
        int index = 0;
        for (Cattle cattle : alive) {
            for (int attempt = 0; attempt < pens.size(); attempt++) {
                Pen pen = pens.get((index + attempt) % pens.size());
                int used = occupancy.getOrDefault(pen.getId(), 0);
                if (used < pen.getCapacity()) {
                    cattle.setPen(pen);
                    occupancy.put(pen.getId(), used + 1);
                    index = (index + attempt) % pens.size();
                    cattleRepository.save(cattle);
                    break;
                }
            }
        }
    }

    // ================================================================== 蓄养记录

    private void createHoldingRecords(Cattle cattle, LocalDateTime now, Random rnd, Counters c) {
        LocalDate start = cattle.getArrivalTime().toLocalDate();
        LocalDate end = now.toLocalDate();
        long days = Math.min(30, Math.max(1, Duration.between(start.atStartOfDay(), end.atStartOfDay()).toDays()));
        for (int d = 0; d < days; d++) {
            LocalDate date = start.plusDays(d);
            if (date.isAfter(end)) {
                break;
            }
            HoldingRecord record = new HoldingRecord();
            record.setCattle(cattle);
            record.setPen(cattle.getPen());
            record.setRecordKind(HoldingRecordKind.FEEDING);
            record.setRecordDate(date);
            record.setFeedType(rnd.nextDouble() < 0.5 ? "青贮+精料" : "干草+精料");
            record.setFeedKg(money(9 + rnd.nextDouble() * 5));
            record.setFeedCost(money(28 + rnd.nextDouble() * 18));
            record.setCareCost(money(8 + rnd.nextDouble() * 6));
            record.setOtherCost(money(rnd.nextDouble() < 0.15 ? rnd.nextDouble() * 20 : 0));
            record.setNote(d == 0 ? "入场首日过渡饲喂" : null);
            holdingRecordRepository.save(record);
            c.holding++;
        }
    }

    private void createHealthRecords(Cattle cattle, LocalDateTime now, Random rnd, Counters c) {
        int count = 1 + rnd.nextInt(3);
        for (int i = 0; i < count; i++) {
            LocalDateTime time = cattle.getArrivalTime().plusHours(4 + rnd.nextInt(72));
            if (time.isAfter(now.minusMinutes(30))) {
                time = now.minusMinutes(30 + rnd.nextInt(600));
            }
            HealthRecord record = new HealthRecord();
            record.setCattle(cattle);
            record.setRecordTime(time);
            boolean abnormal = rnd.nextDouble() < 0.12;
            record.setRecordType(abnormal ? HealthRecordType.ABNORMAL : HealthRecordType.ROUTINE);
            record.setTemperature(money(38.0 + rnd.nextDouble() * 1.2));
            record.setConditionDesc(abnormal ? "食欲略降，精神尚可，持续观察" : "精神状态良好，采食正常");
            record.setHandler("蓄养员");
            healthRecordRepository.save(record);
            c.health++;
        }
    }

    private void createRoutineWeight(Cattle cattle, LocalDateTime now, Random rnd, LocalDateTime limit) {
        LocalDateTime time = cattle.getArrivalTime().plusDays(1 + rnd.nextInt(3));
        if (time.isAfter(limit) || time.isAfter(now.minusMinutes(30))) {
            return;
        }
        WeightRecord record = new WeightRecord();
        record.setCattle(cattle);
        record.setRecordTime(time);
        BigDecimal gain = money(2 + rnd.nextDouble() * 8);
        record.setWeightKg(cattle.getArrivalWeight().add(gain));
        record.setSource(WeightSource.ROUTINE);
        record.setNote("过渡期例行称重");
        weightRecordRepository.save(record);
        cattle.setCurrentWeight(record.getWeightKg());
    }

    private void createStatusLog(Cattle cattle, CattleStatus from, CattleStatus to,
                                 LocalDateTime time, String reason) {
        CattleStatusLog log = new CattleStatusLog();
        log.setCattle(cattle);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setChangeTime(time);
        log.setReason(reason);
        log.setOperator("经营者");
        statusLogRepository.save(log);
    }

    // ================================================================== 屠宰链

    private void createSlaughterChain(List<Cattle> group, List<Merchant> merchants,
                                      LocalDateTime now, Random rnd, Counters c) {
        // 场景分配（确定性）：保证七类场景都真实存在
        // 0—2   : 屠宰 250—300 分钟前，仍在配送 → 已超时
        // 3—4   : 屠宰 195—230 分钟前，仍在配送 → 临近时效上限（剩余 < 60 分钟）
        // 5—7   : 屠宰 100—150 分钟前，仍在配送 → 正常时效内的配送中
        // 8—10  : 屠宰 200—260 分钟前，已签收并上桌（签收在上限内）→ 正常完成配送及消费
        // 11—24 : 屠宰 1—20 天前，大部分已签收/上桌
        for (int i = 0; i < group.size(); i++) {
            Cattle cattle = group.get(i);
            LocalDateTime slaughterTime;
            String scenario;
            if (i <= 2) {
                slaughterTime = now.minusMinutes(250 + rnd.nextInt(50));
                scenario = "OVERDUE_TRANSIT";
            } else if (i <= 4) {
                slaughterTime = now.minusMinutes(195 + rnd.nextInt(35));
                scenario = "NEAR_LIMIT_TRANSIT";
            } else if (i <= 7) {
                slaughterTime = now.minusMinutes(100 + rnd.nextInt(50));
                scenario = "NORMAL_TRANSIT";
            } else if (i <= 10) {
                slaughterTime = now.minusMinutes(200 + rnd.nextInt(60));
                scenario = "SERVED_WITHIN_LIMIT";
            } else {
                slaughterTime = now.minusDays(1 + rnd.nextInt(20)).minusHours(rnd.nextInt(6));
                scenario = "HISTORIC";
            }
            // 入场时间必须早于屠宰时间
            if (cattle.getArrivalTime().isAfter(slaughterTime.minusHours(20))) {
                cattle.setArrivalTime(slaughterTime.minusDays(2).minusHours(6));
                cattleRepository.save(cattle);
            }

            // 蓄养记录截止到屠宰前一天
            LocalDate start = cattle.getArrivalTime().toLocalDate();
            LocalDate end = slaughterTime.toLocalDate();
            long days = Math.max(1, Duration.between(start.atStartOfDay(), end.atStartOfDay()).toDays());
            for (int d = 0; d < Math.min(30, days); d++) {
                HoldingRecord record = new HoldingRecord();
                record.setCattle(cattle);
                record.setPen(cattle.getPen());
                record.setRecordKind(HoldingRecordKind.FEEDING);
                record.setRecordDate(start.plusDays(d));
                record.setFeedType("青贮+精料");
                record.setFeedKg(money(9 + rnd.nextDouble() * 5));
                record.setFeedCost(money(28 + rnd.nextDouble() * 18));
                record.setCareCost(money(8 + rnd.nextDouble() * 6));
                record.setOtherCost(BigDecimal.ZERO);
                holdingRecordRepository.save(record);
                c.holding++;
            }
            createHealthRecordsBefore(cattle, slaughterTime, rnd, c);
            createRoutineWeight(cattle, now, rnd, slaughterTime.minusMinutes(10));

            // 状态日志：入场 → 待宰 → 已屠宰
            createStatusLog(cattle, null, CattleStatus.HOLDING, cattle.getArrivalTime(), "入场登记");
            LocalDateTime pendingTime = slaughterTime.minusHours(3 + rnd.nextInt(6));
            if (pendingTime.isBefore(cattle.getArrivalTime().plusHours(4))) {
                pendingTime = cattle.getArrivalTime().plusHours(4);
            }
            createStatusLog(cattle, CattleStatus.HOLDING, CattleStatus.PENDING_SLAUGHTER,
                    pendingTime, "按商户订单安排屠宰");
            createStatusLog(cattle, CattleStatus.PENDING_SLAUGHTER, CattleStatus.SLAUGHTERED,
                    slaughterTime, "屠宰完成");

            // 屠宰记录
            SlaughterRecord record = new SlaughterRecord();
            record.setRecordNo("SL-" + slaughterTime.format(DAY) + "-" + String.format("%03d", i + 1));
            record.setCattle(cattle);
            record.setPlanTime(slaughterTime.minusMinutes(150));
            record.setStatus(SlaughterStatus.COMPLETED);
            record.setAnteMortemResult("宰前健康检查合格，准予屠宰");
            record.setAnteMortemInspector("屠宰检验员");
            record.setAnteMortemTime(slaughterTime.minusMinutes(70));
            record.setSlaughterTime(slaughterTime);
            double rate = 0.52 + rnd.nextDouble() * 0.06;
            record.setCarcassWeight(money(cattle.getCurrentWeight().doubleValue() * rate));
            record.setOperator("屠宰班组长");
            record.setNote("演示数据");
            slaughterRecordRepository.save(record);
            c.slaughter++;

            cattle.setStatus(CattleStatus.SLAUGHTERED);
            cattle.setIntendedUse(IntendedUse.SLAUGHTER);
            cattle.setPen(null);
            cattleRepository.save(cattle);

            // 肉品分割 + 配送
            createMeatAndDelivery(cattle, record, merchants, now, rnd, c, scenario, i);
        }

        long overdue = group.size() > 3 ? 3 : group.size();
        long near = group.size() > 5 ? 2 : 0;
        long normalTransit = group.size() > 8 ? 3 : 0;
        long served = group.size() > 11 ? 3 : 0;
        c.scenarioOverdue = overdue;
        c.scenarioNear = near;
        c.scenarioNormalTransit = normalTransit;
        c.scenarioServed = served;
    }

    private void createHealthRecordsBefore(Cattle cattle, LocalDateTime slaughterTime, Random rnd, Counters c) {
        int count = 1 + rnd.nextInt(2);
        for (int i = 0; i < count; i++) {
            LocalDateTime time = cattle.getArrivalTime().plusHours(6 + rnd.nextInt(48));
            if (time.isAfter(slaughterTime.minusMinutes(120))) {
                time = slaughterTime.minusMinutes(180 + rnd.nextInt(120));
            }
            if (time.isBefore(cattle.getArrivalTime())) {
                time = cattle.getArrivalTime().plusHours(2);
            }
            HealthRecord record = new HealthRecord();
            record.setCattle(cattle);
            record.setRecordTime(time);
            record.setRecordType(HealthRecordType.ROUTINE);
            record.setTemperature(money(38.0 + rnd.nextDouble()));
            record.setConditionDesc("例行观察：精神、采食、反刍均正常");
            record.setHandler("蓄养员");
            healthRecordRepository.save(record);
            c.health++;
        }
    }

    private void createMeatAndDelivery(Cattle cattle, SlaughterRecord slaughter, List<Merchant> merchants,
                                       LocalDateTime now, Random rnd, Counters c,
                                       String scenario, int index) {
        BigDecimal carcass = slaughter.getCarcassWeight();
        double ratio = 0.72 + rnd.nextDouble() * 0.13;   // 分割总重占胴体的 72%—85%
        BigDecimal totalMeat = carcass.multiply(BigDecimal.valueOf(ratio)).setScale(2, RoundingMode.HALF_UP);

        List<MeatCut> cuts = new ArrayList<>(CUT_SHARE.keySet());
        Collections.shuffle(cuts, rnd);
        int cutCount = 5 + rnd.nextInt(4);   // 5—8 个部位
        cuts = cuts.subList(0, Math.min(cutCount, cuts.size()));

        double shareSum = cuts.stream().mapToDouble(CUT_SHARE::get).sum();
        LocalDateTime splitTime = slaughter.getSlaughterTime().plusMinutes(15 + rnd.nextInt(25));

        List<MeatBatch> batches = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;
        for (int k = 0; k < cuts.size(); k++) {
            MeatCut cut = cuts.get(k);
            double share = CUT_SHARE.get(cut) / shareSum * (0.85 + rnd.nextDouble() * 0.3);
            BigDecimal weight = totalMeat.multiply(BigDecimal.valueOf(share)).setScale(2, RoundingMode.HALF_UP);
            if (weight.compareTo(new BigDecimal("0.30")) < 0) {
                weight = new BigDecimal("0.30");
            }
            if (k == cuts.size() - 1) {
                // 最后一块兜底，确保合计不超过胴体
                BigDecimal remain = carcass.subtract(allocated).subtract(new BigDecimal("0.50"));
                if (weight.compareTo(remain) > 0) {
                    weight = remain.max(new BigDecimal("0.30"));
                }
            }
            if (allocated.add(weight).compareTo(carcass) > 0) {
                break;
            }
            allocated = allocated.add(weight);

            MeatBatch batch = new MeatBatch();
            batch.setBatchNo("MB-" + splitTime.format(DAY) + "-" + String.format("%04d", ++c.meatSeq));
            batch.setCattle(cattle);
            batch.setSlaughterRecord(slaughter);
            batch.setCutType(cut);
            batch.setWeightKg(weight);
            batch.setSplitTime(splitTime);
            batch.setUnitPrice(MeatService.defaultPrice(cut));
            batch.setStatus(MeatStatus.SPLIT);
            batch.setNote("演示分割批次");

            // 85% 的批次直接指定商户，其余留待界面分配
            if (rnd.nextDouble() < 0.85) {
                Merchant merchant = merchants.get(rnd.nextInt(merchants.size()));
                batch.setMerchant(merchant);
            }
            MeatBatch saved = meatBatchRepository.save(batch);
            c.meat++;
            batches.add(saved);
        }

        // 配送场景
        for (MeatBatch batch : batches) {
            if (batch.getMerchant() == null) {
                continue;
            }
            LocalDateTime dispatchTime = splitTime.plusMinutes(10 + rnd.nextInt(20));
            boolean makeDelivery;
            if (scenario.equals("OVERDUE_TRANSIT") || scenario.equals("NEAR_LIMIT_TRANSIT")
                    || scenario.equals("NORMAL_TRANSIT")) {
                makeDelivery = true;
            } else if (scenario.equals("SERVED_WITHIN_LIMIT")) {
                makeDelivery = true;
            } else {
                makeDelivery = rnd.nextDouble() < 0.9;
            }
            if (!makeDelivery) {
                continue;
            }
            if (dispatchTime.isAfter(now.minusMinutes(2))) {
                dispatchTime = now.minusMinutes(3);
            }
            DeliveryRecord delivery = new DeliveryRecord();
            delivery.setDeliveryNo("DL-" + dispatchTime.format(DAY) + "-" + String.format("%04d", ++c.deliverySeq));
            delivery.setMeatBatch(batch);
            delivery.setMerchant(batch.getMerchant());
            delivery.setDispatchTime(dispatchTime);
            delivery.setReceiverName("收货人" + (char) ('A' + rnd.nextInt(6)));
            delivery.setStatus(MeatStatus.DISPATCHED);

            batch.setOutboundTime(dispatchTime);
            batch.setStatus(MeatStatus.DISPATCHED);

            boolean signed = switch (scenario) {
                case "OVERDUE_TRANSIT", "NEAR_LIMIT_TRANSIT", "NORMAL_TRANSIT" -> false;
                case "SERVED_WITHIN_LIMIT" -> true;
                default -> rnd.nextDouble() < 0.92;
            };
            if (signed) {
                LocalDateTime signedTime = dispatchTime.plusMinutes(12 + rnd.nextInt(20));
                if (signedTime.isAfter(now.minusMinutes(1))) {
                    signedTime = now.minusMinutes(1);
                }
                delivery.setSignedTime(signedTime);
                delivery.setStatus(MeatStatus.SIGNED);
                batch.setStatus(MeatStatus.SIGNED);

                boolean served = switch (scenario) {
                    case "SERVED_WITHIN_LIMIT" -> true;
                    default -> rnd.nextDouble() < 0.75;
                };
                if (served) {
                    LocalDateTime servedTime = signedTime.plusMinutes(8 + rnd.nextInt(25));
                    if (servedTime.isAfter(now)) {
                        servedTime = now.minusMinutes(1);
                    }
                    if (servedTime.isBefore(signedTime)) {
                        servedTime = signedTime;
                    }
                    delivery.setServedTime(servedTime);
                    delivery.setStatus(MeatStatus.SERVED);
                    batch.setStatus(MeatStatus.SERVED);
                }
            }
            deliveryRecordRepository.save(delivery);
            meatBatchRepository.save(batch);
            c.delivery++;
        }
        c.scenarioLast = scenario;
    }

    // ================================================================== 订单

    private void createOrders(List<Merchant> merchants, LocalDateTime now, Random rnd, Counters c) {
        for (Merchant merchant : merchants) {
            SupplyOrder order = new SupplyOrder();
            LocalDateTime orderTime = now.minusHours(6 + rnd.nextInt(40));
            order.setOrderNo("ORD-" + orderTime.format(DAY) + "-" + String.format("%03d", merchant.getId()));
            order.setMerchant(merchant);
            order.setOrderTime(orderTime);
            order.setRequiredTime(orderTime.plusHours(4 + rnd.nextInt(6)));
            order.setStatus(rnd.nextDouble() < 0.6 ? OrderStatus.CONFIRMED : OrderStatus.CREATED);
            order.setTotalAmount(BigDecimal.ZERO);
            order.setNote("演示订单");
            SupplyOrder saved = supplyOrderRepository.save(order);
            c.order++;

            List<MeatCut> cuts = new ArrayList<>(CUT_SHARE.keySet());
            Collections.shuffle(cuts, rnd);
            int itemCount = 1 + rnd.nextInt(3);
            for (int i = 0; i < itemCount; i++) {
                SupplyOrderItem item = new SupplyOrderItem();
                item.setOrder(saved);
                item.setCutType(cuts.get(i));
                item.setDemandWeight(money(6 + rnd.nextDouble() * 24));
                orderItemRepository.save(item);
                c.orderItem++;
            }
        }
    }

    // ================================================================== 工具

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** 生成过程中的计数器 */
    private static class Counters {
        long holding;
        long health;
        long slaughter;
        long meat;
        long delivery;
        long order;
        long orderItem;
        int meatSeq;
        int deliverySeq;
        long scenarioOverdue;
        long scenarioNear;
        long scenarioNormalTransit;
        long scenarioServed;
        String scenarioLast = "";
    }
}
