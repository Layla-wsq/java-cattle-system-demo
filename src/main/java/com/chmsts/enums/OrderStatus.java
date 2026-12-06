package com.chmsts.enums;

import lombok.Getter;

/** 餐饮商户供货订单状态 */
@Getter
public enum OrderStatus {

    CREATED("已创建", "secondary"),
    CONFIRMED("已确认", "primary"),
    FULFILLED("已履约", "success"),
    CANCELLED("已取消", "dark");

    private final String label;
    private final String color;

    OrderStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }
}
