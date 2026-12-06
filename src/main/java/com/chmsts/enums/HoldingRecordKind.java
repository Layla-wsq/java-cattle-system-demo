package com.chmsts.enums;

import lombok.Getter;

/**
 * 蓄养记录类型。转栏也作为一条 0 成本的蓄养记录留痕，保证"蓄养历史"包含栏舍变化，
 * 同时不影响成本汇总（成本字段为 0）。
 */
@Getter
public enum HoldingRecordKind {

    FEEDING("日常饲喂"),
    TRANSFER("栏舍调整"),
    OTHER("其他登记");

    private final String label;

    HoldingRecordKind(String label) {
        this.label = label;
    }
}
