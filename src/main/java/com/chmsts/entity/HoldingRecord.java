package com.chmsts.entity;

import com.chmsts.enums.HoldingRecordKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 蓄养（饲喂）记录。蓄养成本 = Σ饲料费 + Σ看护费 + Σ其他费用。
 */
@Entity
@Table(name = "holding_record")
@Getter
@Setter
@NoArgsConstructor
public class HoldingRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    /** 记录时段所在栏舍（转栏后历史记录保留原栏舍） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "pen_id")
    private Pen pen;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_kind", nullable = false, length = 20)
    private HoldingRecordKind recordKind = HoldingRecordKind.FEEDING;

    @Column(name = "record_date", nullable = false)
    private LocalDate recordDate;

    @Column(name = "feed_type", length = 32)
    private String feedType;

    /** 饲喂量（kg） */
    @Column(name = "feed_kg", precision = 10, scale = 2)
    private BigDecimal feedKg;

    /** 饲料费用（元） */
    @Column(name = "feed_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal feedCost = BigDecimal.ZERO;

    /** 看护费用（元） */
    @Column(name = "care_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal careCost = BigDecimal.ZERO;

    /** 其他登记费用（元） */
    @Column(name = "other_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal otherCost = BigDecimal.ZERO;

    @Column(name = "note", length = 255)
    private String note;

    public BigDecimal totalCost() {
        return feedCost.add(careCost).add(otherCost);
    }
}
