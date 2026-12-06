package com.chmsts.service;

import com.chmsts.dto.AnteMortemForm;
import com.chmsts.dto.SlaughterCompleteForm;
import com.chmsts.dto.SlaughterPlanForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.SlaughterRecord;
import com.chmsts.entity.SupplyOrder;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.SlaughterStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.SlaughterRecordRepository;
import com.chmsts.repository.SupplyOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 屠宰计划与屠宰登记。
 *
 * <p>流程：新建计划（PLANNED）→ 宰前检查（ANTE_MORTEM_PASSED）→ 屠宰完成（COMPLETED）。
 * 完成后同步把黄牛置为 SLAUGHTERED 并解除栏舍占用；已屠宰黄牛禁止重复屠宰。</p>
 */
@Service
public class SlaughterService {

    private final SlaughterRecordRepository slaughterRecordRepository;
    private final CattleRepository cattleRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final CattleStatusService cattleStatusService;
    private final CodeService codeService;

    public SlaughterService(SlaughterRecordRepository slaughterRecordRepository,
                            CattleRepository cattleRepository,
                            SupplyOrderRepository supplyOrderRepository,
                            CattleStatusService cattleStatusService,
                            CodeService codeService) {
        this.slaughterRecordRepository = slaughterRecordRepository;
        this.cattleRepository = cattleRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.cattleStatusService = cattleStatusService;
        this.codeService = codeService;
    }

    @Transactional(readOnly = true)
    public List<SlaughterRecord> findAll() {
        return slaughterRecordRepository.findAllByOrderByPlanTimeDescIdDesc();
    }

