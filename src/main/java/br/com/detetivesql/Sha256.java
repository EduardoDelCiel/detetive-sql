package br.com.detetivesql;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Hash SHA-256 em hexadecimal: guarda tokens e respostas sem guardar o texto. */
public final class Sha256 {

    private Sha256() {
    }

    public static String hex(String texto) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        }
        catch (NoSuchAlgorithmException impossivel) {
            throw new IllegalStateException("Todo Java tem SHA-256", impossivel);
        }
    }
}
