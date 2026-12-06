package com.chmsts.service;

import com.chmsts.repository.DeliveryRecordRepository;
import com.chmsts.repository.MeatBatchRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplyOrderRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.repository.CattleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 业务编号生成器。所有编号都是业务可见标识，数据库主键不对外暴露。
 */
@Service
public class CodeService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter YEAR_FMT = DateTimeFormatter.ofPattern("yyyy");

    private final CattleRepository cattleRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final SlaughterRecordRepository slaughterRecordRepository;
    private final MeatBatchRepository meatBatchRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final SupplyOrderRepository supplyOrderRepository;

    public CodeService(CattleRepository cattleRepository,
                       TransportBatchRepository transportBatchRepository,
                       SlaughterRecordRepository slaughterRecordRepository,
                       MeatBatchRepository meatBatchRepository,
                       DeliveryRecordRepository deliveryRecordRepository,
                       SupplyOrderRepository supplyOrderRepository) {
        this.cattleRepository = cattleRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.meatBatchRepository = meatBatchRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.supplyOrderRepository = supplyOrderRepository;
    }

    /** CHM-2026-0001 */
    @Transactional(readOnly = true)
    public String nextCattleNo() {
        String prefix = "CHM-" + LocalDate.now().format(YEAR_FMT) + "-";
        long seq = cattleRepository.count() + 1;
        String candidate = prefix + String.format("%04d", seq);
        while (cattleRepository.existsByCattleNo(candidate)) {
            seq++;
            candidate = prefix + String.format("%04d", seq);
        }
        return candidate;
    }

    /** TB-20261130-01 */
    @Transactional(readOnly = true)
    public String nextTransportBatchNo() {
        String prefix = "TB-" + LocalDate.now().format(DATE_FMT) + "-";
        long seq = transportBatchRepository.count() + 1;
        String candidate = prefix + String.format("%02d", seq);
        while (transportBatchRepository.findByBatchNo(candidate).isPresent()) {
            seq++;
            candidate = prefix + String.format("%02d", seq);
        }
        return candidate;
    }

    /** SL-20261130-001 */
    @Transactional(readOnly = true)
    public String nextSlaughterNo() {
        String prefix = "SL-" + LocalDate.now().format(DATE_FMT) + "-";
        long seq = slaughterRecordRepository.count() + 1;
        String candidate = prefix + String.format("%03d", seq);
        while (slaughterRecordRepository.findByRecordNo(candidate).isPresent()) {
            seq++;
            candidate = prefix + String.format("%03d", seq);
        }
        return candidate;
    }

    /** MB-20261130-0001 */
    @Transactional(readOnly = true)
    public String nextMeatBatchNo() {
        String prefix = "MB-" + LocalDate.now().format(DATE_FMT) + "-";
        long seq = meatBatchRepository.count() + 1;
        String candidate = prefix + String.format("%04d", seq);
        while (meatBatchRepository.findByBatchNo(candidate).isPresent()) {
            seq++;
            candidate = prefix + String.format("%04d", seq);
        }
        return candidate;
    }

    /** DL-20261130-0001 */
    @Transactional(readOnly = true)
    public String nextDeliveryNo() {
        String prefix = "DL-" + LocalDate.now().format(DATE_FMT) + "-";
        long seq = deliveryRecordRepository.count() + 1;
        String candidate = prefix + String.format("%04d", seq);
        while (deliveryRecordRepository.findByDeliveryNo(candidate).isPresent()) {
            seq++;
            candidate = prefix + String.format("%04d", seq);
        }
        return candidate;
    }

    /** ORD-20261130-001 */
    @Transactional(readOnly = true)
    public String nextOrderNo() {
        String prefix = "ORD-" + LocalDate.now().format(DATE_FMT) + "-";
        long seq = supplyOrderRepository.count() + 1;
        String candidate = prefix + String.format("%03d", seq);
        while (supplyOrderRepository.findByOrderNo(candidate).isPresent()) {
            seq++;
            candidate = prefix + String.format("%03d", seq);
        }
        return candidate;
    }
}
