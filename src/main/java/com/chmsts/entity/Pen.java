package com.chmsts.entity;

import com.chmsts.enums.PenStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 栏舍 */
@Entity
@Table(name = "pen")
@Getter
@Setter
@NoArgsConstructor
public class Pen extends BaseEntity {

    @Column(name = "pen_no", nullable = false, unique = true, length = 32)
    private String penNo;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    /** 最大容量（头） */
    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Column(name = "location", length = 64)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PenStatus status = PenStatus.ENABLED;

    @Column(name = "note", length = 255)
    private String note;
}
