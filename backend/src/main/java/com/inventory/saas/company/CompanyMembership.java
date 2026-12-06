package com.inventory.saas.company;

import com.inventory.saas.common.BaseEntity;
import com.inventory.saas.user.Role;
import com.inventory.saas.user.User;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "company_memberships",
        uniqueConstraints = @UniqueConstraint(name = "uq_company_user", columnNames = {"company_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyMembership extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;
}

