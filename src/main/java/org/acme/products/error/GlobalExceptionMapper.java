package org.acme.products.error;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.List;

@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class);

    @Override
    public Response toResponse(Throwable ex) {
        if (ex instanceof ConstraintViolationException cve) {
            List<String> details = cve.getConstraintViolations().stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .toList();
            return build(400, "Bad Request", "Error de validación en los datos enviados", details);
        }

        if (ex instanceof NotFoundException) {
            return build(404, "Not Found", ex.getMessage(), List.of());
        }

        if (ex instanceof UnauthorizedException) {
            return build(401, "Unauthorized", "Autenticación requerida", List.of());
        }

        if (ex instanceof ForbiddenException) {
            return build(403, "Forbidden", "No tienes permisos para realizar esta operación", List.of());
        }

        if (ex instanceof ConflictException || ex instanceof OptimisticLockException) {
            return build(409, "Conflict", ex.getMessage(), List.of());
        }

        if (ex instanceof IllegalArgumentException) {
            return build(400, "Bad Request", ex.getMessage(), List.of());
        }

        LOG.error("Error no controlado al procesar la petición", ex);
        return build(500, "Internal Server Error", "Ocurrió un error interno inesperado", List.of());
    }

    private Response build(int status, String error, String message, List<String> details) {
        ApiError body = new ApiError(Instant.now(), status, error, message, details);
        return Response.status(status).entity(body).build();
    }
}