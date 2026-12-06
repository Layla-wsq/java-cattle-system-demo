package com.chmsts.service;

import com.chmsts.entity.Cattle;
import com.chmsts.entity.Merchant;
import com.chmsts.entity.Pen;
import com.chmsts.entity.Supplier;
import com.chmsts.entity.TransportBatch;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.MeatCut;
import com.chmsts.enums.MeatStatus;
import com.chmsts.enums.PenStatus;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.MerchantRepository;
import com.chmsts.repository.PenRepository;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.TransportBatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 表单下拉选项等参考数据。所有选项均来自数据库，不在模板中硬编码。
 */
@Service
public class ReferenceDataService {

    private final SupplierRepository supplierRepository;
    private final TransportBatchRepository transportBatchRepository;
    private final PenRepository penRepository;
    private final MerchantRepository merchantRepository;
    private final CattleRepository cattleRepository;

    public ReferenceDataService(SupplierRepository supplierRepository,
                                TransportBatchRepository transportBatchRepository,
                                PenRepository penRepository,
                                MerchantRepository merchantRepository,
                                CattleRepository cattleRepository) {
        this.supplierRepository = supplierRepository;
        this.transportBatchRepository = transportBatchRepository;
        this.penRepository = penRepository;
        this.merchantRepository = merchantRepository;
        this.cattleRepository = cattleRepository;
    }

    @Transactional(readOnly = true)
    public List<Supplier> suppliers() {
        return supplierRepository.findAllByOrderByCodeAsc();
    }

    @Transactional(readOnly = true)
    public List<TransportBatch> batches() {
        return transportBatchRepository.findAllByOrderByArriveTimeDesc();
    }

    @Transactional(readOnly = true)
    public List<Pen> pens() {
        return penRepository.findAllByOrderByPenNoAsc();
    }

    @Transactional(readOnly = true)
    public List<Pen> enabledPens() {
        return penRepository.findAllByOrderByPenNoAsc().stream()
                .filter(p -> p.getStatus() == PenStatus.ENABLED)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Merchant> merchants() {
        return merchantRepository.findAllByOrderByCodeAsc();
    }

    @Transactional(readOnly = true)
    public List<String> provinces() {
        List<String> list = new ArrayList<>();
        for (Object[] row : cattleRepository.countGroupByOriginProvince()) {
            list.add((String) row[0]);
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<String> breeds() {
        List<String> list = new ArrayList<>();
        for (Object[] row : cattleRepository.countGroupByBreed()) {
            list.add((String) row[0]);
        }
        return list;
    }

    public CattleStatus[] statuses() {
        return CattleStatus.values();
    }

    public MeatCut[] cuts() {
        return MeatCut.values();
    }

    public MeatStatus[] meatStatuses() {
        return MeatStatus.values();
    }

    @Transactional(readOnly = true)
    public List<Cattle> aliveCattle() {
        List<Cattle> list = new ArrayList<>();
        for (CattleStatus status : CattleStatus.values()) {
            if (status.isAlive()) {
                list.addAll(cattleRepository.findByStatusOrderByArrivalTimeAsc(status));
            }
        }
        list.sort((a, b) -> a.getCattleNo().compareTo(b.getCattleNo()));
        return list;
    }
}
