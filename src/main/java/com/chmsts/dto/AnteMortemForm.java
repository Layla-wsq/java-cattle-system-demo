package com.chmsts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 宰前检查登记 */
@Getter
@Setter
@NoArgsConstructor
public class AnteMortemForm {

    /**
     * 屠宰记录主键。由表单隐藏域或 URL 路径提供，不参与前端校验——
     * 若在这里加 @NotNull，页面未提交时会被 JSR-303 拦下并显示"不能为null"。
     */
    private Long recordId;

    @NotBlank(message = "请填写宰前检查结论")
    @Size(max = 128)
    private String result = "宰前健康检查合格，准予屠宰";

    @NotBlank(message = "请填写检查人")
    @Size(max = 32)
    private String inspector = "屠宰检验员";

    @NotNull(message = "检查时间不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime anteMortemTime = LocalDateTime.now().withSecond(0).withNano(0);
}
