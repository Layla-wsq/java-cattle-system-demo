package com.chmsts.dto;

import com.chmsts.enums.CattleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 用途分流 / 状态转换表单 */
@Getter
@Setter
@NoArgsConstructor
public class StatusChangeForm {

    @NotNull(message = "请选择黄牛")
    private Long cattleId;

    @NotNull(message = "请选择目标状态")
    private CattleStatus targetStatus;

    @Size(max = 255, message = "原因过长")
    private String reason;

    @Size(max = 32)
    private String operator = "经营者";
}
