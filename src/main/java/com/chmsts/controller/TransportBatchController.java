package com.chmsts.controller;

import com.chmsts.entity.Cattle;
import com.chmsts.entity.Supplier;
import com.chmsts.entity.TransportBatch;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.SupplierRepository;
import com.chmsts.repository.TransportBatchRepository;
import com.chmsts.service.CattleService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 调运批次：批次列表与批次内黄牛。 */
@Controller
@RequestMapping("/transport-batches")
public class TransportBatchController {

    private final TransportBatchRepository transportBatchRepository;
    private final SupplierRepository supplierRepository;
    private final CattleService cattleService;

    public TransportBatchController(TransportBatchRepository transportBatchRepository,
                                    SupplierRepository supplierRepository,
                                    CattleService cattleService) {
        this.transportBatchRepository = transportBatchRepository;
        this.supplierRepository = supplierRepository;
        this.cattleService = cattleService;
    }

    @GetMapping
    public String list(Model model) {
        List<TransportBatch> batches = transportBatchRepository.findAllByOrderByArriveTimeDesc();
        Map<Long, Long> cattleCount = new HashMap<>();
        for (Object[] row : transportBatchRepository.countCattlePerBatch()) {
            cattleCount.put((Long) row[0], ((Number) row[1]).longValue());
        }
        List<Supplier> suppliers = supplierRepository.findAllByOrderByCodeAsc();
        model.addAttribute("batches", batches);
        model.addAttribute("cattleCount", cattleCount);
        model.addAttribute("suppliers", suppliers);
        model.addAttribute("active", "transport");
        return "transport/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        TransportBatch batch = transportBatchRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("调运批次", id));
        List<Cattle> cattle = cattleService.findByTransportBatch(id);
        model.addAttribute("batch", batch);
        model.addAttribute("cattle", cattle);
        model.addAttribute("active", "transport");
        return "transport/detail";
    }
}
