package com.chmsts.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 新建屠宰计划表单 */
@Getter
@Setter
@NoArgsConstructor
public class SlaughterPlanForm {

    @NotNull(message = "请选择待宰黄牛")
    private Long cattleId;

    @NotNull(message = "计划屠宰时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime planTime;

    /** 关联餐饮商户订单（可选） */
    private Long supplyOrderId;

    @Size(max = 255)
    private String note;
}
