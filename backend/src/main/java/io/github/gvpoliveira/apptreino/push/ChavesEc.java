package io.github.gvpoliveira.apptreino.push;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * Chaves de curva elíptica P-256 no formato "cru" que o Web Push usa: a pública com
 * 65 bytes (0x04, x e y) e a privada com 32 bytes. O Java guarda as chaves como objetos;
 * aqui fica a conversão nos dois sentidos, além do Base64 "URL safe" sem "=" no fim.
 */
final class ChavesEc {

    private static final ECParameterSpec P256 = parametrosP256();

    private ChavesEc() {
    }

    static KeyPair gerarPar() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
            gerador.initialize(new ECGenParameterSpec("secp256r1"));
            return gerador.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("O Java deste servidor não gera chaves P-256.", e);
        }
    }

    static ECPublicKey publica(byte[] crua) {
        if (crua.length != 65 || crua[0] != 0x04) {
            throw new IllegalArgumentException("Chave pública P-256 inválida.");
        }
        ECPoint ponto = new ECPoint(new BigInteger(1, Arrays.copyOfRange(crua, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(crua, 33, 65)));
        try {
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(ponto, P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave pública P-256 inválida.", e);
        }
    }

    static ECPrivateKey privada(byte[] crua) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, crua), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave privada P-256 inválida.", e);
        }
    }

    static byte[] crua(ECPublicKey chave) {
        byte[] saida = new byte[65];
        saida[0] = 0x04;
        copiar32(chave.getW().getAffineX(), saida, 1);
        copiar32(chave.getW().getAffineY(), saida, 33);
        return saida;
    }

    static byte[] crua(ECPrivateKey chave) {
        byte[] saida = new byte[32];
        copiar32(chave.getS(), saida, 0);
        return saida;
    }

    static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] deBase64Url(String texto) {
        return Base64.getUrlDecoder().decode(texto.strip());
    }

    // BigInteger pode vir com um byte de sinal a mais ou com menos de 32 bytes: ajusta pra 32
    private static void copiar32(BigInteger numero, byte[] destino, int posicao) {
        byte[] bytes = numero.toByteArray();
        int inicio = Math.max(0, bytes.length - 32);
        int tamanho = bytes.length - inicio;
        System.arraycopy(bytes, inicio, destino, posicao + 32 - tamanho, tamanho);
    }

    private static ECParameterSpec parametrosP256() {
        try {
            AlgorithmParameters parametros = AlgorithmParameters.getInstance("EC");
            parametros.init(new ECGenParameterSpec("secp256r1"));
            return parametros.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
