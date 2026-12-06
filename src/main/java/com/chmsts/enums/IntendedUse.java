package com.chmsts.enums;

import lombok.Getter;

/** 预定用途（经营者分流意向） */
@Getter
public enum IntendedUse {

    HOLDING("继续蓄养"),
    QUARANTINE("隔离观察"),
    BREEDING("留种繁育"),
    SLAUGHTER("安排屠宰");

    private final String label;

    IntendedUse(String label) {
        this.label = label;
    }

    /** 该用途对应的目标状态；隔离观察与留种需要走状态转换。 */
    public CattleStatus targetStatus() {
        return switch (this) {
            case HOLDING -> CattleStatus.HOLDING;
            case QUARANTINE -> CattleStatus.QUARANTINED;
            case BREEDING -> CattleStatus.RESERVED_FOR_BREEDING;
            case SLAUGHTER -> CattleStatus.PENDING_SLAUGHTER;
        };
    }
}
