package com.chmsts.service;

import com.chmsts.dto.DashboardStats;
import com.chmsts.dto.NamedValue;
import com.chmsts.dto.TodoItem;
import com.chmsts.dto.TrendSeries;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Pen;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.FreshnessLevel;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 经营总览统计。所有指标均由数据库真实记录聚合，页面不硬编码任何数值。
 */
@Service
public class DashboardService {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MM-dd");

    private final CattleRepository cattleRepository;
    private final PenRepository penRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final FreshnessService freshnessService;

    public DashboardService(CattleRepository cattleRepository,
                            PenRepository penRepository,
                            HoldingRecordRepository holdingRecordRepository,
                            SlaughterRecordRepository slaughterRecordRepository,
                            MeatBatchRepository meatBatchRepository,
                            DeliveryRecordRepository deliveryRecordRepository,
                            FreshnessService freshnessService) {
        this.cattleRepository = cattleRepository;
        this.penRepository = penRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.freshnessService = freshnessService;
    }

    @Transactional(readOnly = true)
    public DashboardStats build() {
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        DashboardStats stats = new DashboardStats();

        // ---------- 状态计数 ----------
        Map<CattleStatus, Long> statusMap = new EnumMap<>(CattleStatus.class);
        for (Object[] row : cattleRepository.countGroupByStatus()) {
            statusMap.put((CattleStatus) row[0], ((Number) row[1]).longValue());
        }
        long total = cattleRepository.count();
        stats.setTotalCattle(total);
        stats.setHoldingCount(statusMap.getOrDefault(CattleStatus.HOLDING, 0L));
        stats.setQuarantinedCount(statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L));
        stats.setBreedingCount(statusMap.getOrDefault(CattleStatus.RESERVED_FOR_BREEDING, 0L));
        stats.setPendingSlaughterCount(statusMap.getOrDefault(CattleStatus.PENDING_SLAUGHTER, 0L));
        stats.setSlaughteredCount(statusMap.getOrDefault(CattleStatus.SLAUGHTERED, 0L));

        // ---------- 今日 / 时效 ----------
        stats.setTodayArrivalCount(cattleRepository.countArrivalsBetween(dayStart, dayEnd));
        stats.setTodaySlaughterCount(slaughterRecordRepository.countCompletedBetween(dayStart, dayEnd));
        stats.setPendingDeliveryCount(meatBatchRepository.countByStatus(MeatStatus.SPLIT));

        long near = 0;
        long overdue = 0;
        for (DeliveryRecord delivery : deliveryRecordRepository.findAll()) {
            if (delivery.getStatus() == MeatStatus.SERVED) {
                continue;
            }
            FreshnessService.FreshnessView view = freshnessService.evaluateDelivery(delivery);
            if (view.level() == FreshnessLevel.NEAR_LIMIT) {
                near++;
            } else if (view.level() == FreshnessLevel.AT_LIMIT || view.level() == FreshnessLevel.OVERDUE) {
                overdue++;
            }
        }
        stats.setNearLimitCount(near);
        stats.setOverdueCount(overdue);

        // ---------- 栏舍 ----------
        List<Pen> pens = penRepository.findAllByOrderByPenNoAsc();
        long capacity = pens.stream().mapToLong(p -> p.getCapacity() == null ? 0 : p.getCapacity()).sum();
        long occupancy = penRepository.countOccupancyPerPen().stream()
                .mapToLong(r -> ((Number) r[1]).longValue()).sum();
        stats.setPenCount(pens.size());
        stats.setPenCapacity(capacity);
        stats.setPenOccupancy(occupancy);

        // ---------- 金额 / 重量 ----------
        BigDecimal totalCost = holdingRecordRepository.sumTotalCost();
        stats.setTotalHoldingCost(totalCost == null ? BigDecimal.ZERO : totalCost);
        BigDecimal purchase = cattleRepository.sumPurchasePrice();
        stats.setTotalPurchaseAmount(purchase == null ? BigDecimal.ZERO : purchase);
        BigDecimal meatWeight = meatBatchRepository.sumAllWeight();
        stats.setTotalMeatWeight(meatWeight == null ? BigDecimal.ZERO : meatWeight);
        BigDecimal todayCost = holdingRecordRepository.sumCostGroupByDate().stream()
                .filter(r -> today.equals(r[0]))
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.setTodayHoldingCost(todayCost.longValue());

        // ---------- 平均蓄养天数 ----------
        List<Cattle> aliveCattle = new ArrayList<>();
        for (CattleStatus status : CattleStatus.values()) {
            if (status.isAlive()) {
                aliveCattle.addAll(cattleRepository.findByStatusOrderByArrivalTimeAsc(status));
            }
        }
        double avgDays = aliveCattle.stream()
                .filter(c -> c.getArrivalTime() != null)
                .mapToLong(c -> Math.max(0, Duration.between(c.getArrivalTime(), LocalDateTime.now()).toDays()))
                .average()
                .orElse(0);
        stats.setAvgHoldingDays(Math.round(avgDays * 10) / 10.0);

        // ---------- 图表 ----------
        for (CattleStatus status : CattleStatus.values()) {
            stats.getStatusDistribution().add(new NamedValue(status.getLabel(),
                    statusMap.getOrDefault(status, 0L)));
        }
        for (Object[] row : cattleRepository.countGroupByOriginProvince()) {
            stats.getOriginDistribution().add(new NamedValue((String) row[0], ((Number) row[1]).doubleValue()));
        }
        for (Object[] row : meatBatchRepository.countGroupByMerchant()) {
            stats.getDestinationDistribution().add(new NamedValue((String) row[0], ((Number) row[1]).doubleValue()));
        }
        for (Object[] row : meatBatchRepository.countGroupByCut()) {
            stats.getCutDistribution().add(new NamedValue(
                    ((com.chmsts.enums.MeatCut) row[0]).getLabel(), ((Number) row[1]).doubleValue()));
        }

