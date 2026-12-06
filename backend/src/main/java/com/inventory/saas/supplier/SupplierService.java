package com.inventory.saas.supplier;

import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.supplier.dto.SupplierDto;
import com.inventory.saas.supplier.dto.SupplierRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public PageResponse<SupplierDto> getSuppliers(Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Supplier> page = supplierRepository.findByCompanyId(companyId, pageable);
        List<SupplierDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<SupplierDto> getAllSuppliers() {
        UUID companyId = TenantContext.getTenantId();
        return supplierRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SupplierDto getSupplierById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Supplier supplier = supplierRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with ID: " + id));
        return mapToDto(supplier);
    }

    @Transactional
    public SupplierDto createSupplier(SupplierRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Supplier supplier = Supplier.builder()
                .company(company)
                .name(request.getName().trim())
                .contactPerson(request.getContactPerson())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .paymentTerms(request.getPaymentTerms())
                .status(request.getStatus() != null ? request.getStatus().toUpperCase() : "ACTIVE")
                .build();

        supplier = supplierRepository.save(supplier);
        return mapToDto(supplier);
    }

    @Transactional
    public SupplierDto updateSupplier(UUID id, SupplierRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Supplier supplier = supplierRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with ID: " + id));

        supplier.setName(request.getName().trim());
        supplier.setContactPerson(request.getContactPerson());
        supplier.setEmail(request.getEmail());
        supplier.setPhone(request.getPhone());
        supplier.setAddress(request.getAddress());
        supplier.setPaymentTerms(request.getPaymentTerms());
        if (request.getStatus() != null) {
            supplier.setStatus(request.getStatus().toUpperCase());
        }

        supplier = supplierRepository.save(supplier);
        return mapToDto(supplier);
    }

    @Transactional
    public void deleteSupplier(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Supplier supplier = supplierRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with ID: " + id));
        supplierRepository.delete(supplier);
    }

    private SupplierDto mapToDto(Supplier supplier) {
        return SupplierDto.builder()
                .id(supplier.getId())
                .name(supplier.getName())
                .contactPerson(supplier.getContactPerson())
                .email(supplier.getEmail())
                .phone(supplier.getPhone())
                .address(supplier.getAddress())
                .paymentTerms(supplier.getPaymentTerms())
                .status(supplier.getStatus())
                .createdAt(supplier.getCreatedAt())
                .updatedAt(supplier.getUpdatedAt())
                .build();
    }
}

