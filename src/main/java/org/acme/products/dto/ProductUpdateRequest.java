package org.acme.products.dto;

import jakarta.validation.constraints.*;
import org.acme.products.domain.ProductStatus;
import java.math.BigDecimal;

public record ProductUpdateRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede exceder 120 caracteres")
        String name,

        @Size(max = 500, message = "La descripción no puede exceder 500 caracteres")
        String description,

        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.00", inclusive = true, message = "El precio no puede ser negativo")
        @Digits(integer = 10, fraction = 2, message = "El precio debe tener máximo 2 decimales")
        BigDecimal price,

        @NotNull(message = "La cantidad disponible es obligatoria")
        @Min(value = 0, message = "La cantidad disponible no puede ser negativa")
        Integer quantity,

        @NotNull(message = "El estado es obligatorio")
        ProductStatus status,

        @NotNull(message = "La versión es obligatoria para el control de concurrencia")
        Long version
) {}