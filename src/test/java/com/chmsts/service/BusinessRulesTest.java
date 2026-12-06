package com.chmsts.service;

import com.chmsts.dto.SlaughterCompleteForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.Pen;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.FreshnessLevel;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.PenStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.dto.MeatSplitForm;
import com.chmsts.dto.MeatSplitRow;
import com.chmsts.dto.HoldingRecordForm;
import com.chmsts.enums.MeatCut;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 业务规则测试：状态机、栏舍容量、屠宰约束、分割重量、配送时间链、鲜度分档、溯源。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chmsts-rules-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "chmsts.demo.enabled=false",
        "chmsts.demo.export-dir=target/test-output/synthetic",
        "chmsts.demo.report-dir=target/test-output/reports"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BusinessRulesTest {

    @Autowired private DemoDataService demoDataService;
    @Autowired private CattleStatusService cattleStatusService;
    @Autowired private CattleRepository cattleRepository;
    @Autowired private PenService penService;
    @Autowired private PenRepository penRepository;
    @Autowired private HoldingService holdingService;
    @Autowired private HoldingRecordRepository holdingRecordRepository;
    @Autowired private SlaughterService slaughterService;
    @Autowired private SlaughterRecordRepository slaughterRecordRepository;
    @Autowired private MeatService meatService;
    @Autowired private MeatBatchRepository meatBatchRepository;
    @Autowired private DeliveryService deliveryService;
    @Autowired private FreshnessService freshnessService;
    @Autowired private TraceService traceService;
    @Autowired private CattleService cattleService;

    @BeforeAll
    void buildDataset() {
        demoDataService.regenerate(42, 100, false);
    }

    // ------------------------------------------------------------ 状态机

    @Test
    @DisplayName("合法状态转换链：在栏→隔离→在栏→留种→在栏→待宰→在栏")
    void legalTransitionChain() {
        Cattle cattle = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.HOLDING).get(0);
        long before = cattleStatusService.logsOf(cattle.getId()).size();

        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.QUARANTINED, "测试：应激观察", "测试");
        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.HOLDING, "测试：恢复", "测试");
        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.RESERVED_FOR_BREEDING, "测试：留种", "测试");
        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.HOLDING, "测试：取消留种", "测试");
        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.PENDING_SLAUGHTER, "测试：待宰", "测试");
        cattleStatusService.changeStatus(cattle.getId(), CattleStatus.HOLDING, "测试：撤回", "测试");

        Cattle after = cattleRepository.findById(cattle.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(CattleStatus.HOLDING);
        assertThat(cattleStatusService.logsOf(cattle.getId())).hasSize((int) before + 6);
    }

    @Test
    @DisplayName("非法状态转换被拒绝：隔离观察 → 待屠宰")
    void illegalTransitionRejected() {
        Cattle cattle = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.QUARANTINED).get(0);
        assertThatThrownBy(() -> cattleStatusService
                .changeStatus(cattle.getId(), CattleStatus.PENDING_SLAUGHTER, "测试：非法", "测试"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("非法状态转换");
        Cattle after = cattleRepository.findById(cattle.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(CattleStatus.QUARANTINED);
    }

    @Test
    @DisplayName("已屠宰黄牛不能复活，也不能新增饲喂记录")
    void slaughteredCattleIsTerminal() {
        Cattle dead = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.SLAUGHTERED).get(0);
        assertThatThrownBy(() -> cattleStatusService
                .changeStatus(dead.getId(), CattleStatus.HOLDING, "测试：复活", "测试"))
                .isInstanceOf(BusinessException.class);

        HoldingRecordForm form = new HoldingRecordForm();
        form.setCattleId(dead.getId());
        form.setRecordDate(LocalDate.now());
        form.setFeedCost(new BigDecimal("10.00"));
        form.setCareCost(new BigDecimal("5.00"));
        form.setOtherCost(BigDecimal.ZERO);
        assertThatThrownBy(() -> holdingService.addFeeding(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已屠宰");
    }

    // ------------------------------------------------------------ 栏舍

    @Test
    @DisplayName("栏舍容量超限被拒绝")
    void penCapacityEnforced() {
        Pen pen = penRepository.findByPenNo("PEN-01").orElseThrow();
        long occupancy = penRepository.countOccupancy(pen.getId());
        assertThat(occupancy).isLessThanOrEqualTo(pen.getCapacity());

        // 新建一个容量为 1 的栏舍，塞入一头牛后再分配第二头
        Pen small = new Pen();
        small.setPenNo("TEST-CAP-1");
        small.setName("测试容量栏");
        small.setCapacity(1);
        small.setStatus(PenStatus.ENABLED);
        penRepository.save(small);

        Cattle first = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.HOLDING).get(0);
        penService.assignPen(first.getId(), small.getId(), "测试");
        Cattle second = cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.HOLDING).stream()
                .filter(c -> !c.getId().equals(first.getId())).findFirst().orElseThrow();

        assertThatThrownBy(() -> penService.assignPen(second.getId(), small.getId(), "测试"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已满");
    }

    // ------------------------------------------------------------ 屠宰

    @Test
    @DisplayName("已完成的屠宰记录禁止重复屠宰")
    void duplicateSlaughterRejected() {
        SlaughterRecord record = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.COMPLETED).get(0);
        SlaughterCompleteForm form = new SlaughterCompleteForm();
        form.setRecordId(record.getId());
        form.setSlaughterTime(LocalDateTime.now());
        form.setCarcassWeight(new BigDecimal("150.00"));
        assertThatThrownBy(() -> slaughterService.complete(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已完成");
    }

    @Test
    @DisplayName("未做宰前检查不允许确认屠宰完成")
    void slaughterRequiresAnteMortem() {
        SlaughterRecord planned = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.PLANNED).stream().findFirst().orElse(null);
        if (planned == null) {
            return; // 数据集无计划单时跳过（正常数据集必然存在 4 单）
        }
        SlaughterCompleteForm form = new SlaughterCompleteForm();
        form.setRecordId(planned.getId());
        form.setSlaughterTime(LocalDateTime.now());
        form.setCarcassWeight(new BigDecimal("150.00"));
        assertThatThrownBy(() -> slaughterService.complete(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("宰前检查");
    }

    // ------------------------------------------------------------ 分割

    @Test
    @DisplayName("宰前检查时间规则：未来时间被拒绝，过去/现在可登记（与计划时间先后无关）")
    void anteMortemTimeRules() {
        List<SlaughterRecord> planned = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.PLANNED);
        if (planned.size() < 2) {
            return;
        }

        // 1) 未来时间不是"已完成的检查"，必须拒绝
        com.chmsts.dto.AnteMortemForm future = new com.chmsts.dto.AnteMortemForm();
        future.setRecordId(planned.get(0).getId());
        future.setResult("合格");
        future.setInspector("屠宰检验员");
        future.setAnteMortemTime(LocalDateTime.now().plusHours(2));
        assertThatThrownBy(() -> slaughterService.recordAnteMortem(future))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能晚于当前时间");

        // 2) 计划时间在未来，也允许按实际发生时刻登记（不再强制 >= 计划时间）
        SlaughterRecord target = planned.get(1);
        com.chmsts.dto.AnteMortemForm nowForm = new com.chmsts.dto.AnteMortemForm();
        nowForm.setRecordId(target.getId());
        nowForm.setResult("宰前健康检查合格，准予屠宰");
        nowForm.setInspector("屠宰检验员");
        nowForm.setAnteMortemTime(LocalDateTime.now().minusMinutes(2));

        SlaughterRecord saved = slaughterService.recordAnteMortem(nowForm);
        assertThat(saved.getStatus()).isEqualTo(SlaughterStatus.ANTE_MORTEM_PASSED);
        assertThat(saved.getAnteMortemTime()).isNotNull();
    }

    @Test
    @DisplayName("分割重量合计不得超过胴体重量")
    void splitWeightCannotExceedCarcass() {
        SlaughterRecord record = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.COMPLETED).get(0);
        BigDecimal remaining = meatService.remainingWeight(record);

        MeatSplitForm form = new MeatSplitForm();
        form.setSlaughterRecordId(record.getId());
        List<MeatSplitRow> rows = new ArrayList<>();
        MeatSplitRow row = new MeatSplitRow(MeatCut.DIAOLONG);
        row.setWeightKg(remaining.add(new BigDecimal("10.00")));
        rows.add(row);
        form.setRows(rows);

        assertThatThrownBy(() -> meatService.split(form))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("超过可分割重量");
    }

    @Test
    @DisplayName("正常分割后累计重量不超过胴体重量")
    void splitAccumulatesWithinCarcass() {
        SlaughterRecord record = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.COMPLETED).stream()
                .filter(r -> meatService.remainingWeight(r).compareTo(new BigDecimal("5.00")) > 0)
                .findFirst().orElse(null);
        if (record == null) {
            return;
        }
        BigDecimal remaining = meatService.remainingWeight(record);
        BigDecimal weight = remaining.min(new BigDecimal("2.00"));

        MeatSplitForm form = new MeatSplitForm();
        form.setSlaughterRecordId(record.getId());
        List<MeatSplitRow> rows = new ArrayList<>();
        MeatSplitRow row = new MeatSplitRow(MeatCut.OTHER);
        row.setWeightKg(weight);
        rows.add(row);
        form.setRows(rows);

        int created = meatService.split(form).size();
        assertThat(created).isEqualTo(1);
        BigDecimal sum = meatBatchRepository.sumWeightBySlaughter(record.getId());
        assertThat(sum).isLessThanOrEqualTo(record.getCarcassWeight());
    }

    // ------------------------------------------------------------ 配送与鲜度

    @Test
    @DisplayName("配送时间早于分割时间被拒绝")
    void dispatchBeforeSplitRejected() {
        var batch = meatBatchRepository.findByStatusOrderBySplitTimeDesc(MeatStatus.SPLIT).stream()
                .filter(b -> b.getMerchant() != null).findFirst().orElse(null);
        if (batch == null) {
            return;
        }
        LocalDateTime tooEarly = batch.getSplitTime().minusHours(1);
        assertThatThrownBy(() -> deliveryService.dispatch(batch.getId(), null, tooEarly, "测试"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能早于分割时间");
    }

    @Test
    @DisplayName("鲜度时效分档：179/180/239/240/241 分钟")
    void freshnessLevelBuckets() {
        assertThat(FreshnessLevel.of(179, 240, 180)).isEqualTo(FreshnessLevel.NORMAL);
        assertThat(FreshnessLevel.of(180, 240, 180)).isEqualTo(FreshnessLevel.NEAR_LIMIT);
        assertThat(FreshnessLevel.of(239, 240, 180)).isEqualTo(FreshnessLevel.NEAR_LIMIT);
        assertThat(FreshnessLevel.of(240, 240, 180)).isEqualTo(FreshnessLevel.AT_LIMIT);
        assertThat(FreshnessLevel.of(241, 240, 180)).isEqualTo(FreshnessLevel.OVERDUE);
    }

    @Test
    @DisplayName("未上桌时不得用签收时间冒充上桌时间")
    void servedTimeMustNotFallBackToSigned() {
        var delivery = deliveryService.findAll().stream()
                .filter(d -> d.getSignedTime() != null && d.getServedTime() == null)
                .findFirst().orElse(null);
        if (delivery == null) {
            return;
        }
        FreshnessService.FreshnessView view = freshnessService.evaluateDelivery(delivery);
        assertThat(view.toServedMinutes()).isNull();
        assertThat(view.toSignedMinutes()).isNotNull();
    }

    @Test
    @DisplayName("配送时间链：签收早于配送被拒绝")
    void signBeforeDispatchRejected() {
        var delivery = deliveryService.findByStatus(MeatStatus.DISPATCHED).stream().findFirst().orElse(null);
        if (delivery == null) {
            return;
        }
        assertThatThrownBy(() -> deliveryService.sign(delivery.getId(),
                delivery.getDispatchTime().minusMinutes(5), "测试"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能早于配送时间");
    }

    // ------------------------------------------------------------ 溯源

    @Test
    @DisplayName("按肉品批次编号可反查来源黄牛")
    void traceByMeatBatch() {
        var batch = meatBatchRepository.findAll().stream().findFirst().orElseThrow();
        var result = traceService.trace(batch.getBatchNo());
        assertThat(result).isPresent();
        assertThat(result.get().getCattle().getId()).isEqualTo(batch.getCattle().getId());
        assertThat(result.get().getMeatBatches()).isNotEmpty();
    }

    @Test
    @DisplayName("按耳标编号可反查来源黄牛")
    void traceByEarTag() {
        Cattle cattle = cattleRepository.findAll().get(0);
        var result = traceService.trace(cattle.getEarTag());
        assertThat(result).isPresent();
        assertThat(result.get().getCattle().getId()).isEqualTo(cattle.getId());
    }

    @Test
    @DisplayName("业务时间轴默认最新在前，可切换为最早在前")
    void timelineOrdering() {
        Cattle cattle = cattleRepository.findAll().get(0);

        List<com.chmsts.dto.TimelineItem> desc = cattleService.timeline(cattle.getId());
        List<com.chmsts.dto.TimelineItem> asc = cattleService.timeline(cattle.getId(), true);

        assertThat(desc).isNotEmpty();
        assertThat(desc).hasSameSizeAs(asc);

        List<LocalDateTime> descTimes = desc.stream()
                .map(com.chmsts.dto.TimelineItem::getTime)
                .filter(java.util.Objects::nonNull)
                .toList();
        List<LocalDateTime> ascTimes = asc.stream()
                .map(com.chmsts.dto.TimelineItem::getTime)
                .filter(java.util.Objects::nonNull)
                .toList();

        // 默认顺序：时间单调不增（最新在前）
        assertThat(descTimes).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        // 切换顺序：时间单调不减（最早在前）
        assertThat(ascTimes).isSortedAccordingTo(java.util.Comparator.naturalOrder());
        // 两个方向是同一批数据的正反排列
        assertThat(descTimes.get(0)).isEqualTo(ascTimes.get(ascTimes.size() - 1));
        assertThat(descTimes.get(descTimes.size() - 1)).isEqualTo(ascTimes.get(0));
    }

    @Test
    @DisplayName("状态变更全部留痕，且记录数不少于黄牛数")
    void statusLogsAreComplete() {
        long logs = cattleRepository.findAll().stream()
                .mapToLong(c -> cattleStatusService.logsOf(c.getId()).size())
                .sum();
        assertThat(logs).isGreaterThanOrEqualTo(cattleRepository.count());
    }

    @Test
    @DisplayName("蓄养成本为真实记录累计，不出现负值")
    void holdingCostIsNonNegative() {
        Cattle cattle = cattleRepository.findAll().get(0);
        BigDecimal cost = holdingService.totalCost(cattle.getId());
        assertThat(cost).isNotNull();
        assertThat(cost).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(holdingService.holdingDays(cattle)).isGreaterThanOrEqualTo(0);
    }

    private List<HoldingRecord> recordsOf(Cattle cattle) {
        return holdingRecordRepository.findByCattleIdOrderByRecordDateDescIdDesc(cattle.getId());
    }
}
