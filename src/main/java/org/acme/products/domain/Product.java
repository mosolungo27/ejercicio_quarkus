package org.acme.products.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "PRODUCTS")
public class Product extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    public Long id;

    @Column(name = "NAME", nullable = false, length = 120)
    public String name;

    @Column(name = "DESCRIPTION", length = 500)
    public String description;

    @Column(name = "PRICE", nullable = false, precision = 12, scale = 2)
    public BigDecimal price;

    @Column(name = "QUANTITY", nullable = false)
    public Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    public ProductStatus status;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    public Instant createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    public Instant updatedAt;

    @Version
    @Column(name = "VERSION", nullable = false)
    public Long version;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ProductStatus.ACTIVE;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}