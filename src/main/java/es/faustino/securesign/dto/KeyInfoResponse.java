package es.faustino.securesign.dto;

public record KeyInfoResponse(
        String keyId,
        String algorithm,
        String publicKey
) {
}