        TrendSeries trend = new TrendSeries();
        trend.setSeriesAName("入场数量");
        trend.setSeriesBName("屠宰数量");
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            trend.getCategories().add(date.format(DAY_FMT));
            LocalDateTime from = date.atStartOfDay();
            LocalDateTime to = date.plusDays(1).atStartOfDay();
            trend.getSeriesA().add((double) cattleRepository.countArrivalsBetween(from, to));
            trend.getSeriesB().add((double) slaughterRecordRepository.countCompletedBetween(from, to));
        }
        stats.setWeeklyTrend(trend);

        Map<LocalDate, BigDecimal> costByDate = new HashMap<>();
        for (Object[] row : holdingRecordRepository.sumCostGroupByDate()) {
            costByDate.put((LocalDate) row[0], (BigDecimal) row[1]);
        }
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            BigDecimal value = costByDate.getOrDefault(date, BigDecimal.ZERO);
            stats.getCostTrend().add(new NamedValue(date.format(DAY_FMT),
                    value.setScale(2, RoundingMode.HALF_UP).doubleValue()));
        }

        // ---------- 待办与预警 ----------
        buildTodos(stats, statusMap, near, overdue);
        return stats;
    }

    private void buildTodos(DashboardStats stats, Map<CattleStatus, Long> statusMap, long near, long overdue) {
        long pendingSlaughter = statusMap.getOrDefault(CattleStatus.PENDING_SLAUGHTER, 0L);
        if (pendingSlaughter > 0) {
            stats.getTodos().add(new TodoItem("INFO", "待屠宰黄牛 " + pendingSlaughter + " 头",
                    "已标记为待屠宰但尚未创建屠宰计划", "/slaughter/plans", "安排屠宰"));
        }

        List<com.chmsts.entity.SlaughterRecord> pendingRecords = slaughterRecordRepository
                .findByStatusOrderByPlanTimeAsc(SlaughterStatus.PLANNED);
        if (!pendingRecords.isEmpty()) {
            stats.getTodos().add(new TodoItem("WARNING", "待宰前检查 " + pendingRecords.size() + " 单",
                    "屠宰计划已创建，尚未登记宰前检查结果", "/slaughter", "去处理"));
        }
        long passed = slaughterRecordRepository.countByStatus(SlaughterStatus.ANTE_MORTEM_PASSED);
        if (passed > 0) {
            stats.getTodos().add(new TodoItem("DANGER", "宰前检查合格待屠宰 " + passed + " 单",
                    "检查已通过，等待登记屠宰完成", "/slaughter", "登记屠宰"));
        }

        long unsplit = 0;
        for (com.chmsts.entity.SlaughterRecord record : slaughterRecordRepository
                .findAllByOrderByPlanTimeDescIdDesc()) {
            if (record.getStatus() == SlaughterStatus.COMPLETED) {
                BigDecimal used = meatBatchRepository.sumWeightBySlaughter(record.getId());
                BigDecimal remaining = record.getCarcassWeight() == null ? BigDecimal.ZERO
                        : record.getCarcassWeight().subtract(used == null ? BigDecimal.ZERO : used);
                if (remaining.compareTo(new BigDecimal("0.10")) > 0) {
                    unsplit++;
                }
            }
        }
        if (unsplit > 0) {
            stats.getTodos().add(new TodoItem("INFO", "可继续分割的胴体 " + unsplit + " 头",
                    "已屠宰黄牛仍有剩余胴体重量未分割", "/meat", "登记分割"));
        }

        List<MeatBatch> pendingOutbound = meatBatchRepository.findByStatusOrderBySplitTimeDesc(MeatStatus.SPLIT);
        if (!pendingOutbound.isEmpty()) {
            stats.getTodos().add(new TodoItem("WARNING", "待出库肉品 " + pendingOutbound.size() + " 批",
                    "已分割但尚未发货配送", "/delivery", "安排配送"));
        }
        long inTransit = meatBatchRepository.countByStatus(MeatStatus.DISPATCHED);
        if (inTransit > 0) {
            stats.getTodos().add(new TodoItem("INFO", "配送中肉品 " + inTransit + " 批",
                    "等待商户签收", "/delivery", "登记签收"));
        }

        long quarantined = statusMap.getOrDefault(CattleStatus.QUARANTINED, 0L);
        if (quarantined > 0) {
            stats.getAlerts().add(new TodoItem("WARNING", "隔离观察 " + quarantined + " 头",
                    "隔离中的黄牛需持续观察，禁止直接屠宰", "/holding/quarantine", "查看隔离"));
        }
        if (near > 0) {
            stats.getAlerts().add(new TodoItem("WARNING", "临近时效上限 " + near + " 批",
                    "屠宰至消费已进入 180—240 分钟区间", "/delivery?filter=near", "查看"));
        }
        if (overdue > 0) {
            stats.getAlerts().add(new TodoItem("DANGER", "超出时效目标 " + overdue + " 批",
                    "屠宰至消费已超过配置的时效目标", "/delivery?filter=overdue", "查看"));
        }
        if (stats.getPenCapacity() > 0 && stats.getPenOccupancy() >= stats.getPenCapacity()) {
            stats.getAlerts().add(new TodoItem("DANGER", "栏舍已满",
                    "当前在栏 " + stats.getPenOccupancy() + " 头，已达总容量上限", "/holding", "查看栏舍"));
        }
        if (stats.getTodos().isEmpty() && stats.getAlerts().isEmpty()) {
            stats.getTodos().add(new TodoItem("INFO", "暂无待办", "当前业务均已处理完毕", "/", "刷新"));
        }
    }
}
