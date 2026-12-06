package com.chmsts.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 首页待办 / 预警条目 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class TodoItem {

    /** INFO / WARNING / DANGER */
    private String level;
    private String title;
    private String detail;
    /** 可点击的处理路径 */
    private String link;
    private String linkText;
}
