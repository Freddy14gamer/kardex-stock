# Kardex | Inventario para pequeños comercios

Si dos cajas venden la última unidad al mismo tiempo, ¿cuál se queda con ella? Kardex registra entradas y salidas de almacén, muestra qué productos reponer y conserva el saldo después de cada movimiento.

**Java 27 · Spring Boot 4.2 · JDBC · H2 · JavaScript**

## Probar en local

Con JDK 27 y Maven 3.9, ejecuta desde la raíz del repositorio.

```sh
mvn verify
java -jar target/kardex-stock.jar
```

Abre [el panel](http://127.0.0.1:8081). Crea un producto, registra una entrada y luego prueba una salida. Los datos permanecen en `data/`. El filtro de reposición incluye los artículos que llegaron al mínimo.

## Demostración reproducible

```sh
api=http://127.0.0.1:8081/api/products
curl -i "$api" -H 'Content-Type: application/json' -d '{"sku":"A01","name":"Café","minimum":3}'
curl -i "$api/A01/movements" -H 'Content-Type: application/json' -d '{"reference":"compra-42","delta":8}'
curl -i "$api/A01/movements" -H 'Content-Type: application/json' -d '{"reference":"venta-87","delta":-6}'
curl "$api/A01/movements"
```

Quedan **2 unidades**. Repite la última venta con la misma referencia y el saldo sigue en 2. Cambiar la cantidad reutilizando esa referencia devuelve HTTP 409. Una salida con saldo insuficiente también devuelve 409.

## Decisiones técnicas

- [Inventory](src/main/java/dev/freddy/kardex/Inventory.java) bloquea la fila del producto dentro de una transacción. Actualiza saldo e historial juntos.
- El [esquema](src/main/resources/schema.sql) exige cantidades distintas de cero, saldo no negativo y una referencia única en todo el almacén. El cliente debe conservarla al reintentar.
- La [prueba de concurrencia](src/test/java/dev/freddy/kardex/InventoryTest.java) sincroniza dos compradores con una barrera y verifica que solo uno logra vender.
- Se incluyen el controlador de PostgreSQL y las variables de configuración estándar de Spring (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`). Las pruebas incluidas usan H2. También se comprobó en PostgreSQL 18.7 el registro de un producto, una entrada, el rechazo de una salida sin saldo y la consulta del historial.

La API devuelve los últimos 50 movimientos por producto. Es una demostración local de un almacén sin usuarios ni permisos. Antes de exponerla en red se requiere autenticación y control de acceso.

## Integración continua

El archivo [docs/tests.yml](docs/tests.yml) contiene un flujo opcional para GitHub Actions. Para activarlo, muévelo a `.github/workflows/tests.yml`.
