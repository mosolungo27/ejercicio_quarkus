package org.acme.products.dto;


import org.acme.products.domain.Product;
import org.acme.products.domain.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer quantity,
        ProductStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static ProductResponse fromEntity(Product p) {
        return new ProductResponse(
                p.id, p.name, p.description, p.price,
                p.quantity, p.status, p.createdAt, p.updatedAt, p.version
        );
    }
}