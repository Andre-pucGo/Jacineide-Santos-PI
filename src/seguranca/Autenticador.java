package seguranca;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class Autenticador {
    private final byte[] hashEsperado;

    public Autenticador(String chaveConfigurada) {
        this.hashEsperado = gerarHashSha256(chaveConfigurada);
    }

    public boolean validar(String chaveInformada) {
        if (chaveInformada == null || chaveInformada.isBlank()) {
            return false;
        }
        byte[] hashRecebido = gerarHashSha256(chaveInformada.trim());
        return MessageDigest.isEqual(hashEsperado, hashRecebido);
    }

    private static byte[] gerarHashSha256(String valor) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(valor.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 indisponível", e);
        }
    }
}