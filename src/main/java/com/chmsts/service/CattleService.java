package com.chmsts.service;

import com.chmsts.dto.CattleFilter;
import com.chmsts.dto.CattleForm;
import com.chmsts.dto.TimelineItem;
import com.chmsts.entity.BreedingRecord;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.CattleStatusLog;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.HealthRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Pen;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.Supplier;
import com.chmsts.entity.TransportBatch;
import com.chmsts.entity.WeightRecord;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.enums.WeightSource;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.WeightRecordRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 黄牛档案：入场登记、查询、编辑、详情时间轴。
 *
 * <p>不提供物理删除接口 —— 黄牛一旦入场即产生后续业务记录，按任务书要求不得直接删除。</p>
 */
@Service
public class CattleService {

    /** Demo 模拟采购单价（元/kg），仅用于留空时自动估价 */
    public static final BigDecimal DEMO_UNIT_PRICE = new BigDecimal("38.00");

    private final CattleRepository cattleRepository;
    private final SupplierRepository supplierRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final PenService penService;
    private final CodeService codeService;
    private final CattleStatusService cattleStatusService;
    private final WeightRecordRepository weightRecordRepository;
    private final CattleStatusLogRepository statusLogRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;

    public CattleService(CattleRepository cattleRepository,
                         SupplierRepository supplierRepository,
                         TransportBatchRepository transportBatchRepository,
                         PenService penService,
                         CodeService codeService,
                         CattleStatusService cattleStatusService,
                         WeightRecordRepository weightRecordRepository,
                         CattleStatusLogRepository statusLogRepository,
                         HoldingRecordRepository holdingRecordRepository,
                         HealthRecordRepository healthRecordRepository,
                         BreedingRecordRepository breedingRecordRepository,
                         SlaughterRecordRepository slaughterRecordRepository,
                         MeatBatchRepository meatBatchRepository,
                         DeliveryRecordRepository deliveryRecordRepository) {
        this.cattleRepository = cattleRepository;
        this.supplierRepository = supplierRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.penService = penService;
        this.codeService = codeService;
        this.cattleStatusService = cattleStatusService;
        this.weightRecordRepository = weightRecordRepository;
        this.statusLogRepository = statusLogRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
    }

    // ------------------------------------------------------------------ 查询

