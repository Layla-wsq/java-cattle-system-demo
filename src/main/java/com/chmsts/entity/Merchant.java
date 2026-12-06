package com.chmsts.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 餐饮商户（虚构名称） */
@Entity
@Table(name = "merchant")
@Getter
@Setter
@NoArgsConstructor
public class Merchant extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "contact_name", length = 32)
    private String contactName;

    @Column(name = "phone", length = 32)
    private String phone;

    @Column(name = "address", length = 128)
    private String address;

    /** 业态：牛肉火锅店 / 牛肉档 / 生鲜配送 */
    @Column(name = "category", length = 32)
    private String category;

    @Column(name = "note", length = 255)
    private String note;
}
