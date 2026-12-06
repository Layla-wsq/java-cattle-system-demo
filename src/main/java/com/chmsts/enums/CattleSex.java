package com.chmsts.enums;

import lombok.Getter;

/** 性别 */
@Getter
public enum CattleSex {
    MALE("公牛"),
    FEMALE("母牛");

    private final String label;

    CattleSex(String label) {
        this.label = label;
    }
}
