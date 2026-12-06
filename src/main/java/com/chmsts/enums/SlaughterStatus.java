package com.chmsts.enums;

import lombok.Getter;

/** 屠宰记录状态：计划 → 宰前检查 → 完成 */
@Getter
public enum SlaughterStatus {

    PLANNED("已计划", "secondary"),
    ANTE_MORTEM_PASSED("宰前检查合格", "info"),
    COMPLETED("屠宰完成", "success"),
    CANCELLED("已取消", "dark");

    private final String label;
    private final String color;

    SlaughterStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public boolean isFinished() {
        return this == COMPLETED || this == CANCELLED;
    }
}
