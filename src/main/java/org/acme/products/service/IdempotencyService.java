package org.acme.products.service;

import tools.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.acme.products.domain.IdempotencyKeys;
import org.acme.products.dto.ProductCreateRequest;
import org.acme.products.dto.ProductResponse;
import org.acme.products.error.ConflictException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.function.Supplier;

@ApplicationScoped
public class IdempotencyService {

    @Inject
    ObjectMapper objectMapper;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Response executeCreate(String idempotencyKey, ProductCreateRequest request, Supplier<ProductResponse> creator) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            ProductResponse created = creator.get();
            return Response.status(201).entity(created).build();
        }

        String cleanKey = idempotencyKey.trim();
        String hash = sha256(toJson(request));

        IdempotencyKeys existing = IdempotencyKeys.findById(cleanKey);
        if (existing != null) {
            if (!existing.requestHash.equals(hash)) {
                throw new ConflictException("La clave Idempotency-Key ya fue utilizada con un payload diferente");
            }
            if ("COMPLETED".equals(existing.status)) {
                ProductResponse cached = fromJson(existing.responseBody, ProductResponse.class);
                return Response.status(existing.httpStatus != null ? existing.httpStatus : 201)
                        .entity(cached)
                        .build();
            }
            throw new ConflictException("Ya existe una operación en curso con esta Idempotency-Key");
        }

        IdempotencyKeys record = new IdempotencyKeys();
        record.idempotencyKey = cleanKey;
        record.requestHash = hash;
        record.status = "IN_PROGRESS";
        record.persist();
        IdempotencyKeys.getEntityManager().flush();

        ProductResponse created = creator.get();
        record.status = "COMPLETED";
        record.httpStatus = 201;
        record.responseBody = toJson(created);
        return Response.status(201).entity(created).build();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo serializar el objeto", e);
        }
    }

    private <T> T fromJson(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo deserializar la respuesta idempotente", e);
        }
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Error calculando hash SHA-256", e);
        }
    }
}