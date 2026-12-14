package io.github.gvpoliveira.apptreino.push;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

/**
 * Criptografa a mensagem de uma notificação como o Web Push exige (RFC 8291, com o
 * formato "aes128gcm" da RFC 8188). Só o navegador do aluno consegue ler: nem a Apple
 * nem o Google, que entregam a notificação, veem o conteúdo.
 * <p>
 * Resumo: um par de chaves novo a cada mensagem + a chave pública do navegador geram um
 * segredo em comum (ECDH); dele saem a chave e o nonce do AES-GCM (via HKDF).
 */
public final class CriptografiaWebPush {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int TAMANHO_DO_REGISTRO = 4096;

    private CriptografiaWebPush() {
    }

    /**
     * @param chavePublicaDoNavegador "p256dh" da inscrição (65 bytes)
     * @param segredoDoNavegador      "auth" da inscrição (16 bytes)
     */
    public static byte[] criptografar(byte[] mensagem, byte[] chavePublicaDoNavegador, byte[] segredoDoNavegador) {
        byte[] salt = new byte[16];
        ALEATORIO.nextBytes(salt);
        return criptografar(mensagem, chavePublicaDoNavegador, segredoDoNavegador, ChavesEc.gerarPar(), salt);
    }

    /** Com o par de chaves e o salt fixos: só pros testes conferirem com o exemplo da RFC. */
    static byte[] criptografar(byte[] mensagem, byte[] chavePublicaDoNavegador, byte[] segredoDoNavegador,
                               KeyPair parDoServidor, byte[] salt) {
        try {
            byte[] publicaDoServidor = ChavesEc.crua((ECPublicKey) parDoServidor.getPublic());

            KeyAgreement ecdh = KeyAgreement.getInstance("ECDH");
            ecdh.init(parDoServidor.getPrivate());
            ecdh.doPhase(ChavesEc.publica(chavePublicaDoNavegador), true);
            byte[] segredoEcdh = ecdh.generateSecret();

            // Mistura o segredo do ECDH com o "auth" do navegador
            byte[] prkChave = hmac(segredoDoNavegador, segredoEcdh);
            byte[] infoChave = juntar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII),
                    chavePublicaDoNavegador, publicaDoServidor, new byte[] {1});
            byte[] ikm = hmac(prkChave, infoChave);

            // Chave (16 bytes) e nonce (12 bytes) do AES-GCM
            byte[] prk = hmac(salt, ikm);
            byte[] cek = Arrays.copyOf(hmac(prk, info("aes128gcm")), 16);
            byte[] nonce = Arrays.copyOf(hmac(prk, info("nonce")), 12);

            // Um registro só: a mensagem + 0x02 (marca de "último registro")
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            byte[] cifrado = aes.doFinal(juntar(mensagem, new byte[] {2}));

            // Cabeçalho: salt, tamanho do registro, tamanho da chave e a chave pública do servidor
            ByteBuffer cabecalho = ByteBuffer.allocate(16 + 4 + 1 + publicaDoServidor.length);
            cabecalho.put(salt).putInt(TAMANHO_DO_REGISTRO).put((byte) publicaDoServidor.length).put(publicaDoServidor);
            return juntar(cabecalho.array(), cifrado);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível criptografar a notificação.", e);
        }
    }

    private static byte[] info(String tipo) {
        return ("Content-Encoding: " + tipo + "\0\1").getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] hmac(byte[] chave, byte[] dados) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    private static byte[] juntar(byte[]... partes) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (byte[] parte : partes) {
            saida.writeBytes(parte);
        }
        return saida.toByteArray();
    }
}
