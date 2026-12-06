package com.chmsts.enums;

import lombok.Getter;

/**
 * 肉品配送状态。<b>独立于 {@link CattleStatus}</b>，两者不得混用。
 */
@Getter
public enum MeatStatus {

    SPLIT("已分割待出库", "secondary"),
    DISPATCHED("配送中", "primary"),
    SIGNED("已签收", "success"),
    SERVED("已上桌", "dark");

    private final String label;
    private final String color;

    MeatStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }
}
