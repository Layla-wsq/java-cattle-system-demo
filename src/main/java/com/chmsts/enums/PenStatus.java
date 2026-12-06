package com.chmsts.enums;

import lombok.Getter;

/** 栏舍状态 */
@Getter
public enum PenStatus {

    ENABLED("启用"),
    DISABLED("停用");

    private final String label;

    PenStatus(String label) {
        this.label = label;
    }
}
