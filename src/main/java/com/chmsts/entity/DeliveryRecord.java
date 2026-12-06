package com.chmsts.entity;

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

import java.time.LocalDateTime;

/**
 * 配送记录：一条肉品批次对应一条配送记录。
 * 时间链必须满足 分割 ≤ 出库 ≤ 配送 ≤ 签收 ≤ 上桌。
 */
@Entity
@Table(name = "delivery_record")
@Getter
@Setter
@NoArgsConstructor
public class DeliveryRecord extends BaseEntity {

    @Column(name = "delivery_no", nullable = false, unique = true, length = 40)
    private String deliveryNo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "meat_batch_id", nullable = false)
    private MeatBatch meatBatch;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false)
    private Merchant merchant;

    /** 配送发出时间 */
    @Column(name = "dispatch_time")
    private LocalDateTime dispatchTime;

    /** 商户签收时间 */
    @Column(name = "signed_time")
    private LocalDateTime signedTime;

    /** 上桌时间（可选，不得用签收时间代替） */
    @Column(name = "served_time")
    private LocalDateTime servedTime;

    @Column(name = "receiver_name", length = 32)
    private String receiverName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MeatStatus status = MeatStatus.SPLIT;

    @Column(name = "remark", length = 255)
    private String remark;
}
