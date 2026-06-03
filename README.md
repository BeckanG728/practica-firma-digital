# SecureSign

Backend REST para la generación y verificación de firmas digitales sobre texto arbitrario.
Desarrollado con Spring Boot 4 y Java 17, orientado a un curso universitario de criptografía.

---

## Estructura del proyecto

```
SecureSign/
├── src/
│   ├── main/
│   │   ├── java/es/faustino/securesign/
│   │   │   ├── SecureSignApplication.java
│   │   │   ├── config/
│   │   │   │   └── WebConfig.java
│   │   │   ├── controller/
│   │   │   │   └── DSController.java
│   │   │   ├── service/
│   │   │   │   └── DSService.java
│   │   │   ├── dto/
│   │   │   │   ├── KeyInfoResponse.java
│   │   │   │   ├── SignRequest.java
│   │   │   │   ├── SignResponse.java
│   │   │   │   └── VerifyRequest.java
│   │   │   └── exception/
│   │   │       ├── GlobalExceptionHandler.java
│   │   │       └── KeyNotFoundException.java
│   │   └── resources/
│   │       └── application.yaml
│   └── test/
├── pom.xml
└── mvnw / mvnw.cmd
```

---

## Algoritmos soportados

| Nombre en la API | Algoritmo JCA     | Hash              | Curva / Tamaño    |
|------------------|-------------------|-------------------|-------------------|
| `Ed25519`        | `Ed25519`         | Interno (SHA-512) | Curva Ed25519     |
| `ECDSA` / `EC`   | `SHA256withECDSA` | SHA-256 externo   | secp256r1 (P-256) |
| `RSA`            | `SHA256withRSA`   | SHA-256 externo   | 2048 bits         |

El servicio normaliza el nombre recibido, por lo que `"Ed25519"`, `"ED25519"`, `"ECDSA"`, `"EC"` y `"RSA"` son
equivalentes.

---

## Clonar el repositorio

```bash
git clone https://github.com/BeckanG728/practica-firma-digital.git
```

---

## Configurar el entorno

**Requisitos:**

- Java 17+
- Maven 3.8+ (o usar el wrapper incluido, no requiere instalación)

No se necesita base de datos ni variables de entorno adicionales. El servidor arranca con la configuración
por defecto en `src/main/resources/application.yaml`:

```yaml
server:
  port: 8080

logging:
  level:
    es.faustino.securesign: DEBUG
```

Para cambiar el puerto edita ese archivo antes de arrancar.

---

## Cómo usar

### 1. Arrancar el servidor

```bash
./mvnw spring-boot:run       # Linux / macOS
mvnw.cmd spring-boot:run     # Windows
```

El servidor queda disponible en `http://localhost:8080`.

### 2. Generar un par de claves

```bash
curl -X POST "http://localhost:8080/api/keys/generate?algorithm=Ed25519"
```

```json
{
  "keyId": "550e8400-e29b-41d4-a716-446655440000",
  "algorithm": "Ed25519"
}
```

Guarda el `keyId`; lo necesitas para firmar y verificar.

### 3. Obtener la clave pública

```bash
curl "http://localhost:8080/api/keys/{keyId}"
```

```json
{
  "keyId": "...",
  "algorithm": "Ed25519",
  "publicKey": "<base64>"
}
```

### 4. Firmar datos

El campo `data` viaja como **texto plano**. El backend aplica SHA-256 internamente antes de firmar.

```bash
curl -X POST http://localhost:8080/api/sign \
  -H "Content-Type: application/json" \
  -d '{ "keyId": "...", "algorithm": "Ed25519", "data": "mensaje a firmar" }'
```

```json
{
  "keyId": "...",
  "algorithm": "Ed25519",
  "hash": "<sha256-hex>",
  "signature": "<base64>"
}
```

### 5. Verificar una firma

```bash
curl -X POST http://localhost:8080/api/verify \
  -H "Content-Type: application/json" \
  -d '{ "keyId": "...", "algorithm": "Ed25519", "data": "mensaje a firmar", "signature": "<base64>" }'
```

```json
{
  "valid": true
}
```

---

## Librerías usadas

| Librería                             | Versión           | Uso                                        |
|--------------------------------------|-------------------|--------------------------------------------|
| `spring-boot-starter-webmvc`         | 4.0.6 (BOM)       | Servidor HTTP, controladores REST, JSON    |
| `spring-security-crypto`             | (BOM Spring Boot) | Utilidades criptográficas de Spring        |
| `spring-boot-starter-webmvc-test`    | 4.0.6 (BOM)       | Tests de integración con MockMvc           |
| JCA (Java Cryptography Architecture) | JDK 17            | Generación de claves, firma y verificación |

> Las operaciones criptográficas principales (RSA, ECDSA, Ed25519, SHA-256) usan la JCA del JDK directamente, sin
> dependencias externas adicionales.

---

## Notas

- Las claves se almacenan **solo en memoria**. No persisten entre reinicios del servidor.
- Para producción sería necesario persistir el `keyStore` en base de datos o HSM.
