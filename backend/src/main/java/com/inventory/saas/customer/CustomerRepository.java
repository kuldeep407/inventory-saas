package com.inventory.saas.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    Page<Customer> findByCompanyId(UUID companyId, Pageable pageable);
    List<Customer> findByCompanyId(UUID companyId);
    Optional<Customer> findByCompanyIdAndId(UUID companyId, UUID id);
    long countByCompanyId(UUID companyId);
}

