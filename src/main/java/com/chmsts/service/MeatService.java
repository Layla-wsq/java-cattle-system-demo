package com.chmsts.service;

import com.chmsts.dto.MeatSplitForm;
import com.chmsts.dto.MeatSplitRow;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.SupplyOrderItem;
import com.chmsts.enums.MeatCut;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 肉品分割与批次管理。
 *
 * <p><b>核心约束</b>：同一屠宰记录下所有分割重量之和不得超过胴体重量。</p>
 */
@Service
public class MeatService {

    /** Demo 模拟部位单价（元/kg），仅用于演示订单金额计算 */
    private static final Map<MeatCut, BigDecimal> DEMO_PRICES = new EnumMap<>(MeatCut.class);

    static {
        DEMO_PRICES.put(MeatCut.DIAOLONG, new BigDecimal("128.00"));
        DEMO_PRICES.put(MeatCut.SHIBING, new BigDecimal("118.00"));
        DEMO_PRICES.put(MeatCut.SHIREN, new BigDecimal("108.00"));
        DEMO_PRICES.put(MeatCut.NENROU, new BigDecimal("96.00"));
        DEMO_PRICES.put(MeatCut.WUHUA_ZHI, new BigDecimal("138.00"));
        DEMO_PRICES.put(MeatCut.SANHUA_ZHI, new BigDecimal("132.00"));
        DEMO_PRICES.put(MeatCut.XIONGKOU_LAO, new BigDecimal("88.00"));
        DEMO_PRICES.put(MeatCut.NIUNAN, new BigDecimal("76.00"));
        DEMO_PRICES.put(MeatCut.OTHER, new BigDecimal("68.00"));
    }

    private final MeatBatchRepository meatBatchRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final CattleRepository cattleRepository;
    private final MerchantRepository merchantRepository;
    private final CodeService codeService;
    private final OrderService orderService;

    public MeatService(MeatBatchRepository meatBatchRepository,
                       SlaughterRecordRepository slaughterRecordRepository,
                       CattleRepository cattleRepository,
                       MerchantRepository merchantRepository,
                       CodeService codeService,
                       OrderService orderService) {
        this.meatBatchRepository = meatBatchRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.cattleRepository = cattleRepository;
        this.merchantRepository = merchantRepository;
        this.codeService = codeService;
        this.orderService = orderService;
    }

    public static BigDecimal defaultPrice(MeatCut cut) {
        return DEMO_PRICES.getOrDefault(cut, new BigDecimal("68.00"));
    }

    // ------------------------------------------------------------------ 查询

    @Transactional(readOnly = true)
    public List<MeatBatch> findAll() {
        return meatBatchRepository.findAllByOrderBySplitTimeDescIdDesc();
    }

