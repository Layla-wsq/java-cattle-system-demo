package com.chmsts.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 经营总览统计数据。全部由数据库真实记录聚合得出（见 DashboardService），
 * 页面不硬编码任何业务数值。
 */
@Getter
@Setter
@NoArgsConstructor
public class DashboardStats {

    // ---- 顶部指标卡 ----
    private long totalCattle;
    private long holdingCount;
    private long quarantinedCount;
    private long breedingCount;
    private long pendingSlaughterCount;
    private long slaughteredCount;

    private long todayArrivalCount;
    private long todaySlaughterCount;
    private long pendingDeliveryCount;
    private long nearLimitCount;
    private long overdueCount;

    private long penCount;
    private long penCapacity;
    private long penOccupancy;

    private BigDecimal totalHoldingCost = BigDecimal.ZERO;
    private BigDecimal totalPurchaseAmount = BigDecimal.ZERO;
    private BigDecimal totalMeatWeight = BigDecimal.ZERO;
    private double avgHoldingDays;

    private long todayHoldingCost;

    // ---- 图表 ----
    private List<NamedValue> statusDistribution = new ArrayList<>();
    private List<NamedValue> originDistribution = new ArrayList<>();
    private List<NamedValue> destinationDistribution = new ArrayList<>();
    private List<NamedValue> cutDistribution = new ArrayList<>();
    private TrendSeries weeklyTrend = new TrendSeries();
    private List<NamedValue> costTrend = new ArrayList<>();

    // ---- 待办与预警 ----
    private List<TodoItem> todos = new ArrayList<>();
    private List<TodoItem> alerts = new ArrayList<>();

    /** 栏舍占用率（0-100） */
    public double getPenUsagePercent() {
        return penCapacity <= 0 ? 0 : Math.round(penOccupancy * 1000.0 / penCapacity) / 10.0;
    }
}
