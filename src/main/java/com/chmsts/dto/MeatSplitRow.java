package com.chmsts.dto;

import com.chmsts.enums.MeatCut;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** 单行分割记录（一个部位） */
@Getter
@Setter
@NoArgsConstructor
public class MeatSplitRow {

    private MeatCut cutType;

    /** 该部位分割重量（kg），留空或 0 表示本次不产出该部位 */
    private BigDecimal weightKg;

    /** 指定供货商户（可选） */
    private Long merchantId;

    /** 模拟单价（元/kg），留空则按部位默认值 */
    private BigDecimal unitPrice;

    public MeatSplitRow(MeatCut cutType) {
        this.cutType = cutType;
    }

    public boolean hasWeight() {
        return weightKg != null && weightKg.compareTo(BigDecimal.ZERO) > 0;
    }
}
