package com.chmsts.service;

import com.chmsts.dto.BreedingForm;
import com.chmsts.entity.BreedingRecord;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.CattleStatusLog;
import com.chmsts.enums.CattleStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.BreedingRecordRepository;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 留种管理（V0.1 仅登记经营决策，不做遗传分析/繁育预测/犊牛管理）。
 */
@Service
public class BreedingService {

    private final BreedingRecordRepository breedingRecordRepository;
    private final CattleRepository cattleRepository;
    private final CattleStatusService cattleStatusService;
    private final CattleStatusLogRepository statusLogRepository;

    public BreedingService(BreedingRecordRepository breedingRecordRepository,
                           CattleRepository cattleRepository,
                           CattleStatusService cattleStatusService,
                           CattleStatusLogRepository statusLogRepository) {
        this.breedingRecordRepository = breedingRecordRepository;
        this.cattleRepository = cattleRepository;
        this.cattleStatusService = cattleStatusService;
        this.statusLogRepository = statusLogRepository;
    }

    @Transactional(readOnly = true)
    public List<BreedingRecord> findAll() {
        return breedingRecordRepository.findAllByOrderByDecisionDateDescIdDesc();
    }

    @Transactional(readOnly = true)
    public List<BreedingRecord> findByCattle(Long cattleId) {
        return breedingRecordRepository.findByCattleIdOrderByDecisionDateDesc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<Cattle> candidates() {
        return cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.HOLDING);
    }

    @Transactional(readOnly = true)
    public List<Cattle> currentBreedingCattle() {
        return cattleRepository.findByStatusOrderByArrivalTimeAsc(CattleStatus.RESERVED_FOR_BREEDING);
    }

    /**
     * 登记留种决定。若黄牛仍为在栏蓄养，同步转为「留种繁育」；
     * 若已在留种繁育状态，则只追加决策记录。
     */
    @Transactional
    public BreedingRecord register(BreedingForm form) {
        Cattle cattle = cattleRepository.findById(form.getCattleId())
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", form.getCattleId()));
        if (!cattle.isAlive()) {
            throw new BusinessException("已屠宰黄牛不能转入留种管理");
        }
        if (cattle.getStatus() == CattleStatus.QUARANTINED) {
            throw new BusinessException("隔离观察中的黄牛不能直接转入留种，请先转回在栏蓄养");
        }
        if (form.getDecisionDate() != null && form.getDecisionDate().isBefore(cattle.getArrivalTime().toLocalDate())) {
            throw new BusinessException("留种决定日期不能早于入场日期");
        }

        if (cattle.getStatus() == CattleStatus.HOLDING) {
            cattleStatusService.changeStatus(cattle, CattleStatus.RESERVED_FOR_BREEDING,
                    "转入留种繁育：" + (form.getReason() == null ? "经营者决定留种" : form.getReason()),
                    form.getOperator());
        } else if (cattle.getStatus() == CattleStatus.PENDING_SLAUGHTER) {
            throw new BusinessException("该黄牛已安排屠宰（待屠宰），如需留种请先恢复为在栏蓄养");
        }

        BreedingRecord record = new BreedingRecord();
        record.setCattle(cattle);
        record.setDecisionDate(form.getDecisionDate());
        record.setReason(form.getReason());
        record.setEvaluation(form.getEvaluation());
        record.setPlannedMate(form.getPlannedMate());
        record.setFollowUpNote(form.getFollowUpNote());
        record.setOperator(form.getOperator());
        return breedingRecordRepository.save(record);
    }

    /** 取消留种：转回在栏蓄养 */
    @Transactional
    public Cattle release(Long cattleId, String reason) {
        Cattle cattle = cattleRepository.findById(cattleId)
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", cattleId));
        return cattleStatusService.changeStatus(cattle, CattleStatus.HOLDING,
                reason == null || reason.isBlank() ? "取消留种，恢复在栏蓄养" : reason, "经营者");
    }

    @Transactional(readOnly = true)
    public List<CattleStatusLog> logs(Long cattleId) {
        return statusLogRepository.findByCattleIdOrderByChangeTimeAscIdAsc(cattleId);
    }
}
