package com.chmsts.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 每日饲喂 / 蓄养记录表单 */
@Getter
@Setter
@NoArgsConstructor
public class HoldingRecordForm {

    @NotNull(message = "请选择黄牛")
    private Long cattleId;

    @NotNull(message = "记录日期不能为空")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate recordDate = LocalDate.now();

    @Size(max = 32, message = "饲料类型过长")
    private String feedType = "青贮+精料";

    @DecimalMin(value = "0.00", message = "饲喂量不能为负")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal feedKg;

    @NotNull(message = "饲料费用不能为空")
    @DecimalMin(value = "0.00", message = "饲料费用不能为负")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal feedCost;

    @NotNull(message = "看护费用不能为空")
    @DecimalMin(value = "0.00", message = "看护费用不能为负")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal careCost;

    @DecimalMin(value = "0.00", message = "其他费用不能为负")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal otherCost = BigDecimal.ZERO;

    @Size(max = 255, message = "备注过长")
    private String note;
}
