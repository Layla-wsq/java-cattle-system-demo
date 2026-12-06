package com.chmsts.enums;

import lombok.Getter;

/**
 * 潮汕牛肉火锅常用分割部位。顺序即展示顺序。
 */
@Getter
public enum MeatCut {

    DIAOLONG("吊龙"),
    SHIBING("匙柄"),
    SHIREN("匙仁"),
    NENROU("嫩肉"),
    WUHUA_ZHI("五花趾"),
    SANHUA_ZHI("三花趾"),
    XIONGKOU_LAO("胸口朥"),
    NIUNAN("牛腩"),
    OTHER("其他肉品");

    private final String label;

    MeatCut(String label) {
        this.label = label;
    }
}
