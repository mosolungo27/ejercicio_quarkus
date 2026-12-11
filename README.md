# API de Productos — Quarkus 4

Servicio REST desarrollado con **Quarkus 4.0.2**, **Java 21** y **Oracle Database**, diseñado para gestionar un catálogo de productos con eliminación lógica, filtros, ordenamiento, paginación, control de concurrencia optimista, idempotencia en creación, seguridad basada en roles, caché con invalidación y manejo estandarizado de errores.

---

## Arquitectura y estructura del proyecto

La aplicación sigue una separación por capas para mantener el código modular, legible y fácil de probar:

* **Capa de recursos (`resource`):** `ProductResource` expone los endpoints REST bajo `/api/v1/products`, aplica validación con Bean Validation (`@Valid`), lee encabezados como `Idempotency-Key` y define la autorización por roles.
* **Capa de negocio (`service`):**
  * `ProductService`: gestiona alta (`create`), consulta por ID (`findById`), actualización con control de versión (`update`), eliminación lógica (`softDelete`), listado filtrado/ordenado/paginado (`list`) y caché/invalidación.
  * `IdempotencyService`: garantiza creación idempotente mediante `Idempotency-Key`, cálculo de hash SHA-256 del cuerpo y persistencia del estado y respuesta.
* **Capa de dominio (`domain`):** `Product`, `ProductStatus` (`ACTIVE`, `INACTIVE`, `DELETED`) e `IdempotencyRecord` (tabla `idempotency_keys`).
* **Capa de transporte (`dto`):** `ProductCreateRequest`, `ProductUpdateRequest`, `ProductResponse` y `PageResponse` para desacoplar el contrato HTTP de las entidades JPA.
* **Capa de errores (`error`):** `ApiError`, `GlobalExceptionMapper`, `NotFoundException` y `ConflictException` para devolver respuestas consistentes sin exponer detalles internos.

```text
src/main/java/org/acme/products/
├── domain/
│   ├── Product.java
│   ├── ProductStatus.java
│   └── IdempotencyKeys.java
├── dto/
│   ├── ProductCreateRequest.java
│   ├── ProductUpdateRequest.java
│   ├── ProductResponse.java
│   └── PageResponse.java
├── resource/
│   └── ProductResource.java
├── service/
│   ├── ProductService.java
│   └── IdempotencyService.java
└── error/
    ├── ApiError.java
    ├── GlobalExceptionMapper.java
    ├── NotFoundException.java
    └── ConflictException.java
```

---

## Decisiones técnicas principales

* **Eliminación lógica (`DELETED`):** `DELETE /api/v1/products/{id}` cambia el estado del producto a `DELETED` en lugar de borrarlo físicamente, conservando trazabilidad y excluyéndolo de las consultas por defecto.
* **Concurrencia optimista (`@Version`):** `Product` mantiene un campo de versión gestionado por JPA/Hibernate. En `PUT /api/v1/products/{id}` se valida la versión recibida y se fuerza `flush()` dentro de la transacción para detectar colisiones y responder `409 Conflict`.
* **Idempotencia en `POST`:** el encabezado `Idempotency-Key` asocia la clave con el hash SHA-256 del payload, el estado (`IN_PROGRESS`, `COMPLETED`, `FAILED`) y la respuesta serializada en la tabla `idempotency_keys`. Si se reintenta la misma petición con la misma clave, se devuelve la respuesta original sin duplicar el producto; si se reutiliza la clave con otro body, se responde `409 Conflict`.
* **Seguridad por roles sin secretos en el código:** las operaciones de lectura y escritura se restringen mediante roles (`USER` / `ADMIN`), inyectando credenciales/hashes o configuración de autenticación mediante variables de entorno.
* **Caché y estrategia de invalidación:**
  * `products-by-id`: almacena consultas individuales (`GET /{id}`) con expiración de `5m` (`expire-after-write=5m`).
  * `products-list`: almacena resultados paginados y filtrados (`GET /api/v1/products`) con expiración de `2m` (`expire-after-write=2m`).
  * **Invalidación en escrituras:** `create` limpia `products-list`; `update` y `softDelete` invalidan la entrada del `id` en `products-by-id` y limpian `products-list` para evitar datos desactualizados tras cambios de estado, precio, nombre o cantidad.
