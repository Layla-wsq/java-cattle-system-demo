package com.chmsts.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 黄牛详情页时间轴节点 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class TimelineItem {

    private LocalDateTime time;
    /** 分类：入场 / 蓄养 / 健康 / 体重 / 状态 / 屠宰 / 分割 / 配送 / 留种 */
    private String category;
    private String title;
    private String detail;
    /** Bootstrap 语义色 */
    private String color;

    public String getTimeText() {
        return time == null ? "—" : time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }
}
