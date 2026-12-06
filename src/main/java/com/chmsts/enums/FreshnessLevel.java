package com.chmsts.enums;

import lombok.Getter;

/**
 * 鲜度时效分档。计算规则（任务书 6.7）：
 * <pre>
 *   elapsed &lt;  nearLimit        → 正常
 *   nearLimit &lt;= elapsed &lt; limit → 临近时效上限
 *   elapsed == limit            → 已达到时效上限
 *   elapsed &gt;  limit            → 超出时效目标
 * </pre>
 * <b>四小时仅为经营鲜度指标，不是食品安全判定依据。</b>
 */
@Getter
public enum FreshnessLevel {

    NORMAL("正常", "success"),
    NEAR_LIMIT("临近时效上限", "warning"),
    AT_LIMIT("已达到时效上限", "danger"),
    OVERDUE("超出时效目标", "danger");

    private final String label;
    private final String color;

    FreshnessLevel(String label, String color) {
        this.label = label;
        this.color = color;
    }

    /**
     * @param elapsedMinutes   已过分钟数（向下取整）
     * @param limitMinutes     时效上限（默认 240）
     * @param nearLimitMinutes 临近阈值（默认 180）
     */
    public static FreshnessLevel of(long elapsedMinutes, int limitMinutes, int nearLimitMinutes) {
        if (elapsedMinutes < nearLimitMinutes) {
            return NORMAL;
        }
        if (elapsedMinutes < limitMinutes) {
            return NEAR_LIMIT;
        }
        if (elapsedMinutes == limitMinutes) {
            return AT_LIMIT;
        }
        return OVERDUE;
    }

    /** 是否需要进入预警视图 */
    public boolean isWarning() {
        return this != NORMAL;
    }
}