    @Transactional(readOnly = true)
    public Cattle require(Long id) {
        return cattleRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("黄牛", id));
    }

    @Transactional(readOnly = true)
    public Cattle requireByNo(String cattleNo) {
        return cattleRepository.findByCattleNo(cattleNo)
                .orElseThrow(() -> new ResourceNotFoundException("未找到编号为 " + cattleNo + " 的黄牛"));
    }

    @Transactional(readOnly = true)
    public Page<Cattle> search(CattleFilter filter, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 5), 100);
        return cattleRepository.findAll(buildSpecification(filter),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "cattleNo")));
    }

    @Transactional(readOnly = true)
    public List<Cattle> findByStatus(CattleStatus status) {
        return cattleRepository.findByStatusOrderByArrivalTimeAsc(status);
    }

    @Transactional(readOnly = true)
    public List<Cattle> findAllAlive() {
        List<Cattle> result = new ArrayList<>();
        for (CattleStatus status : CattleStatus.values()) {
            if (status.isAlive()) {
                result.addAll(cattleRepository.findByStatusOrderByArrivalTimeAsc(status));
            }
        }
        result.sort(Comparator.comparing(Cattle::getCattleNo));
        return result;
    }

    @Transactional(readOnly = true)
    public List<Cattle> findInPen(Long penId) {
        return cattleRepository.findByPenIdAndStatusNotOrderByCattleNoAsc(penId, CattleStatus.SLAUGHTERED);
    }

    @Transactional(readOnly = true)
    public List<Cattle> findByTransportBatch(Long batchId) {
        return cattleRepository.findByTransportBatchIdOrderByCattleNoAsc(batchId);
    }

    private Specification<Cattle> buildSpecification(CattleFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter != null) {
                if (hasText(filter.getKeyword())) {
                    String like = "%" + filter.getKeyword().trim() + "%";
                    predicates.add(cb.or(
                            cb.like(root.get("cattleNo"), like),
                            cb.like(root.get("earTag"), like),
                            cb.like(root.get("breed"), like)));
                }
                if (hasText(filter.getOriginProvince())) {
                    predicates.add(cb.equal(root.get("originProvince"), filter.getOriginProvince()));
                }
                if (hasText(filter.getBreed())) {
                    predicates.add(cb.equal(root.get("breed"), filter.getBreed()));
                }
                if (filter.getStatus() != null) {
                    predicates.add(cb.equal(root.get("status"), filter.getStatus()));
                }
                if (filter.getPenId() != null) {
                    predicates.add(cb.equal(root.get("pen").get("id"), filter.getPenId()));
                }
                if (filter.getTransportBatchId() != null) {
                    predicates.add(cb.equal(root.get("transportBatch").get("id"), filter.getTransportBatchId()));
                }
                if (filter.getArrivalFrom() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("arrivalTime"),
                            filter.getArrivalFrom().atStartOfDay()));
                }
                if (filter.getArrivalTo() != null) {
                    predicates.add(cb.lessThan(root.get("arrivalTime"),
                            filter.getArrivalTo().plusDays(1).atStartOfDay()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // ------------------------------------------------------------------ 登记

    @Transactional
    public Cattle create(CattleForm form) {
        Supplier supplier = supplierRepository.findById(form.getSupplierId())
                .orElseThrow(() -> ResourceNotFoundException.of("供应商", form.getSupplierId()));
        TransportBatch batch = transportBatchRepository.findById(form.getTransportBatchId())
                .orElseThrow(() -> ResourceNotFoundException.of("调运批次", form.getTransportBatchId()));
        if (!batch.getSupplier().getId().equals(supplier.getId())) {
            throw new BusinessException("所选调运批次不属于该供应商");
        }
        if (form.getEarTag() != null && cattleRepository.existsByEarTag(form.getEarTag().trim())) {
            throw new BusinessException("耳标编号已存在：" + form.getEarTag());
        }
        if (form.getArrivalTime() != null && form.getArrivalTime().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("入场时间不能晚于当前时间");
        }
        if (form.getArrivalTime() != null && batch.getArriveTime() != null
                && form.getArrivalTime().isBefore(batch.getArriveTime())) {
            throw new BusinessException("入场时间不能早于调运批次到场时间（"
                    + batch.getArriveTime() + "）");
        }

        Cattle cattle = new Cattle();
        cattle.setCattleNo(codeService.nextCattleNo());
        cattle.setEarTag(form.getEarTag().trim());
        cattle.setBreed(form.getBreed().trim());
        cattle.setOriginProvince(form.getOriginProvince().trim());
        cattle.setOriginCity(form.getOriginCity().trim());
        cattle.setSupplier(supplier);
        cattle.setTransportBatch(batch);
        cattle.setSex(form.getSex());
        cattle.setAgeMonths(form.getAgeMonths());
        cattle.setArrivalWeight(form.getArrivalWeight());
        cattle.setCurrentWeight(form.getArrivalWeight());
        BigDecimal price = form.getPurchasePrice() != null
                ? form.getPurchasePrice()
                : form.getArrivalWeight().multiply(DEMO_UNIT_PRICE).setScale(2, RoundingMode.HALF_UP);
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("采购金额不能为负数");
        }
        cattle.setPurchasePrice(price);
        cattle.setArrivalTime(form.getArrivalTime());
        cattle.setQuarantineNo(form.getQuarantineNo().trim());
        cattle.setRemarks(form.getRemarks());
        cattle.setStatus(CattleStatus.HOLDING);

        if (form.getPenId() != null) {
            Pen pen = penService.requirePen(form.getPenId());
            penService.ensureCapacity(pen, null);
            cattle.setPen(pen);
        }
        cattle.setStatus(form.getIntendedUse().targetStatus());
        cattle.setIntendedUse(form.getIntendedUse());

        Cattle saved = cattleRepository.save(cattle);

        // 初始状态留痕
        CattleStatusLog log = new CattleStatusLog();
        log.setCattle(saved);
        log.setFromStatus(null);
        log.setToStatus(saved.getStatus());
        log.setChangeTime(saved.getArrivalTime() == null ? LocalDateTime.now() : saved.getArrivalTime());
        log.setReason("入场登记");
        log.setOperator("经营者");
        statusLogRepository.save(log);

        // 入场称重记录
        WeightRecord weight = new WeightRecord();
        weight.setCattle(saved);
        weight.setRecordTime(saved.getArrivalTime());
        weight.setWeightKg(saved.getArrivalWeight());
        weight.setSource(WeightSource.INTAKE);
        weight.setNote("入场称重");
        weightRecordRepository.save(weight);

        return saved;
    }

    @Transactional
    public Cattle update(Long id, CattleForm form) {
        Cattle cattle = require(id);
        if (cattle.getStatus() == CattleStatus.SLAUGHTERED) {
            throw new BusinessException("已屠宰黄牛的档案不可再修改");
        }
        if (form.getEarTag() != null && !form.getEarTag().equals(cattle.getEarTag())) {
            if (cattleRepository.existsByEarTag(form.getEarTag().trim())) {
                throw new BusinessException("耳标编号已存在：" + form.getEarTag());
            }
            cattle.setEarTag(form.getEarTag().trim());
        }
        LocalDate firstRecord = holdingRecordRepository.findFirstRecordDate(id);
        if (firstRecord != null && form.getArrivalTime() != null
                && form.getArrivalTime().toLocalDate().isAfter(firstRecord)) {
            throw new BusinessException("入场时间不能晚于已有蓄养记录日期（" + firstRecord + "）");
        }
        if (form.getPenId() != null && (cattle.getPen() == null
                || !cattle.getPen().getId().equals(form.getPenId()))) {
            Pen target = penService.requirePen(form.getPenId());
            penService.ensureCapacity(target, cattle.getId());
            cattle.setPen(target);
        } else if (form.getPenId() == null) {
            cattle.setPen(null);
        }

        cattle.setBreed(form.getBreed().trim());
        cattle.setOriginProvince(form.getOriginProvince().trim());
        cattle.setOriginCity(form.getOriginCity().trim());
        cattle.setSex(form.getSex());
        cattle.setAgeMonths(form.getAgeMonths());
        if (form.getArrivalWeight() != null) {
            cattle.setArrivalWeight(form.getArrivalWeight());
        }
        if (form.getPurchasePrice() != null) {
            cattle.setPurchasePrice(form.getPurchasePrice());
        }
        if (form.getArrivalTime() != null) {
            cattle.setArrivalTime(form.getArrivalTime());
        }
        cattle.setQuarantineNo(form.getQuarantineNo().trim());
        cattle.setIntendedUse(form.getIntendedUse());
        cattle.setRemarks(form.getRemarks());
        return cattleRepository.save(cattle);
    }

    // ------------------------------------------------------------------ 汇总

    /** 蓄养汇总：蓄养天数 + 累计成本 */
    public record HoldingSummary(long days, BigDecimal totalCost, LocalDate firstRecordDate) {
    }

    @Transactional(readOnly = true)
    public HoldingSummary holdingSummary(Cattle cattle) {
        LocalDateTime end = LocalDateTime.now();
        SlaughterRecord slaughter = slaughterRecordRepository
                .findFirstByCattleIdAndStatusOrderByPlanTimeDesc(cattle.getId(), SlaughterStatus.COMPLETED)
                .orElse(null);
        if (slaughter != null && slaughter.getSlaughterTime() != null) {
            end = slaughter.getSlaughterTime();
        }
        long days = 0;
        if (cattle.getArrivalTime() != null) {
            days = Math.max(0, Duration.between(cattle.getArrivalTime(), end).toDays());
        }
        BigDecimal cost = holdingRecordRepository.sumTotalCostByCattle(cattle.getId());
        if (cost == null) {
            cost = BigDecimal.ZERO;
        }
        return new HoldingSummary(days, cost, holdingRecordRepository.findFirstRecordDate(cattle.getId()));
    }

    // ------------------------------------------------------------------ 时间轴

    /** 详情页时间轴：入场 → 蓄养 → 健康 → 体重 → 状态 → 留种 → 屠宰 → 肉品 → 配送（默认最新在前） */
    @Transactional(readOnly = true)
    public List<TimelineItem> timeline(Long cattleId) {
        return timeline(cattleId, false);
    }

    /**
     * 详情页时间轴。
     *
     * @param ascending {@code true} = 最早在前（按业务发生顺序阅读）；
     *                  {@code false} = 最新在前（默认，便于掌握最新动态）
     */
    @Transactional(readOnly = true)
    public List<TimelineItem> timeline(Long cattleId, boolean ascending) {
        Cattle cattle = require(cattleId);
        List<TimelineItem> items = new ArrayList<>();

        items.add(new TimelineItem(cattle.getArrivalTime(), "入场",
                "入场登记 " + cattle.getCattleNo(),
                String.format("%s %s · %s · 供应商：%s · 批次：%s · 入场体重 %s kg · 采购金额 %s 元",
                        nullSafe(cattle.getOriginProvince()), nullSafe(cattle.getOriginCity()),
                        nullSafe(cattle.getBreed()),
                        cattle.getSupplier() == null ? "—" : cattle.getSupplier().getName(),
                        cattle.getTransportBatch() == null ? "—" : cattle.getTransportBatch().getBatchNo(),
                        fmt(cattle.getArrivalWeight()), fmt(cattle.getPurchasePrice())),
                "primary"));

        Map<Long, DeliveryRecord> deliveryByBatch = new HashMap<>();
        for (MeatBatch batch : meatBatchRepository.findByCattleIdOrderBySplitTimeAsc(cattleId)) {
            deliveryRecordRepository.findFirstByMeatBatchId(batch.getId()).ifPresent(d -> deliveryByBatch.put(batch.getId(), d));
        }

        for (HoldingRecord r : holdingRecordRepository.findByCattleIdOrderByRecordDateDescIdDesc(cattleId)) {
            String penNo = r.getPen() == null ? "—" : r.getPen().getPenNo();
            items.add(new TimelineItem(r.getRecordDate().atTime(8, 0), "蓄养",
                    r.getRecordKind() == null ? "日常饲喂" : r.getRecordKind().getLabel(),
                    String.format("栏舍 %s · 饲料 %s %s kg · 饲料费 %s 元 · 看护费 %s 元 · 其他 %s 元%s",
                            penNo, nullSafe(r.getFeedType()), fmt(r.getFeedKg()),
                            fmt(r.getFeedCost()), fmt(r.getCareCost()), fmt(r.getOtherCost()),
                            r.getNote() == null || r.getNote().isBlank() ? "" : " · " + r.getNote()),
                    "success"));
        }

        for (HealthRecord r : healthRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattleId)) {
            items.add(new TimelineItem(r.getRecordTime(), "健康",
                    "健康观察 · " + (r.getRecordType() == null ? "例行观察" : r.getRecordType().getLabel()),
                    String.format("体温 %s · %s · 记录人 %s",
                            r.getTemperature() == null ? "—" : r.getTemperature() + "℃",
                            nullSafe(r.getConditionDesc()), nullSafe(r.getHandler())),
                    "warning"));
        }

        for (WeightRecord r : weightRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattleId)) {
            items.add(new TimelineItem(r.getRecordTime(), "体重",
                    "体重记录 · " + (r.getSource() == null ? "" : r.getSource().getLabel()),
                    fmt(r.getWeightKg()) + " kg" + (r.getNote() == null ? "" : " · " + r.getNote()),
                    "info"));
        }

        for (CattleStatusLog log : statusLogRepository.findByCattleIdOrderByChangeTimeAscIdAsc(cattleId)) {
            String from = log.getFromStatus() == null ? "—" : log.getFromStatus().getLabel();
            items.add(new TimelineItem(log.getChangeTime(), "状态",
                    "状态变更：" + from + " → " + log.getToStatus().getLabel(),
                    "原因：" + nullSafe(log.getReason()) + " · 操作人：" + nullSafe(log.getOperator()),
                    "dark"));
        }

        for (BreedingRecord r : breedingRecordRepository.findByCattleIdOrderByDecisionDateDesc(cattleId)) {
            items.add(new TimelineItem(r.getDecisionDate().atTime(9, 0), "留种",
                    "留种决定登记",
                    String.format("原因：%s · 评价：%s · 计划配种：%s · 备注：%s",
                            nullSafe(r.getReason()), nullSafe(r.getEvaluation()),
                            nullSafe(r.getPlannedMate()), nullSafe(r.getFollowUpNote())),
                    "info"));
        }

        for (SlaughterRecord s : slaughterRecordRepository.findByCattleIdOrderByPlanTimeDesc(cattleId)) {
            items.add(new TimelineItem(s.getPlanTime(), "屠宰",
                    "屠宰计划 " + s.getRecordNo(),
                    "计划屠宰时间 " + s.getPlanTime() + " · 当前状态 " + s.getStatus().getLabel(),
                    "danger"));
            if (s.getAnteMortemTime() != null) {
                items.add(new TimelineItem(s.getAnteMortemTime(), "屠宰",
                        "宰前检查 " + s.getRecordNo(),
                        "结论：" + nullSafe(s.getAnteMortemResult()) + " · 检查人：" + nullSafe(s.getAnteMortemInspector()),
                        "warning"));
            }
            if (s.getSlaughterTime() != null) {
                items.add(new TimelineItem(s.getSlaughterTime(), "屠宰",
                        "屠宰完成 " + s.getRecordNo(),
                        "胴体重量 " + fmt(s.getCarcassWeight()) + " kg · 操作人 " + nullSafe(s.getOperator()),
                        "danger"));
            }
        }

        for (MeatBatch batch : meatBatchRepository.findByCattleIdOrderBySplitTimeAsc(cattleId)) {
            items.add(new TimelineItem(batch.getSplitTime(), "分割",
                    "肉品批次 " + batch.getBatchNo(),
                    String.format("%s · %s kg · 商户：%s · 状态：%s", batch.getCutType().getLabel(),
                            fmt(batch.getWeightKg()),
                            batch.getMerchant() == null ? "未分配" : batch.getMerchant().getName(),
                            batch.getStatus().getLabel()),
                    "secondary"));
            DeliveryRecord d = deliveryByBatch.get(batch.getId());
            if (d != null) {
                if (d.getDispatchTime() != null) {
                    items.add(new TimelineItem(d.getDispatchTime(), "配送",
                            "配送发出 " + d.getDeliveryNo(),
                            "配送至 " + d.getMerchant().getName(), "primary"));
                }
                if (d.getSignedTime() != null) {
                    items.add(new TimelineItem(d.getSignedTime(), "配送",
                            "商户签收 " + d.getDeliveryNo(),
                            "签收人：" + nullSafe(d.getReceiverName()), "success"));
                }
                if (d.getServedTime() != null) {
                    items.add(new TimelineItem(d.getServedTime(), "配送",
                            "上桌登记 " + d.getDeliveryNo(), "肉品已上桌", "dark"));
                }
            }
        }

        Comparator<java.time.LocalDateTime> timeOrder = ascending
                ? Comparator.nullsLast(Comparator.naturalOrder())
                : Comparator.nullsLast(Comparator.reverseOrder());
        items.sort(Comparator.comparing(TimelineItem::getTime, timeOrder));
        return items;
    }

    // ------------------------------------------------------------------ 工具

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String nullSafe(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    private static String fmt(BigDecimal v) {
        return v == null ? "—" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
