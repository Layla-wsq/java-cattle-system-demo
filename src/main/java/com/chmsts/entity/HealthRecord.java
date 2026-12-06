package com.chmsts.entity;

import com.chmsts.enums.HealthRecordType;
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

/** 健康观察记录 */
@Entity
@Table(name = "health_record")
@Getter
@Setter
@NoArgsConstructor
public class HealthRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    @Column(name = "record_time", nullable = false)
    private LocalDateTime recordTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_type", nullable = false, length = 20)
    private HealthRecordType recordType = HealthRecordType.ROUTINE;

    /** 体温 ℃，可为空 */
    @Column(name = "temperature", precision = 4, scale = 1)
    private BigDecimal temperature;

    @Column(name = "condition_desc", length = 255)
    private String conditionDesc;

    @Column(name = "handler", length = 32)
    private String handler;

    @Column(name = "note", length = 255)
    private String note;
}
