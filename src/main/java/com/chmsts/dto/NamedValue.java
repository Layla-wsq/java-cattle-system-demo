package com.chmsts.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 图表用的名称-数值对 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class NamedValue {
    private String name;
    private double value;
}
