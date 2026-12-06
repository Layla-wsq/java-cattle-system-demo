package com.chmsts.entity;

import com.chmsts.enums.SlaughterStatus;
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
 * 屠宰记录：先建计划（PLANNED），再做宰前检查（ANTE_MORTEM_PASSED），最后确认完成（COMPLETED）。
 *
 * <p>一头黄牛最多一条 COMPLETED 记录；同一头牛同一时间最多一条未取消记录。</p>
 */
@Entity
@Table(name = "slaughter_record")
@Getter
@Setter
@NoArgsConstructor
public class SlaughterRecord extends BaseEntity {

    @Column(name = "record_no", nullable = false, unique = true, length = 32)
    private String recordNo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    /** 可关联餐饮商户订单（可选） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supply_order_id")
    private SupplyOrder supplyOrder;

    /** 计划屠宰时间 */
    @Column(name = "plan_time", nullable = false)
    private LocalDateTime planTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private SlaughterStatus status = SlaughterStatus.PLANNED;

    /** 宰前检查结果 */
    @Column(name = "ante_mortem_result", length = 128)
    private String anteMortemResult;

    @Column(name = "ante_mortem_inspector", length = 32)
    private String anteMortemInspector;

    @Column(name = "ante_mortem_time")
    private LocalDateTime anteMortemTime;

    /** 实际屠宰时间 */
    @Column(name = "slaughter_time")
    private LocalDateTime slaughterTime;

    /** 胴体重量（kg），屠宰完成时登记 */
    @Column(name = "carcass_weight", precision = 10, scale = 2)
    private BigDecimal carcassWeight;

    @Column(name = "operator", length = 32)
    private String operator;

    @Column(name = "note", length = 255)
    private String note;
}
