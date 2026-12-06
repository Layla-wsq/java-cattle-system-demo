package com.chmsts.service;

import com.chmsts.entity.DeliveryRecord;
import com.chmsts.entity.MeatBatch;
import com.chmsts.entity.Merchant;
import com.chmsts.enums.MeatStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 配送管理：出库 → 配送中 → 签收 → 上桌。
 *
 * <p>时间链强校验：分割时间 ≤ 出库时间 ≤ 配送时间 ≤ 签收时间 ≤ 上桌时间。</p>
 */
@Service
public class DeliveryService {

    private final DeliveryRecordRepository deliveryRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final MeatService meatService;
    private final CodeService codeService;
    private final FreshnessService freshnessService;

    public DeliveryService(DeliveryRecordRepository deliveryRecordRepository,
                           MeatBatchRepository meatBatchRepository,
                           MeatService meatService,
                           CodeService codeService,
                           FreshnessService freshnessService) {
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.meatService = meatService;
        this.codeService = codeService;
        this.freshnessService = freshnessService;
    }

    @Transactional(readOnly = true)
    public List<DeliveryRecord> findAll() {
        return deliveryRecordRepository.findAllByOrderByDispatchTimeDescIdDesc();
    }

    @Transactional(readOnly = true)
    public DeliveryRecord require(Long id) {
        return deliveryRecordRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("配送记录", id));
    }

    @Transactional(readOnly = true)
    public java.util.List<DeliveryRecord> findByStatus(MeatStatus status) {
        return deliveryRecordRepository.findByStatusOrderByDispatchTimeDesc(status);
    }
    @Transactional(readOnly = true)
    public DeliveryRecord findByMeatBatch(Long meatBatchId) {
        return deliveryRecordRepository.findFirstByMeatBatchId(meatBatchId).orElse(null);
    }

    /** 待出库（已分割但未配送）的肉品批次 */
    @Transactional(readOnly = true)
    public List<MeatBatch> pendingOutbound() {
        return meatBatchRepository.findByStatusOrderBySplitTimeDesc(MeatStatus.SPLIT);
    }

    @Transactional(readOnly = true)
    public List<MeatBatch> inTransit() {
        return meatBatchRepository.findByStatusOrderBySplitTimeDesc(MeatStatus.DISPATCHED);
    }

    // ------------------------------------------------------------------ 状态推进

    /**
     * 出库并发出配送。未指定商户时沿用批次上的商户。
     */
    @Transactional
    public DeliveryRecord dispatch(Long meatBatchId, Long merchantId, LocalDateTime dispatchTime,
                                   String receiverName) {
        MeatBatch batch = meatService.require(meatBatchId);
        if (batch.getStatus() != MeatStatus.SPLIT) {
            throw new BusinessException("该肉品批次当前状态为「" + batch.getStatus().getLabel()
                    + "」，只有「已分割待出库」的批次可以发货");
        }
        Merchant merchant = batch.getMerchant();
        if (merchantId != null) {
            merchant = meatService.assignMerchant(meatBatchId, merchantId).getMerchant();
        }
        if (merchant == null) {
            throw new BusinessException("请先为该肉品批次分配供货商户，再执行出库配送");
        }
        LocalDateTime time = dispatchTime == null ? LocalDateTime.now() : dispatchTime;
        if (time.isBefore(batch.getSplitTime())) {
            throw new BusinessException("配送时间不能早于分割时间（" + batch.getSplitTime() + "）");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("配送时间不能晚于当前时间");
        }

        DeliveryRecord delivery = deliveryRecordRepository.findFirstByMeatBatchId(meatBatchId)
                .orElseGet(() -> {
                    DeliveryRecord d = new DeliveryRecord();
                    d.setDeliveryNo(codeService.nextDeliveryNo());
                    d.setMeatBatch(batch);
                    d.setReceiverName(receiverName);
                    return d;
                });
        delivery.setMerchant(merchant);
        delivery.setDispatchTime(time);
        delivery.setStatus(MeatStatus.DISPATCHED);
        if (receiverName != null && !receiverName.isBlank()) {
            delivery.setReceiverName(receiverName);
        }

        batch.setOutboundTime(time);
        batch.setStatus(MeatStatus.DISPATCHED);
        meatBatchRepository.save(batch);
        return deliveryRecordRepository.save(delivery);
    }

    @Transactional
    public DeliveryRecord sign(Long deliveryId, LocalDateTime signedTime, String receiverName) {
        DeliveryRecord delivery = require(deliveryId);
        if (delivery.getStatus() != MeatStatus.DISPATCHED) {
            throw new BusinessException("只有「配送中」的记录可以登记签收，当前状态："
                    + delivery.getStatus().getLabel());
        }
        LocalDateTime time = signedTime == null ? LocalDateTime.now() : signedTime;
        if (delivery.getDispatchTime() != null && time.isBefore(delivery.getDispatchTime())) {
            throw new BusinessException("签收时间不能早于配送时间（" + delivery.getDispatchTime() + "）");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("签收时间不能晚于当前时间");
        }
        delivery.setSignedTime(time);
        delivery.setStatus(MeatStatus.SIGNED);
        if (receiverName != null && !receiverName.isBlank()) {
            delivery.setReceiverName(receiverName);
        }
        MeatBatch batch = delivery.getMeatBatch();
        batch.setStatus(MeatStatus.SIGNED);
        meatBatchRepository.save(batch);
        return deliveryRecordRepository.save(delivery);
    }

    @Transactional
    public DeliveryRecord serve(Long deliveryId, LocalDateTime servedTime) {
        DeliveryRecord delivery = require(deliveryId);
        if (delivery.getStatus() != MeatStatus.SIGNED) {
            throw new BusinessException("只有「已签收」的记录可以登记上桌，当前状态："
                    + delivery.getStatus().getLabel());
        }
        LocalDateTime time = servedTime == null ? LocalDateTime.now() : servedTime;
        if (delivery.getSignedTime() != null && time.isBefore(delivery.getSignedTime())) {
            throw new BusinessException("上桌时间不能早于签收时间（" + delivery.getSignedTime() + "）");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("上桌时间不能晚于当前时间");
        }
        delivery.setServedTime(time);
        delivery.setStatus(MeatStatus.SERVED);
        MeatBatch batch = delivery.getMeatBatch();
        batch.setStatus(MeatStatus.SERVED);
        meatBatchRepository.save(batch);
        return deliveryRecordRepository.save(delivery);
    }

    // ------------------------------------------------------------------ 鲜度

    @Transactional(readOnly = true)
    public FreshnessService.FreshnessView freshnessOf(DeliveryRecord delivery) {
        return freshnessService.evaluateDelivery(delivery);
    }

    @Transactional(readOnly = true)
    public FreshnessService.FreshnessView freshnessOfBatch(MeatBatch batch) {
        DeliveryRecord delivery = findByMeatBatch(batch.getId());
        if (delivery != null) {
            return freshnessService.evaluate(delivery.getMeatBatch().getSlaughterRecord(),
                    delivery.getSignedTime(), delivery.getServedTime());
        }
        return freshnessService.evaluateMeatBatch(batch);
    }
}
