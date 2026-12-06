package com.chmsts.dto;

import com.chmsts.enums.CattleSex;
import com.chmsts.enums.IntendedUse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 黄牛新增 / 编辑表单 */
@Getter
@Setter
@NoArgsConstructor
public class CattleForm {

    private Long id;

    @NotBlank(message = "耳标编号不能为空")
    @Size(max = 32, message = "耳标编号过长")
    private String earTag;

    @NotBlank(message = "品种不能为空")
    private String breed;

    @NotBlank(message = "来源省份不能为空")
    private String originProvince;

    @NotBlank(message = "来源地区不能为空")
    private String originCity;

    @NotNull(message = "请选择供应商")
    private Long supplierId;

    @NotNull(message = "请选择调运批次")
    private Long transportBatchId;

    @NotNull(message = "请选择性别")
    private CattleSex sex;

    @NotNull(message = "月龄不能为空")
    @Min(value = 1, message = "月龄必须大于 0")
    @Max(value = 120, message = "月龄不得超过 120")
    private Integer ageMonths;

    @NotNull(message = "入场体重不能为空")
    @DecimalMin(value = "50.00", message = "入场体重不得低于 50kg")
    @DecimalMax(value = "1200.00", message = "入场体重不得超过 1200kg")
    @Digits(integer = 8, fraction = 2, message = "体重格式不正确")
    private BigDecimal arrivalWeight;

    /** 采购金额；留空时按模拟单价自动计算 */
    @DecimalMin(value = "0.00", message = "采购金额不能为负")
    @Digits(integer = 10, fraction = 2, message = "金额格式不正确")
    private BigDecimal purchasePrice;

    @NotNull(message = "入场时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime arrivalTime;

    @NotBlank(message = "检疫证明编号不能为空")
    @Size(max = 32, message = "检疫证明编号过长")
    private String quarantineNo;

    /** 分配栏舍，可为空（入场后再分配） */
    private Long penId;

    @NotNull(message = "请选择预定用途")
    private IntendedUse intendedUse = IntendedUse.HOLDING;

    @Size(max = 255, message = "备注过长")
    private String remarks;
}
