package org.acme.products.resource;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.products.domain.ProductStatus;
import org.acme.products.dto.PageResponse;
import org.acme.products.dto.ProductCreateRequest;
import org.acme.products.dto.ProductResponse;
import org.acme.products.dto.ProductUpdateRequest;
import org.acme.products.service.IdempotencyService;
import org.acme.products.service.ProductService;

import java.math.BigDecimal;
import java.net.URI;

@Path("/api/v1/products")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ProductResource {

    @Inject
    ProductService service;

    @Inject
    IdempotencyService idempotencyService;

    @POST
    @RolesAllowed("ADMIN")
    public Response create(
            @HeaderParam("Idempotency-Key") String idempotencyKey,
            @Valid ProductCreateRequest request
    ) {
        Response result = idempotencyService.executeCreate(
                idempotencyKey,
                request,
                () -> service.create(request)
        );
        if (result.getEntity() instanceof ProductResponse created && result.getStatus() == 201) {
            return Response.created(URI.create("/api/v1/products/" + created.id()))
                    .entity(created)
                    .build();
        }
        return result;
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"USER", "ADMIN"})
    public ProductResponse getById(@PathParam("id") Long id) {
        return service.findById(id);
    }

    @GET
    @RolesAllowed({"USER", "ADMIN"})
    public PageResponse<ProductResponse> list(
            @QueryParam("name") String name,
            @QueryParam("status") ProductStatus status,
            @QueryParam("minPrice") BigDecimal minPrice,
            @QueryParam("maxPrice") BigDecimal maxPrice,
            @QueryParam("sortBy") @DefaultValue("id") String sortBy,
            @QueryParam("direction") @DefaultValue("asc") String direction,
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("10") int size
    ) {
        return service.list(name, status, minPrice, maxPrice, sortBy, direction, page, size);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public ProductResponse update(@PathParam("id") Long id, @Valid ProductUpdateRequest request) {
        return service.update(id, request);
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public Response delete(@PathParam("id") Long id) {
        service.softDelete(id);
        return Response.noContent().build();
    }
}