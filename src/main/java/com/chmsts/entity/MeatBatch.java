package com.chmsts.entity;

import com.chmsts.enums.MeatCut;
import com.chmsts.enums.MeatStatus;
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
 * 肉品批次：一头已屠宰黄牛产生多个批次，重量合计不得超过胴体重量。
 */
@Entity
@Table(name = "meat_batch")
@Getter
@Setter
@NoArgsConstructor
public class MeatBatch extends BaseEntity {

    @Column(name = "batch_no", nullable = false, unique = true, length = 40)
    private String batchNo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "slaughter_record_id", nullable = false)
    private SlaughterRecord slaughterRecord;

    @Enumerated(EnumType.STRING)
    @Column(name = "cut_type", nullable = false, length = 32)
    private MeatCut cutType;

    @Column(name = "weight_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal weightKg;

    /** 供应商户 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "merchant_id")
    private Merchant merchant;

    /** 对应订单明细（可选） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "order_item_id")
    private SupplyOrderItem orderItem;

    /** 分割完成时间 */
    @Column(name = "split_time", nullable = false)
    private LocalDateTime splitTime;

    /** 出库时间 */
    @Column(name = "outbound_time")
    private LocalDateTime outboundTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MeatStatus status = MeatStatus.SPLIT;

    @Column(name = "note", length = 255)
    private String note;

    /** 单价（元/kg），用于订单金额计算 */
    @Column(name = "unit_price", precision = 10, scale = 2)
    private BigDecimal unitPrice;
}