* **Jackson 3 en Quarkus 4:** la serialización/deserialización JSON utiliza `tools.jackson.databind.ObjectMapper`.

---

## Endpoints disponibles (`/api/v1/products`)

| Método | Ruta | Acceso / Rol | Descripción | Códigos de respuesta |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/products` | Escritura (`ADMIN`) | Crea un producto (acepta `Idempotency-Key`) | `201`, `400`, `401`, `403`, `409`, `500` |
| `GET` | `/api/v1/products/{id}` | Lectura (`USER`, `ADMIN`) | Obtiene un producto no eliminado por su ID | `200`, `401`, `403`, `404`, `500` |
| `GET` | `/api/v1/products` | Lectura (`USER`, `ADMIN`) | Lista productos con filtros, orden y paginación | `200`, `400`, `401`, `403`, `500` |
| `PUT` | `/api/v1/products/{id}` | Escritura (`ADMIN`) | Actualiza un producto validando `version` | `200`, `400`, `401`, `403`, `404`, `409`, `500` |
| `DELETE` | `/api/v1/products/{id}` | Escritura (`ADMIN`) | Realiza eliminación lógica (`status = DELETED`) | `204`, `401`, `403`, `404`, `500` |

### Parámetros de consulta en `GET /api/v1/products`
* `name` (opcional): filtro parcial insensible a mayúsculas por nombre.
* `status` (opcional): filtra por estado (`ACTIVE`, `INACTIVE`, `DELETED`); si se omite, excluye `DELETED`.
* `minPrice` / `maxPrice` (opcionales): rango de precio mínimo y máximo.
* `sortBy` (por defecto `id`): campo permitido (`id`, `name`, `price`, `quantity`, `status`, `createdAt`, `updatedAt`).
* `direction` (por defecto `asc`): `asc` o `desc`.
* `page` (por defecto `0`) y `size` (por defecto `10`, acotado entre `1` y `100`).

---

## Requisitos previos

* **Java 21** (JDK 21).
* **Maven Wrapper** (`./mvnw` en Linux/macOS o `.\mvnw.cmd` en Windows).
* **Docker** (necesario si se utiliza Docker Dev Services para Oracle o si se levantan dependencias/aplicación en contenedores).
* **Redis o Valkey** (opcional en local si se usa caché local o Dev Services; configurable mediante `REDIS_HOSTS`).

---

## Variables de entorno (`application.properties`)

Evita escribir contraseñas o secretos en texto plano dentro del repositorio. Configura las variables antes de iniciar la aplicación:

```properties
# Base de datos / Hibernate
quarkus.datasource.db-kind=oracle
quarkus.datasource.username=${DB_USERNAME:APP_USER}
quarkus.datasource.password=${DB_PASSWORD}
quarkus.datasource.jdbc.url=${DB_JDBC_URL:}
quarkus.hibernate-orm.database.generation=update
quarkus.hibernate-orm.log.sql=false

# Seguridad por roles
quarkus.security.users.embedded.enabled=true
quarkus.security.users.embedded.algorithm=digest-sha-256
quarkus.security.users.embedded.users.lector=${API_USER_LECTOR_HASH}
quarkus.security.users.embedded.roles.lector=USER
quarkus.security.users.embedded.users.admin=${API_USER_ADMIN_HASH}
quarkus.security.users.embedded.roles.admin=ADMIN

