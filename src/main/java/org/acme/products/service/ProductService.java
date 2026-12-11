package org.acme.products.service;

import io.quarkus.cache.CacheInvalidate;
import io.quarkus.cache.CacheInvalidateAll;
import io.quarkus.cache.CacheResult;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.OptimisticLockException;
import jakarta.transaction.Transactional;
import org.acme.products.domain.Product;
import org.acme.products.domain.ProductStatus;
import org.acme.products.dto.PageResponse;
import org.acme.products.dto.ProductCreateRequest;
import org.acme.products.dto.ProductResponse;
import org.acme.products.dto.ProductUpdateRequest;
import org.acme.products.error.NotFoundException;

import java.math.BigDecimal;
import java.util.*;

@ApplicationScoped
public class ProductService {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "name", "price", "quantity", "status", "createdAt", "updatedAt");

    @Transactional
    @CacheInvalidateAll(cacheName = "products-list")
    public ProductResponse create(ProductCreateRequest req) {
        Product product = new Product();
        product.name = req.name().trim();
        product.description = req.description() != null ? req.description().trim() : null;
        product.price = req.price();
        product.quantity = req.quantity();
        product.status = req.status() != null ? req.status() : ProductStatus.ACTIVE;
        product.persist();
        return ProductResponse.fromEntity(product);
    }

    @CacheResult(cacheName = "products-by-id")
    public ProductResponse findById(Long id) {
        Product product = Product.find("id = ?1 and status <> ?2", id, ProductStatus.DELETED)
                .firstResult();
        if (product == null) {
            throw new NotFoundException("Producto no encontrado con id: " + id);
        }
        return ProductResponse.fromEntity(product);
    }

    @Transactional
    @CacheInvalidate(cacheName = "products-by-id")
    @CacheInvalidateAll(cacheName = "products-list")
    public ProductResponse update(Long id, ProductUpdateRequest req) {
        Product product = Product.find("id = ?1 and status <> ?2", id, ProductStatus.DELETED)
                .firstResult();
        if (product == null) {
            throw new NotFoundException("Producto no encontrado con id: " + id);
        }

        if (!Objects.equals(product.version, req.version())) {
            throw new OptimisticLockException(
                    "El producto fue modificado por otra operación. Versión actual: " + product.version
            );
        }

        product.name = req.name().trim();
        product.description = req.description() != null ? req.description().trim() : null;
        product.price = req.price();
        product.quantity = req.quantity();
        product.status = req.status();

        Product.getEntityManager().flush();
        return ProductResponse.fromEntity(product);
    }

    @Transactional
    @CacheInvalidate(cacheName = "products-by-id")
    @CacheInvalidateAll(cacheName = "products-list")
    public void softDelete(Long id) {
        Product product = Product.find("id = ?1 and status <> ?2", id, ProductStatus.DELETED)
                .firstResult();
        if (product == null) {
            throw new NotFoundException("Producto no encontrado con id: " + id);
        }
        product.status = ProductStatus.DELETED;
        product.persist();
    }

    @CacheResult(cacheName = "products-list")
    public PageResponse<ProductResponse> list(
            String name,
            ProductStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sortBy,
            String direction,
            int page,
            int size
    ) {
        StringBuilder jpql = new StringBuilder("1 = 1");
        Map<String, Object> params = new HashMap<>();

        if (status != null) {
            jpql.append(" and status = :status");
            params.put("status", status);
        } else {
            jpql.append(" and status <> :deletedStatus");
            params.put("deletedStatus", ProductStatus.DELETED);
        }

        if (name != null && !name.isBlank()) {
            jpql.append(" and lower(name) like :name");
            params.put("name", "%" + name.trim().toLowerCase(Locale.ROOT) + "%");
        }

        if (minPrice != null) {
            jpql.append(" and price >= :minPrice");
            params.put("minPrice", minPrice);
        }

        if (maxPrice != null) {
            jpql.append(" and price <= :maxPrice");
            params.put("maxPrice", maxPrice);
        }

        String safeField = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "id";
        Sort.Direction sortDir = "desc".equalsIgnoreCase(direction)
                ? Sort.Direction.Descending
                : Sort.Direction.Ascending;

        PanacheQuery<Product> query = Product.find(jpql.toString(), Sort.by(safeField, sortDir), params);

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);

        List<ProductResponse> items = query.page(Page.of(safePage, safeSize))
                .list()
                .stream()
                .map(ProductResponse::fromEntity)
                .toList();

        long totalItems = query.count();
        int totalPages = (int) Math.ceil((double) totalItems / safeSize);

        return new PageResponse<>(items, safePage, safeSize, totalItems, totalPages);
    }
}