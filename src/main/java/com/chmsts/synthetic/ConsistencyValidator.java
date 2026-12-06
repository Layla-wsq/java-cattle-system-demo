package com.chmsts.synthetic;

import com.chmsts.entity.Cattle;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Pen;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.FreshnessLevel;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.service.FreshnessService;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.WeightRecordRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 合成数据一致性校验器（任务书 9.4 / 9.5）。
 *
 * <p>逐条验证业务约束与时间链，生成可读报告；任何一项失败都代表数据集不可用于演示。</p>
 */
@Component
public class ConsistencyValidator {

    private final CattleRepository cattleRepository;
    private final PenRepository penRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final FreshnessService freshnessService;

    public ConsistencyValidator(CattleRepository cattleRepository,
                                PenRepository penRepository,
                                HoldingRecordRepository holdingRecordRepository,
                                HealthRecordRepository healthRecordRepository,
                                WeightRecordRepository weightRecordRepository,
                                SlaughterRecordRepository slaughterRecordRepository,
                                MeatBatchRepository meatBatchRepository,
                                DeliveryRecordRepository deliveryRecordRepository,
                                BreedingRecordRepository breedingRecordRepository,
                                FreshnessService freshnessService) {
        this.cattleRepository = cattleRepository;
        this.penRepository = penRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.freshnessService = freshnessService;
    }

