package com.chmsts.service;

import com.chmsts.entity.Cattle;
import com.chmsts.entity.CattleStatusLog;
import com.chmsts.enums.CattleStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.CattleStatusLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 牛只状态机 —— 系统中<b>唯一</b>允许修改 {@link Cattle#getStatus()} 的地方。
 *
 * <p>合法转换共 7 条，定义在 {@link CattleStatus#allowedTargets()}；每次变更写入
 * {@code cattle_status_log}（时间 + 原因 + 操作人）。</p>
 */
@Service
public class CattleStatusService {

    private final CattleRepository cattleRepository;
    private final CattleStatusLogRepository statusLogRepository;

    public CattleStatusService(CattleRepository cattleRepository,
                               CattleStatusLogRepository statusLogRepository) {
        this.cattleRepository = cattleRepository;
        this.statusLogRepository = statusLogRepository;
    }

    @Transactional(readOnly = true)
    public Cattle requireCattle(Long cattleId) {
        return cattleRepository.findById(cattleId)
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", cattleId));
    }

    /**
     * 执行一次状态转换。
     *
     * @param target   目标状态
     * @param reason   变更原因（必填，会写入留痕）
     * @param operator 操作人
     */
    @Transactional
    public Cattle changeStatus(Long cattleId, CattleStatus target, String reason, String operator) {
        Cattle cattle = requireCattle(cattleId);
        return changeStatus(cattle, target, reason, operator);
    }

    @Transactional
    public Cattle changeStatus(Cattle cattle, CattleStatus target, String reason, String operator) {
        CattleStatus current = cattle.getStatus();
        if (current == target) {
            throw new BusinessException("黄牛 " + cattle.getCattleNo() + " 已处于「" + target.getLabel() + "」状态");
        }
        if (!current.canTransitionTo(target)) {
            throw new BusinessException(String.format(
                    "非法状态转换：%s（%s）→ %s（%s）。当前状态只允许转为：%s",
                    current.getLabel(), current.name(),
                    target.getLabel(), target.name(),
                    current.allowedTargets().isEmpty() ? "无（终态）"
                            : current.allowedTargets().stream().map(CattleStatus::getLabel).toList()));
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("状态变更必须填写变更原因");
        }
        applyAndLog(cattle, current, target, reason, operator);
        return cattleRepository.save(cattle);
    }

    /**
     * 内部使用：屠宰完成时由屠宰服务调用，跳过通用原因校验（原因由屠宰记录提供）。
     */
    @Transactional
    public Cattle forceStatus(Cattle cattle, CattleStatus target, String reason, String operator) {
        CattleStatus current = cattle.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new BusinessException(String.format("非法状态转换：%s → %s", current.getLabel(), target.getLabel()));
        }
        applyAndLog(cattle, current, target, reason, operator);
        return cattleRepository.save(cattle);
    }

    private void applyAndLog(Cattle cattle, CattleStatus from, CattleStatus to, String reason, String operator) {
        LocalDateTime now = LocalDateTime.now();
        cattle.setStatus(to);
        // 已屠宰 → 释放栏舍，不再占用容量
        if (to == CattleStatus.SLAUGHTERED) {
            cattle.setPen(null);
        }
        CattleStatusLog log = new CattleStatusLog();
        log.setCattle(cattle);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setChangeTime(now);
        log.setReason(reason);
        log.setOperator(operator == null || operator.isBlank() ? "经营者" : operator);
        statusLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<CattleStatusLog> logsOf(Long cattleId) {
        return statusLogRepository.findByCattleIdOrderByChangeTimeAscIdAsc(cattleId);
    }

    /** 是否可执行该转换（用于界面禁用不可用按钮） */
    public boolean canTransition(Cattle cattle, CattleStatus target) {
        return cattle.getStatus().canTransitionTo(target);
    }
}
