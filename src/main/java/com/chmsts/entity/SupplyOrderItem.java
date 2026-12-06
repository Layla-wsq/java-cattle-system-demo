package com.chmsts.entity;

import com.chmsts.enums.MeatCut;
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

/**
 * 订单明细：商户对某个部位的需求量。肉品批次通过
 * {@link MeatBatch#getOrderItem()} 挂到明细上，形成 订单 → 明细 → 肉品批次 的关联。
 */
@Entity
@Table(name = "supply_order_item")
@Getter
@Setter
@NoArgsConstructor
public class SupplyOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private SupplyOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "cut_type", nullable = false, length = 32)
    private MeatCut cutType;

    /** 需求重量（kg） */
    @Column(name = "demand_weight", nullable = false, precision = 10, scale = 2)
    private BigDecimal demandWeight;

    @Column(name = "note", length = 255)
    private String note;
}
