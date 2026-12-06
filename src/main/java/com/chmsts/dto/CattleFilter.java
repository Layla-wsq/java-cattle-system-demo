package com.chmsts.dto;

import com.chmsts.enums.CattleStatus;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 黄牛列表筛选条件（全部可选） */
@Getter
@Setter
public class CattleFilter {

    private String keyword;
    private String originProvince;
    private String breed;
    private CattleStatus status;
    private Long penId;
    private Long transportBatchId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate arrivalFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate arrivalTo;
}