# Caché y Redis / Valkey
quarkus.redis.hosts=${REDIS_HOSTS:redis://localhost:6379}
quarkus.cache.caffeine."products-by-id".expire-after-write=5m
quarkus.cache.caffeine."products-list".expire-after-write=2m
```

Ejemplo de configuración en **Windows PowerShell**:

```powershell
function Get-QuarkusDigestHash([string]$User, [string]$Realm, [string]$Password) {
    $inputStr = "$User`:$Realm`:$Password"
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($inputStr)
    $sha256 = [System.Security.Cryptography.SHA256]::Create()
    $hashBytes = $sha256.ComputeHash($bytes)
    return ([System.BitConverter]::ToString($hashBytes) -replace '-', '').ToLowerInvariant()
}

$env:API_USER_LECTOR_HASH = Get-QuarkusDigestHash -User "lector" -Realm "Quarkus" -Password "ClaveLector123"
$env:API_USER_ADMIN_HASH  = Get-QuarkusDigestHash -User "admin"  -Realm "Quarkus" -Password "ClaveAdmin123"
```

---

## Migraciones de base de datos

Para controlar cambios de esquema de forma versionada en entornos compartidos o productivos, se recomienda incorporar **Flyway** (`quarkus-flyway` y `flyway-database-oracle`) con scripts ordenados en `src/main/resources/db/migration` (por ejemplo `V1__create_products_table.sql` y `V2__create_idempotency_keys_table.sql`), estableciendo `quarkus.flyway.migrate-at-start=true` y `quarkus.hibernate-orm.database.generation=none` en dichos entornos.

---

## Pruebas unitarias y de integración

Ejecuta la suite de pruebas con Maven:

```powershell
.\mvnw.cmd test
```

Casos fundamentales a cubrir:
* **CRUD y eliminación lógica:** alta (`201`), consulta (`200`), actualización (`200`), borrado lógico (`204`) y posterior `404` al consultar por ID.
* **Filtros, orden y paginación:** validación de parámetros, límites de `size` y campos de ordenamiento.
* **Validación y errores (`ApiError`):** payloads inválidos devolviendo `400` con `details`.
* **Concurrencia optimista:** actualización con versión obsoleta devolviendo `409 Conflict`.
* **Idempotencia:** reenvío de `POST` con el mismo `Idempotency-Key` y mismo cuerpo devolviendo la misma creación sin duplicar en BD, y `409 Conflict` si cambia el cuerpo.
* **Autorización por roles:** `401` sin credenciales, `403` cuando un rol de lectura intenta escribir y acceso permitido según el rol asignado.

---

## Escenario reproducible de carga o estrés

* **Perfil de prueba sugerido:** carga escalonada de 3 minutos (30s subida a 20 VUs, 90s sostenidos a 50 VUs, 30s bajada a 0 VUs) con 80% lecturas (`GET /api/v1/products` y `GET /{id}`) y 20% escrituras (`POST` con `Idempotency-Key` único por creación y `PUT /{id}`).
* **Cómo leer los resultados:**
  * **Latencia (`p50`, `p95`, `p99`):** evalúa el tiempo de respuesta bajo concurrencia; picos en `p99` durante escrituras suelen apuntar a contención de conexiones JDBC, bloqueos/commits en Oracle o falta de índices.
  * **Caché:** compara tiempos de `GET` antes y después de poblar la caché para verificar la reducción de consultas repetidas a la base de datos.
  * **Códigos `409` y duplicados:** confirma que las colisiones de versión devuelven `409` sin sobrescribir cambios más recientes y que los reintentos con el mismo `Idempotency-Key` no generan filas duplicadas en `products`.

---

## Análisis con SonarQube

1. Genera el reporte de cobertura con JaCoCo y ejecuta las pruebas:
   ```powershell
   .\mvnw.cmd clean test jacoco:report
   ```
2. Ejecuta el análisis apuntando a tu instancia de SonarQube:
   ```powershell
   .\mvnw.cmd sonar:sonar `
     -Dsonar.projectKey=productos-quarkus-api `
     -Dsonar.host.url=http://localhost:9000 `
     -Dsonar.token=$env:SONAR_TOKEN
   ```

---

## Riesgos de seguridad y mitigaciones

* **Secretos o contraseñas en el repositorio:** mitigado evitando valores fijos en `application.properties` e inyectando credenciales/hashes por variables de entorno.
* **Acceso no autorizado a escrituras:** mitigado exigiendo autenticación y restringiendo `POST`, `PUT` y `DELETE` al rol de escritura frente a roles de lectura.
* **Inyección SQL u ordenamiento arbitrario:** mitigado usando consultas parametrizadas/JPA y una lista blanca (`ALLOWED_SORT_FIELDS`) para columnas de ordenamiento.
* **Exposición de información interna en errores:** mitigado centralizando excepciones en `GlobalExceptionMapper` con `ApiError` y registrando trazas únicamente en logs internos.
* **Paginación abusiva o datos inválidos:** mitigado validando campos de entrada (`@Valid`) y acotando el tamaño de página (`size` entre `1` y `100`).
* **Duplicidad por reintentos o pérdida de actualizaciones concurrentes:** mitigado con `Idempotency-Key` + hash de payload en `POST` y control de versión (`@Version` -> `409 Conflict`) en `PUT`.