package com.inventory.saas.customer;

import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.customer.dto.CustomerDto;
import com.inventory.saas.customer.dto.CustomerRequest;
import com.inventory.saas.exception.ResourceNotFoundException;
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
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public PageResponse<CustomerDto> getCustomers(Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Customer> page = customerRepository.findByCompanyId(companyId, pageable);
        List<CustomerDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<CustomerDto> getAllCustomers() {
        UUID companyId = TenantContext.getTenantId();
        return customerRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomerById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Customer customer = customerRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + id));
        return mapToDto(customer);
    }

    @Transactional
    public CustomerDto createCustomer(CustomerRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Customer customer = Customer.builder()
                .company(company)
                .name(request.getName().trim())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .city(request.getCity())
                .country(request.getCountry())
                .build();

        customer = customerRepository.save(customer);
        return mapToDto(customer);
    }

    @Transactional
    public CustomerDto updateCustomer(UUID id, CustomerRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Customer customer = customerRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + id));

        customer.setName(request.getName().trim());
        customer.setEmail(request.getEmail());
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        customer.setCity(request.getCity());
        customer.setCountry(request.getCountry());

        customer = customerRepository.save(customer);
        return mapToDto(customer);
    }

    @Transactional
    public void deleteCustomer(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Customer customer = customerRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + id));
        customerRepository.delete(customer);
    }

    private CustomerDto mapToDto(Customer customer) {
        return CustomerDto.builder()
                .id(customer.getId())
                .name(customer.getName())
                .email(customer.getEmail())
                .phone(customer.getPhone())
                .address(customer.getAddress())
                .city(customer.getCity())
                .country(customer.getCountry())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
}

