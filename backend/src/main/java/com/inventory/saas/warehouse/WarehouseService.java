package com.inventory.saas.warehouse;

import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.warehouse.dto.WarehouseDto;
import com.inventory.saas.warehouse.dto.WarehouseRequest;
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
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public PageResponse<WarehouseDto> getWarehouses(Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Warehouse> page = warehouseRepository.findByCompanyId(companyId, pageable);
        List<WarehouseDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<WarehouseDto> getAllWarehouses() {
        UUID companyId = TenantContext.getTenantId();
        return warehouseRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public WarehouseDto getWarehouseById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with ID: " + id));
        return mapToDto(warehouse);
    }

    @Transactional
    public WarehouseDto createWarehouse(WarehouseRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        if (warehouseRepository.existsByCompanyIdAndCode(companyId, request.getCode().trim().toUpperCase())) {
            throw new BadRequestException("Warehouse code already exists: " + request.getCode());
        }

        Warehouse warehouse = Warehouse.builder()
                .company(company)
                .name(request.getName().trim())
                .code(request.getCode().trim().toUpperCase())
                .address(request.getAddress())
                .city(request.getCity())
                .country(request.getCountry())
                .managerName(request.getManagerName())
                .capacity(request.getCapacity() != null ? request.getCapacity() : 10000)
                .status(request.getStatus() != null ? request.getStatus().toUpperCase() : "ACTIVE")
                .build();

        warehouse = warehouseRepository.save(warehouse);
        return mapToDto(warehouse);
    }

    @Transactional
    public WarehouseDto updateWarehouse(UUID id, WarehouseRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with ID: " + id));

        warehouse.setName(request.getName().trim());
        warehouse.setAddress(request.getAddress());
        warehouse.setCity(request.getCity());
        warehouse.setCountry(request.getCountry());
        warehouse.setManagerName(request.getManagerName());
        if (request.getCapacity() != null) {
            warehouse.setCapacity(request.getCapacity());
        }
        if (request.getStatus() != null) {
            warehouse.setStatus(request.getStatus().toUpperCase());
        }

        warehouse = warehouseRepository.save(warehouse);
        return mapToDto(warehouse);
    }

    @Transactional
    public void deleteWarehouse(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with ID: " + id));
        warehouseRepository.delete(warehouse);
    }

    private WarehouseDto mapToDto(Warehouse warehouse) {
        return WarehouseDto.builder()
                .id(warehouse.getId())
                .name(warehouse.getName())
                .code(warehouse.getCode())
                .address(warehouse.getAddress())
                .city(warehouse.getCity())
                .country(warehouse.getCountry())
                .managerName(warehouse.getManagerName())
                .capacity(warehouse.getCapacity())
                .status(warehouse.getStatus())
                .createdAt(warehouse.getCreatedAt())
                .updatedAt(warehouse.getUpdatedAt())
                .build();
    }
}

