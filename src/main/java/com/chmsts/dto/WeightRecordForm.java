package com.chmsts.dto;

import com.chmsts.enums.WeightSource;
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

/** 体重记录表单 */
@Getter
@Setter
@NoArgsConstructor
public class WeightRecordForm {

    @NotNull(message = "请选择黄牛")
    private Long cattleId;

    @NotNull(message = "称重时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime recordTime = LocalDateTime.now().withSecond(0).withNano(0);

    @NotNull(message = "体重不能为空")
    @DecimalMin(value = "50.00", message = "体重不得低于 50kg")
    @DecimalMax(value = "1200.00", message = "体重不得超过 1200kg")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal weightKg;

    @NotNull(message = "请选择称重来源")
    private WeightSource source = WeightSource.ROUTINE;

    @Size(max = 255)
    private String note;
}
