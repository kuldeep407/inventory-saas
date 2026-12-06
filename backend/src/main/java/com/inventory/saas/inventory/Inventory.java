package com.inventory.saas.inventory;

import com.inventory.saas.common.BaseEntity;
import com.inventory.saas.company.Company;
import com.inventory.saas.product.Product;
import com.inventory.saas.warehouse.Warehouse;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "inventories",
        uniqueConstraints = @UniqueConstraint(name = "uq_company_product_warehouse",
                columnNames = {"company_id", "product_id", "warehouse_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Inventory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(nullable = false)
    @Builder.Default
    private Integer quantity = 0;

    @Column(name = "reserved_quantity", nullable = false)
    @Builder.Default
    private Integer reservedQuantity = 0;

    public int getAvailableQuantity() {
        return Math.max(0, quantity - (reservedQuantity != null ? reservedQuantity : 0));
    }
}

