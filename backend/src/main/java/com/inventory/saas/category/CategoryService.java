package com.inventory.saas.category;

import com.inventory.saas.category.dto.CategoryDto;
import com.inventory.saas.category.dto.CategoryRequest;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public PageResponse<CategoryDto> getCategories(Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Category> page = categoryRepository.findByCompanyId(companyId, pageable);
        List<CategoryDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> getAllCategories() {
        UUID companyId = TenantContext.getTenantId();
        return categoryRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CategoryDto getCategoryById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Category category = categoryRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with ID: " + id));
        return mapToDto(category);
    }

    @Transactional
    public CategoryDto createCategory(CategoryRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        String baseSlug = request.getName().trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

        String slug = baseSlug;
        int counter = 1;
        while (categoryRepository.existsByCompanyIdAndSlug(companyId, slug)) {
            slug = baseSlug + "-" + counter++;
        }

        Category category = Category.builder()
                .company(company)
                .name(request.getName().trim())
                .slug(slug)
                .description(request.getDescription())
                .build();

        category = categoryRepository.save(category);
        return mapToDto(category);
    }

    @Transactional
    public CategoryDto updateCategory(UUID id, CategoryRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Category category = categoryRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with ID: " + id));

        category.setName(request.getName().trim());
        category.setDescription(request.getDescription());
        category = categoryRepository.save(category);
        return mapToDto(category);
    }

    @Transactional
    public void deleteCategory(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Category category = categoryRepository.findByCompanyIdAndId(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with ID: " + id));
        categoryRepository.delete(category);
    }

    private CategoryDto mapToDto(Category category) {
        return CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}

