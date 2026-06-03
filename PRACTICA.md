# 🔐 Práctica — SecureSign: Firma y Verificación Digital con Java

> **Criptografía 2 — 2026-I**
> Implementarás un servicio REST de firma digital con **ECDSA**, **Ed25519** y **RSA** usando Spring Boot y la API JCA
> de Java.

---

## 📋 Indicaciones generales

Se te entrega una **plantilla de código incompleta**. Tu tarea es completar los fragmentos marcados con `// TODO` para
que la aplicación funcione correctamente.

Los archivos que debes completar son:

| Archivo             | Qué falta                                              |
|---------------------|--------------------------------------------------------|
| `DSService.java`    | Generación de claves, hashing, firma y verificación    |
| `DSController.java` | Conversión de texto a bytes y ensamblado de respuestas |

Los demás archivos (modelos, excepciones, configuración) ya están completos en la plantilla.

---

## 🗂️ Estructura del proyecto

```
SecureSign/
├── pom.xml
└── src/main/
    ├── java/es/faustino/securesign/
    │   ├── SecureSignApplication.java
    │   ├── config/WebConfig.java
    │   ├── controller/DSController.java   ← completar
    │   ├── exception/
    │   │   ├── GlobalExceptionHandler.java
    │   │   └── KeyNotFoundException.java
    │   ├── model/
    │   │   ├── KeyInfoResponse.java
    │   │   ├── SignRequest.java
    │   │   ├── SignResponse.java
    │   │   └── VerifyRequest.java
    │   └── service/DSService.java         ← completar
    └── resources/
        ├── application.yaml
        └── static/
            └── Index.html
```

---

## 🔄 Flujo completo de la aplicación

Antes de empezar a completar el código, es importante entender el flujo general:

```
FIRMAR
──────
  1. El frontend envía el texto plano al backend
  2. El backend convierte el texto a bytes (UTF-8)
  3. El backend calcula el SHA-256 del texto → obtiene el hash
  4. El backend firma el hash con la clave privada
  5. Retorna: { dataHash (hex), signature (Base64) }

VERIFICAR
─────────
  1. El frontend envía el texto plano + la firma al backend
  2. El backend convierte el texto a bytes (UTF-8)
  3. El backend recalcula el SHA-256 del texto → mismo hash
  4. El backend verifica la firma contra ese hash con la clave pública
  5. Retorna: { valid: true | false }
```

---

## 🔑 PARTE A — Generación de claves

### ¿Qué hace esta parte?

Cuando el usuario pulsa "Generar clave", el backend crea un par de claves asimétricas (pública + privada) con el
algoritmo elegido y guarda el par en un `Map` en memoria usando un `UUID` como identificador (`keyId`).

### Archivos involucrados

- `DSService.java` → método `generateKeyPair`

### Fragmento a completar — `DSService.java`

Completa el método `generateKeyPair`. El bloque `switch` debe instanciar el `KeyPairGenerator` correcto según el
algoritmo, inicializarlo con los parámetros adecuados, y al final guardar el par generado en `keyStore`.

```java
public String generateKeyPair(String algorithm) throws Exception {
    String norm = normalizeAlgorithm(algorithm);

    // FRAGMENTO A-1 ─────────────────────────────────────────────────────────
    // Instancia el KeyPairGenerator según el algoritmo normalizado.
    //
    // - Ed25519 → no necesita parámetros adicionales
    // - RSA     → tamaño 2048 bits, exponente público 65537
    // - ECDSA   → curva secp256r1
    KeyPairGenerator kpg = switch (norm) {
        case ED25519 -> KeyPairGenerator.getInstance(ED25519);
        case RSA -> {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(new RSAKeyGenParameterSpec(2048, BigInteger.valueOf(65537)));
            yield g;
        }
        default -> {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            yield g;
        }
    };
    // ────────────────────────────────────────────────────────────────────────

    // FRAGMENTO A-2 ─────────────────────────────────────────────────────────
    // Genera un identificador único y almacena el par en el keyStore.
    String keyId = UUID.randomUUID().toString();
    keyStore.put(keyId, new KeyPairEntry(kpg.generateKeyPair(), norm));
    // ────────────────────────────────────────────────────────────────────────

    return keyId;
}
```

