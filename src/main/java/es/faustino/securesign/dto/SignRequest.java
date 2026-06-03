package es.faustino.securesign.dto;

public record SignRequest(
        String keyId,
        String algorithm,
        String data
) {
}
