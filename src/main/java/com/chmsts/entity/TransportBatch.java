package com.chmsts.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 外地调运批次：一个供应商可有多个批次，一个批次对应多头黄牛。 */
@Entity
@Table(name = "transport_batch")
@Getter
@Setter
@NoArgsConstructor
public class TransportBatch extends BaseEntity {

    @Column(name = "batch_no", nullable = false, unique = true, length = 32)
    private String batchNo;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "origin_province", nullable = false, length = 32)
    private String originProvince;

    @Column(name = "origin_city", nullable = false, length = 32)
    private String originCity;

    @Column(name = "vehicle_no", length = 32)
    private String vehicleNo;

    /** 发车时间 */
    @Column(name = "depart_time", nullable = false)
    private LocalDateTime departTime;

    /** 到场时间（黄牛入场时间不得早于此时间） */
    @Column(name = "arrive_time", nullable = false)
    private LocalDateTime arriveTime;

    @Column(name = "note", length = 255)
    private String note;
}