### Helpers de apoyo (ya provistos en la plantilla)

`normalizeAlgorithm` estandariza el nombre del algoritmo sin importar mayúsculas:

```java
private String normalizeAlgorithm(String algorithm) {
    if (algorithm == null) throw new IllegalArgumentException("El algoritmo no puede ser nulo");
    return switch (algorithm.toUpperCase()) {
        case "ED25519" -> ED25519;
        case "ECDSA", "EC" -> ECDSA;
        case "RSA" -> RSA;
        default -> throw new IllegalArgumentException(
                "Algoritmo no soportado: " + algorithm + ". Use ECDSA, Ed25519 o RSA");
    };
}
```

`signatureAlgorithm` mapea el nombre lógico al identificador JCA que necesita `Signature.getInstance`:

```java
private String signatureAlgorithm(String algorithm) {
    return switch (algorithm) {
        case ED25519 -> "Ed25519";
        case RSA -> "SHA256withRSA";
        default -> "SHA256withECDSA";
    };
}
```

`getEntry` recupera el par de claves del almacén o lanza excepción si no existe:

```java
private KeyPairEntry getEntry(String keyId) {
    KeyPairEntry entry = keyStore.get(keyId);
    if (entry == null) throw new KeyNotFoundException(keyId);
    return entry;
}
```

---

## ✍️ PARTE B — Proceso de firma

El proceso de firma tiene **tres pasos internos** bien diferenciados. Completa cada uno de forma ordenada.

---

### B-1 · Hashear el texto con SHA-256

#### ¿Por qué se hashea?

La firma asimétrica opera matemáticamente sobre un bloque de datos de tamaño fijo. El texto a firmar puede tener
cualquier longitud, por eso se aplica primero SHA-256 para producir siempre un resumen de 256 bits (32 bytes) antes de
firmar.

#### Fragmento a completar — `DSService.java`

```java
// FRAGMENTO B-1 ─────────────────────────────────────────────────────────────
// Calcula el hash SHA-256 del texto en bytes.
// MessageDigest.getInstance("SHA-256") obtiene la implementación del algoritmo.
// .digest(data) aplica el hash y devuelve el resultado como byte[].
private byte[] hashSHA256(byte[] data) throws Exception {
    return MessageDigest.getInstance("SHA-256").digest(data);
}
// ────────────────────────────────────────────────────────────────────────────
```

#### Dónde se llama dentro de `sign`

```java
byte[] hash = hashSHA256(plainText);
String hashHex = HexFormat.of().formatHex(hash);   // para mostrar en la respuesta
```

---

### B-2 · Inicializar el objeto `Signature` para firmar

#### ¿Qué hace `Signature`?

`java.security.Signature` es la clase JCA que encapsula el algoritmo de firma digital. Debe inicializarse con la **clave
privada** para firmar, o con la **clave pública** para verificar.

#### Fragmento a completar — `DSService.java` (dentro de `sign`)

```java
// FRAGMENTO B-2 ─────────────────────────────────────────────────────────────
// Recupera el par de claves del almacén, obtiene el nombre JCA del algoritmo
// e inicializa Signature con la clave PRIVADA para firmar.
KeyPairEntry entry = getEntry(keyId);
String sigAlgo = signatureAlgorithm(norm);

Signature sig = Signature.getInstance(sigAlgo);
sig.

initSign(entry.keyPair().

getPrivate());
// ────────────────────────────────────────────────────────────────────────────
```

---

### B-3 · Cargar el hash y ejecutar la firma

#### Fragmento a completar — `DSService.java` (dentro de `sign`)