    @Transactional(readOnly = true)
    public MeatBatch require(Long id) {
        return meatBatchRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("肉品批次", id));
    }

    @Transactional(readOnly = true)
    public List<MeatBatch> findByCattle(Long cattleId) {
        return meatBatchRepository.findByCattleIdOrderBySplitTimeAsc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<MeatBatch> findBySlaughter(Long slaughterId) {
        return meatBatchRepository.findBySlaughterRecordIdOrderByCutTypeAsc(slaughterId);
    }

    /** 可继续分割的屠宰记录（已完成且仍有剩余胴体重量） */
    @Transactional(readOnly = true)
    public List<SlaughterRecord> splittableRecords() {
        List<SlaughterRecord> result = new ArrayList<>();
        for (SlaughterRecord record : slaughterRecordRepository.findAllByOrderByPlanTimeDescIdDesc()) {
            if (record.getStatus() == SlaughterStatus.COMPLETED) {
                BigDecimal remaining = remainingWeight(record);
                if (remaining.compareTo(new BigDecimal("0.10")) > 0) {
                    result.add(record);
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public BigDecimal remainingWeight(SlaughterRecord record) {
        if (record == null || record.getCarcassWeight() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal used = meatBatchRepository.sumWeightBySlaughter(record.getId());
        if (used == null) {
            used = BigDecimal.ZERO;
        }
        return record.getCarcassWeight().subtract(used);
    }

    // ------------------------------------------------------------------ 分割

    @Transactional
    public List<MeatBatch> split(MeatSplitForm form) {
        if (form.getSlaughterRecordId() == null) {
            throw new BusinessException("请选择屠宰记录");
        }
        SlaughterRecord slaughter = slaughterRecordRepository.findById(form.getSlaughterRecordId())
                .orElseThrow(() -> ResourceNotFoundException.of("屠宰记录", form.getSlaughterRecordId()));
        if (slaughter.getStatus() != SlaughterStatus.COMPLETED) {
            throw new BusinessException("屠宰记录尚未完成，不能分割肉品");
        }
        Cattle cattle = slaughter.getCattle();
        BigDecimal carcass = slaughter.getCarcassWeight();
        BigDecimal remaining = remainingWeight(slaughter);

        List<MeatSplitRow> rows = form.getRows() == null ? List.of() : form.getRows();
        Set<MeatCut> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (MeatSplitRow row : rows) {
            if (!row.hasWeight()) {
                continue;
            }
            if (row.getCutType() == null) {
                throw new BusinessException("分割行缺少部位");
            }
            if (!seen.add(row.getCutType())) {
                throw new BusinessException("同一部位不能重复登记：" + row.getCutType().getLabel());
            }
            total = total.add(row.getWeightKg());
        }
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("请至少填写一个部位的分割重量");
        }
        if (total.compareTo(remaining) > 0) {
            throw new BusinessException(String.format(
                    "分割重量合计 %s kg 超过可分割重量 %s kg（胴体 %s kg，已分割 %s kg）",
                    total.setScale(2, RoundingMode.HALF_UP),
                    remaining.setScale(2, RoundingMode.HALF_UP),
                    carcass.setScale(2, RoundingMode.HALF_UP),
                    carcass.subtract(remaining).setScale(2, RoundingMode.HALF_UP)));
        }

        LocalDateTime now = LocalDateTime.now();
        List<MeatBatch> created = new ArrayList<>();
        Set<Long> affectedOrders = new HashSet<>();
        for (MeatSplitRow row : rows) {
            if (!row.hasWeight()) {
                continue;
            }
            MeatBatch batch = new MeatBatch();
            batch.setBatchNo(codeService.nextMeatBatchNo());
            batch.setCattle(cattle);
            batch.setSlaughterRecord(slaughter);
            batch.setCutType(row.getCutType());
            batch.setWeightKg(row.getWeightKg().setScale(2, RoundingMode.HALF_UP));
            batch.setSplitTime(now);
            batch.setStatus(MeatStatus.SPLIT);
            BigDecimal price = row.getUnitPrice() != null
                    ? row.getUnitPrice()
                    : defaultPrice(row.getCutType());
            if (price.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("单价不能为负数");
            }
            batch.setUnitPrice(price);

            if (row.getMerchantId() != null) {
                Merchant merchant = merchantRepository.findById(row.getMerchantId())
                        .orElseThrow(() -> ResourceNotFoundException.of("商户", row.getMerchantId()));
                batch.setMerchant(merchant);
                orderService.findOpenItem(merchant.getId(), row.getCutType())
                        .ifPresent(item -> {
                            batch.setOrderItem(item);
                            affectedOrders.add(item.getOrder().getId());
                        });
            }
            created.add(meatBatchRepository.save(batch));
        }
        // 同步订单金额
        for (Long orderId : affectedOrders) {
            orderService.recalculate(orderId);
        }
        return created;
    }

    /** 为单个肉品批次分配/变更供货商户（可同步关联订单明细） */
    @Transactional
    public MeatBatch assignMerchant(Long batchId, Long merchantId) {
        MeatBatch batch = require(batchId);
        if (batch.getStatus() != MeatStatus.SPLIT) {
            throw new BusinessException("肉品批次已进入配送流程，不能变更供货商户");
        }
        if (merchantId == null) {
            batch.setMerchant(null);
            batch.setOrderItem(null);
            return meatBatchRepository.save(batch);
        }
        Merchant merchant = merchantRepository.findById(merchantId)
                .orElseThrow(() -> ResourceNotFoundException.of("商户", merchantId));
        batch.setMerchant(merchant);
        SupplyOrderItem item = orderService.findOpenItem(merchant.getId(), batch.getCutType()).orElse(null);
        Set<Long> affected = new HashSet<>();
        if (batch.getOrderItem() != null) {
            affected.add(batch.getOrderItem().getOrder().getId());
        }
        batch.setOrderItem(item);
        if (item != null) {
            affected.add(item.getOrder().getId());
        }
        MeatBatch saved = meatBatchRepository.save(batch);
        for (Long orderId : affected) {
            orderService.recalculate(orderId);
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Cattle> slaughteredCattle() {
        return cattleRepository.findByStatusOrderByArrivalTimeAsc(com.chmsts.enums.CattleStatus.SLAUGHTERED);
    }
}
