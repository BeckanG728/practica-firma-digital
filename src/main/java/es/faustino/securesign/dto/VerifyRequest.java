package es.faustino.securesign.dto;

public record VerifyRequest(
        String keyId,
        String algorithm,
        String data,
        String signature
) {
}
