package com.chmsts.dto;

import com.chmsts.enums.MeatCut;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** 订单明细行 */
@Getter
@Setter
@NoArgsConstructor
public class OrderItemRow {

    private MeatCut cutType;

    @DecimalMin(value = "0.00", message = "需求重量不能为负")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal demandWeight;

    public OrderItemRow(MeatCut cutType) {
        this.cutType = cutType;
    }

    public boolean hasDemand() {
        return demandWeight != null && demandWeight.compareTo(BigDecimal.ZERO) > 0;
    }
}
