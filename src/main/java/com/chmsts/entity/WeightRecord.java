package com.chmsts.entity;

import com.chmsts.enums.WeightSource;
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

/** 体重记录 */
@Entity
@Table(name = "weight_record")
@Getter
@Setter
@NoArgsConstructor
public class WeightRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    @Column(name = "record_time", nullable = false)
    private LocalDateTime recordTime;

    @Column(name = "weight_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal weightKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private WeightSource source = WeightSource.ROUTINE;

    @Column(name = "note", length = 255)
    private String note;
}