```java
// FRAGMENTO B-3 ─────────────────────────────────────────────────────────────
// Se carga el HASH (no el texto plano) en el objeto Signature,
// y se ejecuta la operación de firma. El resultado es un byte[] con la firma.
sig.update(hash);

byte[] firma = sig.sign();
// ────────────────────────────────────────────────────────────────────────────
```

> ⚠️ Nota importante: `sig.update` recibe el **hash**, no el texto original. La firma matemática se aplica sobre el
> resumen SHA-256, no sobre el mensaje completo.

---

### B-4 · Ensamblar la respuesta en el controlador

El controlador recibe el texto plano del cliente, lo convierte a bytes y llama al servicio. Luego empaqueta el hash y la
firma en un `SignResponse`.

#### Fragmento a completar — `DSController.java`

```java
// FRAGMENTO B-4 ─────────────────────────────────────────────────────────────
// El campo "data" llega como texto plano (String). Se convierte a bytes UTF-8.
// Se llama al servicio que devuelve Object[]{ hashHex, firma[] }.
// Se decodifica cada elemento y se construye la respuesta.
@PostMapping("/sign")
public ResponseEntity<SignResponse> sign(@RequestBody SignRequest request) throws Exception {
    byte[] plainText = request.data().getBytes(StandardCharsets.UTF_8);
    Object[] result = DSService.sign(request.keyId(), request.algorithm(), plainText);
    String hashHex = (String) result[0];
    byte[] firma = (byte[]) result[1];
    return ResponseEntity.ok(new SignResponse(
            request.keyId(),
            request.algorithm(),
            hashHex,
            Base64.getEncoder().encodeToString(firma)
    ));
}
// ────────────────────────────────────────────────────────────────────────────
```

#### Método completo `sign` en `DSService` (referencia)

Una vez completados los cuatro fragmentos anteriores, el método completo queda así:

```java
public Object[] sign(String keyId, String algorithm, byte[] plainText) throws Exception {
    String norm = normalizeAlgorithm(algorithm);

    // B-1: calcular hash
    byte[] hash = hashSHA256(plainText);
    String hashHex = HexFormat.of().formatHex(hash);

    // B-2: inicializar Signature con clave privada
    KeyPairEntry entry = getEntry(keyId);
    String sigAlgo = signatureAlgorithm(norm);
    Signature sig = Signature.getInstance(sigAlgo);
    sig.initSign(entry.keyPair().getPrivate());

    // B-3: cargar hash y firmar
    sig.update(hash);
    byte[] firma = sig.sign();

    return new Object[]{hashHex, firma};
}
```

---

## ✅ PARTE C — Proceso de verificación

La verificación es el proceso inverso: en lugar de generar una firma nueva, se comprueba si una firma existente es
válida para un mensaje dado.

---

### C-1 · Recalcular el hash del texto recibido

#### ¿Por qué recalcular?

El verificador no recibe el hash; recibe el texto plano. Debe calcular su propio SHA-256 del texto para compararlo con
lo que está codificado en la firma.

#### Fragmento a completar — `DSService.java` (dentro de `verify`)

```java
// FRAGMENTO C-1 ─────────────────────────────────────────────────────────────
// Se recalcula el SHA-256 del texto recibido, igual que en el proceso de firma.
// Si el texto fue alterado, este hash será diferente y la verificación fallará.
byte[] hash = hashSHA256(plainText);
// ────────────────────────────────────────────────────────────────────────────
```

---

### C-2 · Inicializar el objeto `Signature` para verificar

La diferencia clave respecto a la firma: se usa `initVerify` con la **clave pública**, no `initSign` con la privada.

#### Fragmento a completar — `DSService.java` (dentro de `verify`)

