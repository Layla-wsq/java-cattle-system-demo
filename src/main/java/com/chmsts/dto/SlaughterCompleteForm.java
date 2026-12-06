package com.chmsts.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 屠宰完成登记 */
@Getter
@Setter
@NoArgsConstructor
public class SlaughterCompleteForm {

    /**
     * 屠宰记录主键。由表单隐藏域或 URL 路径提供，不参与前端校验，
     * 避免页面未提交该字段时被 JSR-303 拦成"不能为null"。
     */
    private Long recordId;

    @NotNull(message = "实际屠宰时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime slaughterTime = LocalDateTime.now().withSecond(0).withNano(0);

    @NotNull(message = "胴体重量不能为空")
    @DecimalMin(value = "50.00", message = "胴体重量异常")
    @DecimalMax(value = "800.00", message = "胴体重量异常")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal carcassWeight;

    @Size(max = 32)
    private String operator = "屠宰班组长";

    @Size(max = 255)
    private String note;
}
