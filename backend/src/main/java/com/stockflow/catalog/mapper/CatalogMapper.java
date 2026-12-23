package com.stockflow.catalog.mapper;

import com.stockflow.catalog.dto.CategoryResponse;
import com.stockflow.catalog.dto.ProductResponse;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class CatalogMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.isActive(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }

    public ProductResponse toResponse(Product product) {
        Category category = product.getCategory();
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                category.getId(),
                category.getName(),
                product.getUnitOfMeasure(),
                product.getCostPrice(),
                product.getSellingPrice(),
                product.getReorderLevel(),
                product.isActive(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
