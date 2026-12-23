package com.stockflow.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.dto.CategoryRequest;
import com.stockflow.catalog.dto.CategoryResponse;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.mapper.CatalogMapper;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.security.UserPrincipal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private AuditLogService audit;

    private CategoryService categoryService;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository, productRepository, new CatalogMapper(), audit);
        actor = new UserPrincipal(1L, "admin@stockflow.local", "hash", "Admin", true, List.of());
    }

    @Test
    void createTrimsNameAndDefaultsActiveTrue() {
        when(categoryRepository.existsByNameIgnoreCase("Hardware")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> {
            Category saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 2L);
            return saved;
        });

        CategoryResponse response = categoryService.create(
                new CategoryRequest("  Hardware  ", "Tools and parts", null), actor
        );

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.name()).isEqualTo("Hardware");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateName() {
        when(categoryRepository.existsByNameIgnoreCase("Hardware")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(new CategoryRequest("Hardware", null, true), actor))
                .isInstanceOf(ConflictException.class);
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void deleteRejectsCategoryWithReferencedProducts() {
        Category category = new Category("Hardware", "Parts", true);
        ReflectionTestUtils.setField(category, "id", 3L);
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));
        when(productRepository.existsByCategoryId(3L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(3L, actor))
                .isInstanceOf(ConflictException.class);
        verify(categoryRepository, never()).delete(any());
    }
}
