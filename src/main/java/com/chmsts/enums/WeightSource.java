package com.chmsts.enums;

import lombok.Getter;

/** 体重记录来源 */
@Getter
public enum WeightSource {

    INTAKE("入场称重"),
    ROUTINE("例行称重"),
    PRE_SLAUGHTER("宰前称重");

    private final String label;

    WeightSource(String label) {
        this.label = label;
    }
}
