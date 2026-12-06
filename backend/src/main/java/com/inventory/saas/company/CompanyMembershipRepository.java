package com.inventory.saas.company;

import com.inventory.saas.user.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CompanyMembershipRepository extends JpaRepository<CompanyMembership, UUID> {
    Optional<CompanyMembership> findByCompanyIdAndUserId(UUID companyId, UUID userId);
    List<CompanyMembership> findByUserId(UUID userId);
    List<CompanyMembership> findByCompanyId(UUID companyId);

    @Query("SELECT COUNT(cm) FROM CompanyMembership cm JOIN cm.user u " +
            "WHERE cm.company.id = :companyId AND cm.role = :role AND u.isActive = true")
    long countActiveByCompanyIdAndRole(@Param("companyId") UUID companyId, @Param("role") Role role);

    @Query("SELECT cm FROM CompanyMembership cm JOIN FETCH cm.company WHERE cm.user.id = :userId")
    List<CompanyMembership> findAllWithCompanyByUserId(@Param("userId") UUID userId);

    @Query("SELECT cm FROM CompanyMembership cm JOIN FETCH cm.user WHERE cm.company.id = :companyId")
    List<CompanyMembership> findAllWithUserByCompanyId(@Param("companyId") UUID companyId);
}