    @Transactional(readOnly = true)
    public SlaughterRecord require(Long id) {
        return slaughterRecordRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("屠宰记录", id));
    }

    @Transactional(readOnly = true)
    public List<SlaughterRecord> findByCattle(Long cattleId) {
        return slaughterRecordRepository.findByCattleIdOrderByPlanTimeDesc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<Cattle> pendingCattle() {
        return cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.PENDING_SLAUGHTER);
    }

    @Transactional(readOnly = true)
    public List<SlaughterRecord> pendingRecords() {
        return slaughterRecordRepository.findAllByOrderByPlanTimeDescIdDesc().stream()
                .filter(r -> !r.getStatus().isFinished())
                .toList();
    }

    // ------------------------------------------------------------------ 计划

    @Transactional
    public SlaughterRecord createPlan(SlaughterPlanForm form) {
        Cattle cattle = cattleRepository.findById(form.getCattleId())
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", form.getCattleId()));
        if (cattle.getStatus() != CattleStatus.PENDING_SLAUGHTER) {
            throw new BusinessException("只有「待屠宰」状态的黄牛可以创建屠宰计划，当前状态："
                    + cattle.getStatus().getLabel());
        }
        if (slaughterRecordRepository.existsByCattleIdAndStatus(cattle.getId(), SlaughterStatus.COMPLETED)) {
            throw new BusinessException("该黄牛已有完成的屠宰记录，禁止重复屠宰");
        }
        boolean activeExists = slaughterRecordRepository
                .findByCattleIdOrderByPlanTimeDesc(cattle.getId()).stream()
                .anyMatch(r -> !r.getStatus().isFinished());
        if (activeExists) {
            throw new BusinessException("该黄牛已存在未完成的屠宰计划");
        }
        if (form.getPlanTime() == null) {
            throw new BusinessException("计划屠宰时间不能为空");
        }
        if (form.getPlanTime().isBefore(cattle.getArrivalTime())) {
            throw new BusinessException("计划屠宰时间不能早于入场时间");
        }

        SlaughterRecord record = new SlaughterRecord();
        record.setRecordNo(codeService.nextSlaughterNo());
        record.setCattle(cattle);
        if (form.getSupplyOrderId() != null) {
            SupplyOrder order = supplyOrderRepository.findById(form.getSupplyOrderId())
                    .orElseThrow(() -> ResourceNotFoundException.of("订单", form.getSupplyOrderId()));
            record.setSupplyOrder(order);
        }
        record.setPlanTime(form.getPlanTime());
        record.setStatus(SlaughterStatus.PLANNED);
        record.setNote(form.getNote());
        return slaughterRecordRepository.save(record);
    }

    // ------------------------------------------------------------------ 宰前检查

    @Transactional
    public SlaughterRecord recordAnteMortem(AnteMortemForm form) {
        SlaughterRecord record = require(form.getRecordId());
        if (record.getStatus() != SlaughterStatus.PLANNED) {
            throw new BusinessException("只有「已计划」状态的屠宰记录可以登记宰前检查，当前状态："
                    + record.getStatus().getLabel());
        }
        Cattle cattle = record.getCattle();
        if (cattle.getStatus() != CattleStatus.PENDING_SLAUGHTER) {
            throw new BusinessException("黄牛当前状态为「" + cattle.getStatus().getLabel() + "」，不能进行宰前检查");
        }
        LocalDateTime time = form.getAnteMortemTime() == null ? LocalDateTime.now() : form.getAnteMortemTime();
        // 宰前检查是"已经发生过"的事实：不得早于入场，也不得晚于当前时间。
        // 不强制 >= 计划屠宰时间——实际经营中检查常早于计划时段（计划可被提前执行）。
        if (time.isBefore(cattle.getArrivalTime())) {
            throw new BusinessException("宰前检查时间不能早于黄牛入场时间（" + cattle.getArrivalTime() + "）");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("宰前检查时间不能晚于当前时间，请填写实际完成检查的时刻");
        }
        record.setAnteMortemResult(form.getResult());
        record.setAnteMortemInspector(form.getInspector());
        record.setAnteMortemTime(time);
        record.setStatus(SlaughterStatus.ANTE_MORTEM_PASSED);
        return slaughterRecordRepository.save(record);
    }

    // ------------------------------------------------------------------ 完成屠宰

    @Transactional
    public SlaughterRecord complete(SlaughterCompleteForm form) {
        SlaughterRecord record = require(form.getRecordId());
        if (record.getStatus() == SlaughterStatus.COMPLETED) {
            throw new BusinessException("该屠宰记录已完成，禁止重复屠宰");
        }
        if (record.getStatus() == SlaughterStatus.CANCELLED) {
            throw new BusinessException("已取消的屠宰记录不能直接完成，请重新创建计划");
        }
        if (record.getStatus() != SlaughterStatus.ANTE_MORTEM_PASSED) {
            throw new BusinessException("必须先完成宰前检查，才能确认屠宰完成");
        }
        Cattle cattle = record.getCattle();
        if (cattle.getStatus() != CattleStatus.PENDING_SLAUGHTER) {
            throw new BusinessException("黄牛当前状态为「" + cattle.getStatus().getLabel() + "」，不能屠宰");
        }
        if (slaughterRecordRepository.existsByCattleIdAndStatus(cattle.getId(), SlaughterStatus.COMPLETED)) {
            throw new BusinessException("该黄牛已有完成的屠宰记录，禁止重复屠宰");
        }
        LocalDateTime time = form.getSlaughterTime() == null ? LocalDateTime.now() : form.getSlaughterTime();
        if (record.getAnteMortemTime() != null && time.isBefore(record.getAnteMortemTime())) {
            throw new BusinessException("实际屠宰时间不能早于宰前检查时间");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("实际屠宰时间不能晚于当前时间");
        }
        BigDecimal carcass = form.getCarcassWeight();
        if (carcass == null || carcass.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("胴体重量必须大于 0");
        }
        if (carcass.compareTo(cattle.getCurrentWeight()) > 0) {
            throw new BusinessException("胴体重量（" + carcass + " kg）不能大于活体体重（"
                    + cattle.getCurrentWeight() + " kg）");
        }

        record.setSlaughterTime(time);
        record.setCarcassWeight(carcass);
        record.setOperator(form.getOperator());
        record.setStatus(SlaughterStatus.COMPLETED);
        if (form.getNote() != null && !form.getNote().isBlank()) {
            record.setNote(form.getNote());
        }
        SlaughterRecord saved = slaughterRecordRepository.save(record);

        // 黄牛 → 已屠宰，并解除栏舍占用
        cattleStatusService.forceStatus(cattle, CattleStatus.SLAUGHTERED,
                "屠宰完成：" + saved.getRecordNo(), form.getOperator());
        return saved;
    }

    @Transactional
    public SlaughterRecord cancel(Long recordId, String reason) {
        SlaughterRecord record = require(recordId);
        if (record.getStatus().isFinished()) {
            throw new BusinessException("已 " + record.getStatus().getLabel() + " 的屠宰记录不能取消");
        }
        record.setStatus(SlaughterStatus.CANCELLED);
        record.setNote((record.getNote() == null ? "" : record.getNote() + "；")
                + "取消原因：" + (reason == null || reason.isBlank() ? "计划调整" : reason));
        return slaughterRecordRepository.save(record);
    }
}
