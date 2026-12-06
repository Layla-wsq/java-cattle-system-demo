package com.chmsts.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** 多序列趋势数据 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TrendSeries {
    private List<String> categories = new ArrayList<>();
    private List<Double> seriesA = new ArrayList<>();
    private List<Double> seriesB = new ArrayList<>();
    private String seriesAName;
    private String seriesBName;
}