```java
// FRAGMENTO C-2 ─────────────────────────────────────────────────────────────
// Se recupera la entrada del almacén y se inicializa Signature con la clave
// PÚBLICA para la operación de verificación.
KeyPairEntry entry = getEntry(keyId);
String sigAlgo = signatureAlgorithm(norm);
Signature sig = Signature.getInstance(sigAlgo);
sig.

initVerify(entry.keyPair().

getPublic());
// ────────────────────────────────────────────────────────────────────────────
```

---

### C-3 · Cargar el hash y ejecutar la verificación

#### Fragmento a completar — `DSService.java` (dentro de `verify`)

```java
// FRAGMENTO C-3 ─────────────────────────────────────────────────────────────
// Se carga el hash recalculado y se verifica contra la firma recibida.
// sig.verify devuelve true si la firma es matemáticamente válida.
sig.update(hash);

boolean valida = sig.verify(firma);
// ────────────────────────────────────────────────────────────────────────────
```

---

### C-4 · Ensamblar la respuesta en el controlador

#### Fragmento a completar — `DSController.java`

```java
// FRAGMENTO C-4 ─────────────────────────────────────────────────────────────
// "data" llega como texto plano; "signature" llega en Base64 y debe decodificarse.
// El servicio devuelve un boolean que se incluye directamente en la respuesta.
@PostMapping("/verify")
public ResponseEntity<Map<String, Object>> verify(@RequestBody VerifyRequest request) throws Exception {
    byte[] plainText = request.data().getBytes(StandardCharsets.UTF_8);
    byte[] firma = Base64.getDecoder().decode(request.signature());
    boolean valida = DSService.verify(
            request.keyId(), request.algorithm(), plainText, firma);
    return ResponseEntity.ok(Map.of("valid", valida));
}
// ────────────────────────────────────────────────────────────────────────────
```

#### Método completo `verify` en `DSService` (referencia)

```java
public boolean verify(String keyId, String algorithm, byte[] plainText, byte[] firma) throws Exception {
    String norm = normalizeAlgorithm(algorithm);

    // C-1: recalcular hash
    byte[] hash = hashSHA256(plainText);

    // C-2: inicializar Signature con clave pública
    KeyPairEntry entry = getEntry(keyId);
    String sigAlgo = signatureAlgorithm(norm);
    Signature sig = Signature.getInstance(sigAlgo);
    sig.initVerify(entry.keyPair().getPublic());

    // C-3: cargar hash y verificar
    sig.update(hash);
    boolean valida = sig.verify(firma);

    return valida;
}
```

---

## 🧪 PARTE D — Pruebas

Con la aplicación corriendo (`mvn spring-boot:run` o desde el IDE), prueba cada algoritmo con los siguientes pasos.

### D-1 · Generar un par de claves

```bash
curl -X POST "http://localhost:8080/api/keys/generate?algorithm=ECDSA"
```

```json
{
  "keyId": "a1b2c3d4-...",
  "algorithm": "ECDSA"
}
```

Guarda el `keyId`, lo necesitas en los siguientes pasos.

---

### D-2 · Firmar un mensaje

```bash
curl -X POST http://localhost:8080/api/sign \
  -H "Content-Type: application/json" \
  -d '{
    "keyId":     "<keyId del paso anterior>",
    "algorithm": "ECDSA",
    "data":      "Hola mundo"
  }'
```

```json
{
  "keyId": "a1b2c3d4-...",
  "algorithm": "ECDSA",
  "dataHash": "185f8db32921bd46d35cc2e13b7cf5b...",
  "signature": "MEQCIFi9..."
}
```

Observa que `data` viaja como texto plano y el backend devuelve `dataHash` (el SHA-256 calculado internamente) junto con
la firma.

---

### D-3 · Verificar la firma original (debe retornar `true`)

```bash
curl -X POST http://localhost:8080/api/verify \
  -H "Content-Type: application/json" \
  -d '{
    "keyId":     "<keyId>",
    "algorithm": "ECDSA",
    "data":      "Hola mundo",
    "signature": "<signature del paso D-2>"
  }'
```

```json
{
  "valid": true
}
```

