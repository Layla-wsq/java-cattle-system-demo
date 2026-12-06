package com.chmsts.entity;

import com.chmsts.enums.CattleStatus;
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

/** 状态变更留痕。每一次合法状态转换都必须写一条。 */
@Entity
@Table(name = "cattle_status_log")
@Getter
@Setter
@NoArgsConstructor
public class CattleStatusLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cattle_id", nullable = false)
    private Cattle cattle;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private CattleStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 32)
    private CattleStatus toStatus;

    @Column(name = "change_time", nullable = false)
    private LocalDateTime changeTime;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "operator", length = 32)
    private String operator;
}
