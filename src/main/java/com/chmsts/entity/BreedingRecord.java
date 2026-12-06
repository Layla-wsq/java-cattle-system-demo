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

import java.time.LocalDate;

/**
 * 留种记录（V0.1 仅登记经营决策，不做遗传分析）。
 */
@Entity
@Table(name = "breeding_record")
@Getter
@Setter
@NoArgsConstructor
public class BreedingRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    @Column(name = "decision_date", nullable = false)
    private LocalDate decisionDate;

    @Column(name = "reason", length = 255)
    private String reason;

    /** 种用评价备注 */
    @Column(name = "evaluation", length = 255)
    private String evaluation;

    /** 计划配种对象 */
    @Column(name = "planned_mate", length = 64)
    private String plannedMate;

    @Column(name = "follow_up_note", length = 255)
    private String followUpNote;

    @Column(name = "operator", length = 32)
    private String operator;
}
