package com.chmsts.service;

import com.chmsts.dto.HealthRecordForm;
import com.chmsts.dto.HoldingRecordForm;
import com.chmsts.dto.PenView;
import com.chmsts.dto.WeightRecordForm;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.HealthRecord;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.WeightRecord;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.HoldingRecordKind;
import com.chmsts.enums.HealthRecordType;
import com.chmsts.exception.BusinessException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.HealthRecordRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.WeightRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 蓄养管理：栏舍占用、每日饲喂、健康观察、体重记录、隔离登记、蓄养天数与成本。
 *
 * <p>所有写操作都先校验"牛是否仍为活体"，已屠宰黄牛一律拒绝新增记录。</p>
 */
@Service
public class HoldingService {

    private final CattleRepository cattleRepository;
    private final HoldingRecordRepository holdingRecordRepository;
    private final HealthRecordRepository healthRecordRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final CattleStatusService cattleStatusService;
    private final PenService penService;

    public HoldingService(CattleRepository cattleRepository,
                          HoldingRecordRepository holdingRecordRepository,
                          HealthRecordRepository healthRecordRepository,
                          WeightRecordRepository weightRecordRepository,
                          CattleStatusService cattleStatusService,
                          PenService penService) {
        this.cattleRepository = cattleRepository;
        this.holdingRecordRepository = holdingRecordRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.weightRecordRepository = weightRecordRepository;
        this.cattleStatusService = cattleStatusService;
        this.penService = penService;
    }

    // ------------------------------------------------------------------ 查询

    @Transactional(readOnly = true)
    public List<PenView> penViews() {
        return penService.listPenViews();
    }

