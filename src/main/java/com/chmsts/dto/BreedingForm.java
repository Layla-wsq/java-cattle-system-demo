package com.chmsts.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 留种登记表单 */
@Getter
@Setter
@NoArgsConstructor
public class BreedingForm {

    @NotNull(message = "请选择黄牛")
    private Long cattleId;

    @NotNull(message = "留种决定日期不能为空")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate decisionDate = LocalDate.now();

    @Size(max = 255, message = "留种原因过长")
    private String reason;

    @Size(max = 255, message = "种用评价过长")
    private String evaluation;

    @Size(max = 64, message = "配种对象过长")
    private String plannedMate;

    @Size(max = 255, message = "后续管理备注过长")
    private String followUpNote;

    @Size(max = 32)
    private String operator = "经营者";
}
