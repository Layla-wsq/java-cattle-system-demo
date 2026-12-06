package com.chmsts.entity;

import com.chmsts.enums.CattleSex;
import com.chmsts.enums.CattleStatus;
import com.chmsts.enums.IntendedUse;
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
import java.time.LocalDateTime;

/**
 * 黄牛档案（100 条主体记录）。
 *
 * <p>已屠宰黄牛 {@code pen} 必须为 null（不占用栏舍）。</p>
 */
@Entity
@Table(name = "cattle")
@Getter
@Setter
@NoArgsConstructor
public class Cattle extends BaseEntity {

    /** 系统唯一编号，例如 CHM-2026-0001 */
    @Column(name = "cattle_no", nullable = false, unique = true, length = 32)
    private String cattleNo;

    /** 耳标编号 */
    @Column(name = "ear_tag", nullable = false, unique = true, length = 32)
    private String earTag;

    @Column(name = "breed", nullable = false, length = 32)
    private String breed;

    @Column(name = "origin_province", nullable = false, length = 32)
    private String originProvince;

    @Column(name = "origin_city", nullable = false, length = 32)
    private String originCity;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "transport_batch_id", nullable = false)
    private TransportBatch transportBatch;

    @Enumerated(EnumType.STRING)
    @Column(name = "sex", nullable = false, length = 10)
    private CattleSex sex;

    /** 月龄 */
    @Column(name = "age_months", nullable = false)
    private Integer ageMonths;

    /** 入场体重（kg） */
    @Column(name = "arrival_weight", nullable = false, precision = 10, scale = 2)
    private BigDecimal arrivalWeight;

    /** 当前体重（kg） */
    @Column(name = "current_weight", nullable = false, precision = 10, scale = 2)
    private BigDecimal currentWeight;

    /** 采购金额（元） */
    @Column(name = "purchase_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal purchasePrice;

    @Column(name = "arrival_time", nullable = false)
    private LocalDateTime arrivalTime;

    /** 模拟检疫证明编号，统一 SYN/DEMO 前缀 */
    @Column(name = "quarantine_no", nullable = false, length = 32)
    private String quarantineNo;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "pen_id")
    private Pen pen;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CattleStatus status = CattleStatus.HOLDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "intended_use", nullable = false, length = 32)
    private IntendedUse intendedUse = IntendedUse.HOLDING;

    @Column(name = "remarks", length = 255)
    private String remarks;

    /** 该牛是否已被使用（存在后续业务记录时禁止物理删除） */
    public boolean isAlive() {
        return status != null && status.isAlive();
    }
}