---

### D-4 · Simular manipulación del mensaje (debe retornar `false`)

Cambia una sola letra del mensaje (por ejemplo `"Hola mundo"` → `"hola mundo"`) y repite el paso D-3. El hash cambiará y
la firma ya no coincidirá:

```json
{
  "valid": false
}
```

---

### D-5 · Repetir con Ed25519 y RSA

Repite los pasos D-1 a D-4 usando `"algorithm": "Ed25519"` y luego `"algorithm": "RSA"`. Los tres algoritmos deben
comportarse igual desde el punto de vista del cliente.

---

## 📊 Diagrama del flujo completo

```
 Frontend (Index.html)             Controller                   Service
 ─────────────────────             ──────────                   ───────

 POST /api/sign
 { data: "Hola mundo" }
        │
        ▼
                         plainText = data.getBytes(UTF_8)          │
                                │                                   │
                                └──── sign(keyId, algo, bytes) ────►│
                                                                     │
                                                          [B-1] hash = SHA-256(bytes)
                                                          [B-2] sig.initSign(privateKey)
                                                          [B-3] sig.update(hash)
                                                                firma = sig.sign()
                                                                     │
                         ◄──── Object[]{ hashHex, firma[] } ────────┘
                                │
                         hashHex → dataHash
                         firma   → Base64
                                │
 ◄──── { dataHash, signature } ─┘


 POST /api/verify
 { data: "Hola mundo",
   signature: "MEQ..." }
        │
        ▼
                         plainText = data.getBytes(UTF_8)          │
                         firma     = Base64.decode(signature)       │
                                │                                   │
                                └─── verify(keyId, algo, bytes,    │
                                           firma) ─────────────────►│
                                                                     │
                                                          [C-1] hash = SHA-256(bytes)
                                                          [C-2] sig.initVerify(publicKey)
                                                          [C-3] sig.update(hash)
                                                               valida = sig.verify(firma)
                                                                     │
                         ◄──── boolean ──────────────────────────────┘
                                │
 ◄──── { valid: true/false } ──┘
```

---

## 🔬 Tabla comparativa de algoritmos

| Algoritmo | Curva / clave      | Identificador JCA | Firma típica | Determinista             |
|-----------|--------------------|-------------------|--------------|--------------------------|
| ECDSA     | secp256r1 (P-256)  | `SHA256withECDSA` | ~70 bytes    | No (usa nonce aleatorio) |
| Ed25519   | Curve25519         | `Ed25519`         | 64 bytes     | Sí                       |
| RSA-2048  | 2048 bits, e=65537 | `SHA256withRSA`   | 256 bytes    | Sí (PKCS#1 v1.5)         |

---

## 🎯 Checklist de practica

**Generación de claves**

- [ ] Fragmento A-1: `KeyPairGenerator` para Ed25519, RSA y ECDSA
- [ ] Fragmento A-2: generación de `keyId` y guardado en `keyStore`

**Firma**

- [ ] Fragmento B-1: método `hashSHA256` con `MessageDigest`
- [ ] Fragmento B-2: `Signature.getInstance` + `initSign` con clave privada
- [ ] Fragmento B-3: `sig.update(hash)` + `sig.sign()`
- [ ] Fragmento B-4: controller — conversión UTF-8 y ensamblado de `SignResponse`

**Verificación**

- [ ] Fragmento C-1: recalcular hash con `hashSHA256`
- [ ] Fragmento C-2: `Signature.getInstance` + `initVerify` con clave pública
- [ ] Fragmento C-3: `sig.update(hash)` + `sig.verify(firma)`
- [ ] Fragmento C-4: controller — decodificación Base64 de la firma

**Pruebas**

- [ ] ECDSA: firma válida → `true`, mensaje alterado → `false`
- [ ] Ed25519: firma válida → `true`, mensaje alterado → `false`
- [ ] RSA: firma válida → `true`, mensaje alterado → `false`
