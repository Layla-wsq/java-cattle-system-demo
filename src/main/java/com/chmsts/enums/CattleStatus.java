package com.chmsts.enums;

import lombok.Getter;

import java.util.EnumSet;
import java.util.Set;

/**
 * 黄牛业务状态。
 *
 * <p>状态机的**唯一权威定义**在此枚举内，Service 层只能通过 {@link #canTransitionTo(CattleStatus)} 校验，
 * 不得在别处另写一套判断。</p>
 */
@Getter
public enum CattleStatus {

    /** 在栏蓄养 */
    HOLDING("在栏蓄养", "success"),
    /** 隔离观察 */
    QUARANTINED("隔离观察", "warning"),
    /** 留种繁育 */
    RESERVED_FOR_BREEDING("留种繁育", "info"),
    /** 待屠宰 */
    PENDING_SLAUGHTER("待屠宰", "primary"),
    /** 已屠宰 */
    SLAUGHTERED("已屠宰", "secondary");

    private final String label;
    /** Bootstrap 语义色，用于状态标签 */
    private final String color;

    CattleStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    /**
     * 本状态允许转换到的目标状态集合（仅 7 条合法边）。
     */
    public Set<CattleStatus> allowedTargets() {
        return switch (this) {
            case HOLDING -> EnumSet.of(QUARANTINED, RESERVED_FOR_BREEDING, PENDING_SLAUGHTER);
            case QUARANTINED -> EnumSet.of(HOLDING);
            case RESERVED_FOR_BREEDING -> EnumSet.of(HOLDING);
            case PENDING_SLAUGHTER -> EnumSet.of(HOLDING, SLAUGHTERED);
            case SLAUGHTERED -> EnumSet.noneOf(CattleStatus.class);
        };
    }

    public boolean canTransitionTo(CattleStatus target) {
        return target != null && allowedTargets().contains(target);
    }

    /** 是否仍为活牛（占用栏舍、可登记蓄养记录） */
    public boolean isAlive() {
        return this != SLAUGHTERED;
    }
}