    @Transactional(readOnly = true)
    public ValidationReport validate(int expectedCattle) {
        ValidationReport report = new ValidationReport();
        List<Cattle> cattleList = cattleRepository.findAll();

        // 1. 黄牛主体数量
        report.add("黄牛主体记录数", cattleList.size() == expectedCattle,
                "期望 " + expectedCattle + " 条，实际 " + cattleList.size() + " 条");

        // 2. 状态分布
        Map<CattleStatus, Long> statusMap = new HashMap<>();
        for (Cattle cattle : cattleList) {
            statusMap.merge(cattle.getStatus(), 1L, Long::sum);
        }
        int slaughteredExpected = (int) Math.round(expectedCattle * 0.25);
        int pendingExpected = (int) Math.round(expectedCattle * 0.15);
        int quarantineExpected = (int) Math.round(expectedCattle * 0.05);
        int breedingExpected = (int) Math.round(expectedCattle * 0.05);
        int holdingExpected = expectedCattle - slaughteredExpected - pendingExpected
                - quarantineExpected - breedingExpected;
        boolean statusOk = statusMap.getOrDefault(CattleStatus.HOLDING, 0L) == holdingExpected
                && statusMap.getOrDefault(CattleStatus.PENDING_SLAUGHTER, 0L) == pendingExpected
                && statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L) == quarantineExpected
                && statusMap.getOrDefault(CattleStatus.RESERVED_FOR_BREEDING, 0L) == breedingExpected
                && statusMap.getOrDefault(CattleStatus.SLAUGHTERED, 0L) == slaughteredExpected;
        report.add("状态分布符合设计", statusOk,
                String.format("在栏 %d（期望 %d）· 待宰 %d（%d）· 隔离 %d（%d）· 留种 %d（%d）· 已屠宰 %d（%d）",
                        statusMap.getOrDefault(CattleStatus.HOLDING, 0L), holdingExpected,
                        statusMap.getOrDefault(CattleStatus.PENDING_SLAUGHTER, 0L), pendingExpected,
                        statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L), quarantineExpected,
                        statusMap.getOrDefault(CattleStatus.RESERVED_FOR_BREEDING, 0L), breedingExpected,
                        statusMap.getOrDefault(CattleStatus.SLAUGHTERED, 0L), slaughteredExpected));

        // 3. 已屠宰不占栏舍
        List<Cattle> slaughterHoldingPen = cattleList.stream()
                .filter(c -> c.getStatus() == CattleStatus.SLAUGHTERED && c.getPen() != null).toList();
        report.add("已屠宰黄牛不占用栏舍", slaughterHoldingPen.isEmpty(),
                slaughterHoldingPen.isEmpty() ? "全部已屠宰黄牛 pen = null"
                        : slaughterHoldingPen.size() + " 头仍占用栏舍：" + slaughterHoldingPen.get(0).getCattleNo());

        // 4. 栏舍容量
        StringBuilder capacityDetail = new StringBuilder();
        boolean capacityOk = true;
        for (Pen pen : penRepository.findAllByOrderByPenNoAsc()) {
            long occupancy = penRepository.countOccupancy(pen.getId());
            if (occupancy > pen.getCapacity()) {
                capacityOk = false;
                capacityDetail.append(pen.getPenNo()).append(" 超容 ")
                        .append(occupancy).append("/").append(pen.getCapacity()).append("；");
            }
        }
        report.add("栏舍容量未超限", capacityOk,
                capacityOk ? "所有栏舍占用 ≤ 容量" : capacityDetail.toString());

        // 5. 入场时间早于屠宰时间
        boolean arrivalBeforeSlaughter = true;
        String arrivalDetail = "";
        for (SlaughterRecord record : slaughterRecordRepository.findAll()) {
            if (record.getSlaughterTime() != null && record.getCattle().getArrivalTime() != null
                    && !record.getCattle().getArrivalTime().isBefore(record.getSlaughterTime())) {
                arrivalBeforeSlaughter = false;
                arrivalDetail = record.getCattle().getCattleNo() + " 入场时间不早于屠宰时间";
                break;
            }
        }
        report.add("入场时间早于屠宰时间", arrivalBeforeSlaughter,
                arrivalBeforeSlaughter ? "校验通过" : arrivalDetail);

        // 6. 已屠宰黄牛不得有屠宰后的蓄养/健康/体重记录
        boolean noRecordAfterSlaughter = true;
        String afterDetail = "";
        Map<Long, java.time.LocalDateTime> slaughterTimeByCattle = new HashMap<>();
        for (SlaughterRecord record : slaughterRecordRepository.findAll()) {
            if (record.getStatus() == SlaughterStatus.COMPLETED && record.getSlaughterTime() != null) {
                slaughterTimeByCattle.put(record.getCattle().getId(), record.getSlaughterTime());
            }
        }
        for (Cattle cattle : cattleList) {
            java.time.LocalDateTime slaughterTime = slaughterTimeByCattle.get(cattle.getId());
            if (slaughterTime == null) {
                continue;
            }
            boolean bad = holdingRecordRepository.findByCattleIdOrderByRecordDateDescIdDesc(cattle.getId()).stream()
                    .anyMatch(r -> r.getRecordDate().atStartOfDay().isAfter(slaughterTime));
            if (!bad) {
                bad = healthRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattle.getId()).stream()
                        .anyMatch(r -> r.getRecordTime().isAfter(slaughterTime));
            }
            if (!bad) {
                bad = weightRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattle.getId()).stream()
                        .anyMatch(r -> r.getRecordTime().isAfter(slaughterTime));
            }
            if (bad) {
                noRecordAfterSlaughter = false;
                afterDetail = cattle.getCattleNo() + " 存在屠宰后的蓄养/健康/体重记录";
                break;
            }
        }
        report.add("屠宰后无新增蓄养类记录", noRecordAfterSlaughter,
                noRecordAfterSlaughter ? "校验通过" : afterDetail);

        // 7. 分割重量合计 ≤ 胴体重量
        boolean weightOk = true;
        String weightDetail = "";
        for (SlaughterRecord record : slaughterRecordRepository.findAll()) {
            if (record.getStatus() != SlaughterStatus.COMPLETED) {
                continue;
            }
            BigDecimal sum = meatBatchRepository.sumWeightBySlaughter(record.getId());
            BigDecimal carcass = record.getCarcassWeight();
            if (carcass == null || (sum != null && sum.compareTo(carcass) > 0)) {
                weightOk = false;
                weightDetail = record.getRecordNo() + " 分割合计 " + sum + " kg > 胴体 " + carcass + " kg";
                break;
            }
        }
        report.add("分割重量合计不超过胴体重量", weightOk,
                weightOk ? "全部屠宰记录满足约束" : weightDetail);

        // 8. 配送时间链
        boolean chainOk = true;
        String chainDetail = "";
        for (DeliveryRecord delivery : deliveryRecordRepository.findAll()) {
            MeatBatch batch = delivery.getMeatBatch();
            if (batch.getSplitTime() == null) {
                continue;
            }
            if (delivery.getDispatchTime() != null && delivery.getDispatchTime().isBefore(batch.getSplitTime())) {
                chainOk = false;
                chainDetail = delivery.getDeliveryNo() + " 配送时间早于分割时间";
                break;
            }
            if (delivery.getSignedTime() != null && delivery.getDispatchTime() != null
                    && delivery.getSignedTime().isBefore(delivery.getDispatchTime())) {
                chainOk = false;
                chainDetail = delivery.getDeliveryNo() + " 签收时间早于配送时间";
                break;
            }
            if (delivery.getServedTime() != null && delivery.getSignedTime() != null
                    && delivery.getServedTime().isBefore(delivery.getSignedTime())) {
                chainOk = false;
                chainDetail = delivery.getDeliveryNo() + " 上桌时间早于签收时间";
                break;
            }
        }
        report.add("配送时间链单调递增", chainOk,
                chainOk ? "分割 ≤ 配送 ≤ 签收 ≤ 上桌" : chainDetail);

        // 9. 每头已屠宰黄牛恰好一条完成记录
        boolean oneCompleted = true;
        String completedDetail = "";
        for (Cattle cattle : cattleList) {
            if (cattle.getStatus() != CattleStatus.SLAUGHTERED) {
                continue;
            }
            long completed = slaughterRecordRepository
                    .findByCattleIdOrderByPlanTimeDesc(cattle.getId()).stream()
                    .filter(r -> r.getStatus() == SlaughterStatus.COMPLETED).count();
            if (completed != 1) {
                oneCompleted = false;
                completedDetail = cattle.getCattleNo() + " 完成屠宰记录数 = " + completed;
                break;
            }
        }
        report.add("已屠宰黄牛恰有一条完成屠宰记录", oneCompleted,
                oneCompleted ? "校验通过" : completedDetail);

        // 10. 未屠宰黄牛无肉品记录
        boolean noMeatForAlive = true;
        String aliveDetail = "";
        for (Cattle cattle : cattleList) {
            if (cattle.getStatus() == CattleStatus.SLAUGHTERED) {
                continue;
            }
            if (meatBatchRepository.countByCattleId(cattle.getId()) > 0) {
                noMeatForAlive = false;
                aliveDetail = cattle.getCattleNo() + " 状态为 " + cattle.getStatus().getLabel() + " 却有肉品批次";
                break;
            }
        }
        report.add("未屠宰黄牛无肉品批次", noMeatForAlive,
                noMeatForAlive ? "校验通过" : aliveDetail);

        // 11. 留种记录
        long breedingRecords = breedingRecordRepository.count();
        long breedingCattle = statusMap.getOrDefault(CattleStatus.RESERVED_FOR_BREEDING, 0L);
        report.add("留种记录数量", breedingRecords == breedingCattle && breedingRecords > 0,
                "留种记录 " + breedingRecords + " 条，留种状态黄牛 " + breedingCattle + " 头（设计值 5/5）");

        // 12. 场景覆盖
        long overdue = 0;
        long near = 0;
        long normalTransit = 0;
        long servedWithin = 0;
        for (DeliveryRecord delivery : deliveryRecordRepository.findAll()) {
            FreshnessService.FreshnessView view = freshnessService.evaluateDelivery(delivery);
            if (delivery.getStatus() == MeatStatus.SERVED) {
                if (view.level() == FreshnessLevel.NORMAL) {
                    servedWithin++;
                }
            } else if (view.level() == FreshnessLevel.NEAR_LIMIT) {
                near++;
            } else if (view.level() == FreshnessLevel.AT_LIMIT || view.level() == FreshnessLevel.OVERDUE) {
                overdue++;
            } else if (view.level() == FreshnessLevel.NORMAL && delivery.getStatus() == MeatStatus.DISPATCHED) {
                normalTransit++;
            }
        }
        report.add("场景：已超出时效目标", overdue > 0, "超出时效的肉品 " + overdue + " 批");
        report.add("场景：临近时效上限（剩余 < 60 分钟）", near > 0, "临近时效的肉品 " + near + " 批");
        report.add("场景：正常时效内配送中", normalTransit > 0, "正常配送中 " + normalTransit + " 批");
        report.add("场景：正常完成配送及消费", servedWithin > 0, "在时效内上桌 " + servedWithin + " 批");
        long planned = slaughterRecordRepository.countByStatus(SlaughterStatus.PLANNED);
        report.add("场景：等待宰前检查的待宰黄牛", planned > 0, "待宰前检查的屠宰计划 " + planned + " 单");
        report.add("场景：隔离观察黄牛",
                statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L) > 0,
                "隔离观察 " + statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L) + " 头");
        report.add("场景：已转入留种管理", breedingCattle > 0, "留种繁育 " + breedingCattle + " 头");

        // 13. 非负数值
        boolean nonNegative = true;
        StringBuilder negativeDetail = new StringBuilder();
        for (Cattle cattle : cattleList) {
            if (cattle.getArrivalWeight().compareTo(BigDecimal.ZERO) <= 0
                    || cattle.getCurrentWeight().compareTo(BigDecimal.ZERO) <= 0
                    || cattle.getPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
                nonNegative = false;
                negativeDetail.append(cattle.getCattleNo()).append("；");
            }
        }
        for (HoldingRecord record : holdingRecordRepository.findAll()) {
            if (record.getFeedCost().compareTo(BigDecimal.ZERO) < 0
                    || record.getCareCost().compareTo(BigDecimal.ZERO) < 0
                    || record.getOtherCost().compareTo(BigDecimal.ZERO) < 0) {
                nonNegative = false;
                negativeDetail.append("蓄养记录 ").append(record.getId()).append("；");
            }
        }
        report.add("重量与金额无负值", nonNegative,
                nonNegative ? "校验通过" : negativeDetail.toString());

        // 14. 肉品批次总量范围
        long meatCount = meatBatchRepository.count();
        report.add("肉品批次数量在设计区间 125—200", meatCount >= 125 && meatCount <= 200,
                "实际 " + meatCount + " 批");

        return report;
    }
}
