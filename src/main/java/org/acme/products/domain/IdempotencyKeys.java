package org.acme.products.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "IDEMPOTENCY_KEYS")
public class IdempotencyKeys extends PanacheEntityBase {

    @Id
    @Column(name = "IDEMPOTENCY_KEY", length = 128, nullable = false)
    public String idempotencyKey;

    @Column(name = "REQUEST_HASH", length = 64, nullable = false)
    public String requestHash;

    @Column(name = "STATUS", length = 20, nullable = false)
    public String status; // IN_PROGRESS, COMPLETED

    @Column(name = "HTTP_STATUS")
    public Integer httpStatus;

    @Lob
    @Column(name = "RESPONSE_BODY")
    public String responseBody;

    @Column(name = "CREATED_AT", nullable = false, updatable = false)
    public Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }
}