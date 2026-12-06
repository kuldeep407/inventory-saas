package com.inventory.saas.warehouse;

import com.inventory.saas.common.BaseEntity;
import com.inventory.saas.company.Company;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "warehouses",
        uniqueConstraints = @UniqueConstraint(name = "uq_company_warehouse_code", columnNames = {"company_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Warehouse extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String country;

    @Column(name = "manager_name", length = 100)
    private String managerName;

    @Column
    @Builder.Default
    private Integer capacity = 10000;

    @Column(length = 20)
    @Builder.Default
    private String status = "ACTIVE";
}

