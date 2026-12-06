package com.chmsts.service;

import com.chmsts.dto.TraceResult;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.TransportBatch;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.WeightRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 肉品溯源：支持以 黄牛编号 / 耳标 / 调运批次 / 屠宰记录编号 / 肉品批次编号 反向查询来源。
 */
@Service
public class TraceService {

    private final CattleRepository cattleRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final CattleStatusLogRepository statusLogRepository;
    private final BreedingRecordRepository breedingRecordRepository;
    private final FreshnessService freshnessService;

    public TraceService(CattleRepository cattleRepository,
                        TransportBatchRepository transportBatchRepository,
                        SlaughterRecordRepository slaughterRecordRepository,
                        MeatBatchRepository meatBatchRepository,
                        DeliveryRecordRepository deliveryRecordRepository,
                        HoldingRecordRepository holdingRecordRepository,
                        HealthRecordRepository healthRecordRepository,
                        WeightRecordRepository weightRecordRepository,
                        CattleStatusLogRepository statusLogRepository,
                        BreedingRecordRepository breedingRecordRepository,
                        FreshnessService freshnessService) {
        this.cattleRepository = cattleRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.statusLogRepository = statusLogRepository;
        this.breedingRecordRepository = breedingRecordRepository;
        this.freshnessService = freshnessService;
    }

    /**
     * 统一入口：根据输入内容自动识别查询类型。
     *
     * @return 命中黄牛时返回完整溯源结果；输入为调运批次号时不返回单牛结果（见 {@link #findTransportBatch}）
     */
    @Transactional(readOnly = true)
    public Optional<TraceResult> trace(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Optional.empty();
        }
        String key = keyword.trim();
        String upper = key.toUpperCase();

        if (upper.startsWith("MB-")) {
            return meatBatchRepository.findByBatchNo(key).map(b -> build(b.getCattle(), "肉品批次编号", key));
        }
        if (upper.startsWith("SL-")) {
            return slaughterRecordRepository.findByRecordNo(key).map(s -> build(s.getCattle(), "屠宰记录编号", key));
        }
        if (upper.startsWith("CHM-")) {
            return cattleRepository.findByCattleNo(key).map(c -> build(c, "黄牛编号", key));
        }
        if (upper.startsWith("TB-")) {
            return Optional.empty();
        }
        // 未带前缀：依次尝试耳标、黄牛编号、肉品批次、屠宰记录
        Optional<Cattle> byEar = cattleRepository.findByEarTag(key);
        if (byEar.isPresent()) {
            return Optional.of(build(byEar.get(), "耳标编号", key));
        }
        Optional<Cattle> byNo = cattleRepository.findByCattleNo(key);
        if (byNo.isPresent()) {
            return Optional.of(build(byNo.get(), "黄牛编号", key));
        }
        Optional<MeatBatch> byBatch = meatBatchRepository.findByBatchNo(key);
        if (byBatch.isPresent()) {
            return Optional.of(build(byBatch.get().getCattle(), "肉品批次编号", key));
        }
        Optional<SlaughterRecord> bySlaughter = slaughterRecordRepository.findByRecordNo(key);
        if (bySlaughter.isPresent()) {
            return Optional.of(build(bySlaughter.get().getCattle(), "屠宰记录编号", key));
        }
        return Optional.empty();
    }

    /** 由黄牛主键取得业务编号，用于跳转到溯源结果页 */
    @Transactional(readOnly = true)
    public String buildById(Long cattleId) {
        return cattleRepository.findById(cattleId)
                .map(Cattle::getCattleNo)
                .orElseThrow(() -> new com.chmsts.exception.ResourceNotFoundException("黄牛不存在：" + cattleId));
    }

    @Transactional(readOnly = true)
    public Optional<TransportBatch> findTransportBatch(String batchNo) {        if (batchNo == null || batchNo.isBlank()) {
            return Optional.empty();
        }
        return transportBatchRepository.findByBatchNo(batchNo.trim());
    }

    @Transactional(readOnly = true)
    public List<Cattle> cattleOfBatch(Long batchId) {
        return cattleRepository.findByTransportBatchIdOrderByCattleNoAsc(batchId);
    }

    /** 组装完整溯源链：产地 → 供应商 → 入场 → 蓄养 → 屠宰 → 肉品 → 配送 → 时效 */
    @Transactional(readOnly = true)
    public TraceResult build(Cattle cattle, String searchType, String searchValue) {
        TraceResult result = new TraceResult();
        result.setCattle(cattle);
        result.setSearchType(searchType);
        result.setSearchValue(searchValue);

        SlaughterRecord slaughter = slaughterRecordRepository
                .findByCattleIdOrderByPlanTimeDesc(cattle.getId()).stream()
                .filter(s -> s.getStatus() == com.chmsts.enums.SlaughterStatus.COMPLETED)
                .findFirst()
                .orElse(null);
        result.setSlaughter(slaughter);
        result.setBreeding(breedingRecordRepository
                .findFirstByCattleIdOrderByDecisionDateDescIdDesc(cattle.getId()).orElse(null));
        result.setHoldingRecords(holdingRecordRepository.findByCattleIdOrderByRecordDateDescIdDesc(cattle.getId()));
        result.setHealthRecords(healthRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattle.getId()));
        result.setWeightRecords(weightRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattle.getId()));
        result.setStatusLogs(statusLogRepository.findByCattleIdOrderByChangeTimeAscIdAsc(cattle.getId()));

        List<MeatBatch> batches = meatBatchRepository.findByCattleIdOrderBySplitTimeAsc(cattle.getId());
        result.setMeatBatches(batches);
        for (MeatBatch batch : batches) {
            DeliveryRecord delivery = deliveryRecordRepository.findFirstByMeatBatchId(batch.getId()).orElse(null);
            if (delivery != null) {
                result.getDeliveryByBatch().put(batch.getId(), delivery);
                result.getFreshnessByBatch().put(batch.getId(), freshnessService.evaluateDelivery(delivery));
            } else {
                result.getFreshnessByBatch().put(batch.getId(), freshnessService.evaluateMeatBatch(batch));
            }
        }
        return result;
    }
}
