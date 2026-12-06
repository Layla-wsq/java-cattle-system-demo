package com.chmsts.dto;

import com.chmsts.enums.HealthRecordType;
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

/** 健康观察记录表单 */
@Getter
@Setter
@NoArgsConstructor
public class HealthRecordForm {

    @NotNull(message = "请选择黄牛")
    private Long cattleId;

    @NotNull(message = "记录时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime recordTime = LocalDateTime.now().withSecond(0).withNano(0);

    @NotNull(message = "请选择记录类型")
    private HealthRecordType recordType = HealthRecordType.ROUTINE;

    @DecimalMin(value = "35.0", message = "体温应在 35℃ 以上")
    @DecimalMax(value = "43.0", message = "体温应在 43℃ 以下")
    @Digits(integer = 2, fraction = 1)
    private BigDecimal temperature;

    @Size(max = 255, message = "状况描述过长")
    private String conditionDesc;

    @Size(max = 32)
    private String handler = "蓄养员";

    @Size(max = 255)
    private String note;
}