    @Transactional(readOnly = true)
    public List<HoldingRecord> feedingRecords(Long cattleId) {
        return holdingRecordRepository.findByCattleIdOrderByRecordDateDescIdDesc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<HealthRecord> healthRecords(Long cattleId) {
        return healthRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<WeightRecord> weightRecords(Long cattleId) {
        return weightRecordRepository.findByCattleIdOrderByRecordTimeDescIdDesc(cattleId);
    }

    @Transactional(readOnly = true)
    public List<HealthRecord> recentHealthRecords() {
        return healthRecordRepository.findAllByOrderByRecordTimeDesc().stream().limit(50).toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal totalCost(Long cattleId) {
        BigDecimal cost = holdingRecordRepository.sumTotalCostByCattle(cattleId);
        return cost == null ? BigDecimal.ZERO : cost;
    }

    @Transactional(readOnly = true)
    public long holdingDays(Cattle cattle) {
        LocalDateTime end = LocalDateTime.now();
        if (cattle.getStatus() == CattleStatus.SLAUGHTERED) {
            end = cattle.getUpdatedAt() == null ? LocalDateTime.now() : cattle.getUpdatedAt();
        }
        if (cattle.getArrivalTime() == null) {
            return 0;
        }
        return Math.max(0, java.time.Duration.between(cattle.getArrivalTime(), end).toDays());
    }

    // ------------------------------------------------------------------ 写入

    @Transactional
    public HoldingRecord addFeeding(HoldingRecordForm form) {
        Cattle cattle = requireAlive(form.getCattleId());
        LocalDate date = form.getRecordDate() == null ? LocalDate.now() : form.getRecordDate();
        validateDate(cattle, date);
        if (form.getFeedCost() == null || form.getCareCost() == null) {
            throw new BusinessException("饲料费用与看护费用必须填写");
        }
        HoldingRecord record = new HoldingRecord();
        record.setCattle(cattle);
        record.setPen(cattle.getPen());
        record.setRecordKind(HoldingRecordKind.FEEDING);
        record.setRecordDate(date);
        record.setFeedType(form.getFeedType());
        record.setFeedKg(form.getFeedKg() == null ? BigDecimal.ZERO : form.getFeedKg());
        record.setFeedCost(form.getFeedCost());
        record.setCareCost(form.getCareCost());
        record.setOtherCost(form.getOtherCost() == null ? BigDecimal.ZERO : form.getOtherCost());
        record.setNote(form.getNote());
        return holdingRecordRepository.save(record);
    }

    @Transactional
    public HealthRecord addHealth(HealthRecordForm form) {
        Cattle cattle = requireAlive(form.getCattleId());
        LocalDateTime time = form.getRecordTime() == null ? LocalDateTime.now() : form.getRecordTime();
        if (time.isBefore(cattle.getArrivalTime())) {
            throw new BusinessException("健康记录时间不能早于入场时间");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("健康记录时间不能晚于当前时间");
        }
        HealthRecord record = new HealthRecord();
        record.setCattle(cattle);
        record.setRecordTime(time);
        record.setRecordType(form.getRecordType() == null ? HealthRecordType.ROUTINE : form.getRecordType());
        record.setTemperature(form.getTemperature());
        record.setConditionDesc(form.getConditionDesc());
        record.setHandler(form.getHandler());
        record.setNote(form.getNote());
        return healthRecordRepository.save(record);
    }

    @Transactional
    public WeightRecord addWeight(WeightRecordForm form) {
        Cattle cattle = requireAlive(form.getCattleId());
        LocalDateTime time = form.getRecordTime() == null ? LocalDateTime.now() : form.getRecordTime();
        if (time.isBefore(cattle.getArrivalTime())) {
            throw new BusinessException("称重时间不能早于入场时间");
        }
        if (time.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new BusinessException("称重时间不能晚于当前时间");
        }
        if (form.getWeightKg() == null || form.getWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("体重必须大于 0");
        }
        WeightRecord record = new WeightRecord();
        record.setCattle(cattle);
        record.setRecordTime(time);
        record.setWeightKg(form.getWeightKg());
        record.setSource(form.getSource() == null ? com.chmsts.enums.WeightSource.ROUTINE : form.getSource());
        record.setNote(form.getNote());
        WeightRecord saved = weightRecordRepository.save(record);

        // 同步当前体重
        cattle.setCurrentWeight(form.getWeightKg());
        cattleRepository.save(cattle);
        return saved;
    }

    /**
     * 隔离观察登记：写健康记录并切换到 QUARANTINED（在栏蓄养 → 隔离观察）。
     */
    @Transactional
    public Cattle registerQuarantine(Long cattleId, String reason, String operator) {
        Cattle cattle = requireAlive(cattleId);
        if (cattle.getStatus() != CattleStatus.HOLDING) {
            throw new BusinessException("只有「在栏蓄养」状态的黄牛可以登记隔离观察，当前状态："
                    + cattle.getStatus().getLabel());
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("请填写隔离观察原因");
        }
        cattleStatusService.changeStatus(cattle, CattleStatus.QUARANTINED, reason, operator);

        HealthRecord record = new HealthRecord();
        record.setCattle(cattle);
        record.setRecordTime(LocalDateTime.now());
        record.setRecordType(HealthRecordType.QUARANTINE);
        record.setConditionDesc("转隔离观察：" + reason);
        record.setHandler(operator == null ? "蓄养员" : operator);
        healthRecordRepository.save(record);
        return cattle;
    }

    // ------------------------------------------------------------------ 内部

    private Cattle requireAlive(Long cattleId) {
        Cattle cattle = cattleRepository.findById(cattleId)
                .orElseThrow(() -> new com.chmsts.exception.ResourceNotFoundException("黄牛不存在：" + cattleId));
        if (!cattle.isAlive()) {
            throw new BusinessException("黄牛 " + cattle.getCattleNo() + " 已屠宰，不能再登记蓄养类记录");
        }
        return cattle;
    }

    private void validateDate(Cattle cattle, LocalDate date) {
        if (date.isBefore(cattle.getArrivalTime().toLocalDate())) {
            throw new BusinessException("记录日期不能早于入场日期（" + cattle.getArrivalTime().toLocalDate() + "）");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new BusinessException("记录日期不能晚于今天");
        }
    }
}
