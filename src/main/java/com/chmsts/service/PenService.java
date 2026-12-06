package com.chmsts.service;

import com.chmsts.dto.PenView;
import com.chmsts.entity.Cattle;
import com.chmsts.entity.HoldingRecord;
import com.chmsts.entity.Pen;
import com.chmsts.enums.HoldingRecordKind;
import com.chmsts.enums.PenStatus;
import com.chmsts.exception.BusinessException;
import com.chmsts.exception.ResourceNotFoundException;
import com.chmsts.repository.CattleRepository;
import com.chmsts.repository.HoldingRecordRepository;
import com.chmsts.repository.PenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 栏舍管理：容量统计、牛只分配与转栏。容量约束在此统一校验。
 */
@Service
public class PenService {

    private final PenRepository penRepository;
    private final CattleRepository cattleRepository;
    private final HoldingRecordRepository holdingRecordRepository;

    public PenService(PenRepository penRepository, CattleRepository cattleRepository,
                      HoldingRecordRepository holdingRecordRepository) {
        this.penRepository = penRepository;
        this.cattleRepository = cattleRepository;
        this.holdingRecordRepository = holdingRecordRepository;
    }

    @Transactional(readOnly = true)
    public List<Pen> findAll() {
        return penRepository.findAllByOrderByPenNoAsc();
    }

    @Transactional(readOnly = true)
    public Pen requirePen(Long penId) {
        return penRepository.findById(penId).orElseThrow(() -> ResourceNotFoundException.of("栏舍", penId));
    }

    /** 栏舍视图列表（含占用与在栏牛只） */
    @Transactional(readOnly = true)
    public List<PenView> listPenViews() {
        List<Pen> pens = penRepository.findAllByOrderByPenNoAsc();
        Map<Long, Long> occupancy = occupancyMap();
        List<PenView> views = new ArrayList<>();
        for (Pen pen : pens) {
            PenView view = new PenView();
            view.setPen(pen);
            view.setOccupancy(occupancy.getOrDefault(pen.getId(), 0L));
            view.setCattle(cattleRepository.findByPenIdAndStatusNotOrderByCattleNoAsc(
                    pen.getId(), com.chmsts.enums.CattleStatus.SLAUGHTERED));
            views.add(view);
        }
        return views;
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> occupancyMap() {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : penRepository.countOccupancyPerPen()) {
            map.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }

    @Transactional(readOnly = true)
    public long occupancyOf(Long penId) {
        return penRepository.countOccupancy(penId);
    }

    /** 校验目标栏舍是否可再容纳一头牛（excludeCattleId 用于转栏时排除自身） */
    @Transactional(readOnly = true)
    public void ensureCapacity(Pen pen, Long excludeCattleId) {
        if (pen == null) {
            return;
        }
        if (pen.getStatus() == PenStatus.DISABLED) {
            throw new BusinessException("栏舍 " + pen.getPenNo() + " 已停用，不能分配黄牛");
        }
        long occupied = excludeCattleId == null
                ? penRepository.countOccupancy(pen.getId())
                : penRepository.countOccupancyExcluding(pen.getId(), excludeCattleId);
        int capacity = pen.getCapacity() == null ? 0 : pen.getCapacity();
        if (occupied >= capacity) {
            throw new BusinessException(String.format("栏舍 %s 已满（%d/%d），无法再分配黄牛",
                    pen.getPenNo(), occupied, capacity));
        }
    }

    @Transactional
    public Cattle assignPen(Long cattleId, Long penId, String note) {
        Cattle cattle = cattleRepository.findById(cattleId)
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", cattleId));
        if (!cattle.isAlive()) {
            throw new BusinessException("黄牛 " + cattle.getCattleNo() + " 已屠宰，不能分配栏舍");
        }
        Pen target = penId == null ? null : requirePen(penId);
        if (target != null) {
            ensureCapacity(target, cattle.getId());
        }
        cattle.setPen(target);
        return cattleRepository.save(cattle);
    }

    /** 转栏：更新当前栏舍并按"栏舍调整"写入一条 0 成本蓄养记录 */
    @Transactional
    public Cattle transfer(Long cattleId, Long targetPenId, String note) {
        Cattle cattle = cattleRepository.findById(cattleId)
                .orElseThrow(() -> ResourceNotFoundException.of("黄牛", cattleId));
        if (!cattle.isAlive()) {
            throw new BusinessException("黄牛 " + cattle.getCattleNo() + " 已屠宰，不能转栏");
        }
        Pen target = requirePen(targetPenId);
        if (cattle.getPen() != null && cattle.getPen().getId().equals(target.getId())) {
            throw new BusinessException("该黄牛已在栏舍 " + target.getPenNo() + " 中");
        }
        ensureCapacity(target, cattle.getId());

        String fromPen = cattle.getPen() == null ? "（未分配）" : cattle.getPen().getPenNo();
        cattle.setPen(target);
        cattleRepository.save(cattle);

        HoldingRecord record = new HoldingRecord();
        record.setCattle(cattle);
        record.setPen(target);
        record.setRecordKind(HoldingRecordKind.TRANSFER);
        record.setRecordDate(LocalDate.now());
        record.setFeedType("转栏登记");
        record.setFeedKg(BigDecimal.ZERO);
        record.setFeedCost(BigDecimal.ZERO);
        record.setCareCost(BigDecimal.ZERO);
        record.setOtherCost(BigDecimal.ZERO);
        record.setNote("转栏：" + fromPen + " → " + target.getPenNo()
                + (note == null || note.isBlank() ? "" : "；" + note));
        holdingRecordRepository.save(record);
        return cattle;
    }
}
