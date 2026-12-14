package io.github.gvpoliveira.apptreino.push;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;

import static org.assertj.core.api.Assertions.assertThat;

/** Confere a criptografia com o exemplo oficial da especificação (RFC 8291, apêndice A). */
class CriptografiaWebPushTest {

    private static byte[] b64(String texto) {
        return ChavesEc.deBase64Url(texto);
    }

    @Test
    void geraExatamenteOExemploDaRfc8291() {
        byte[] mensagem = "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8);
        KeyPair servidor = new KeyPair(
                ChavesEc.publica(b64("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")),
                ChavesEc.privada(b64("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        byte[] publicaDoNavegador = b64("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        byte[] auth = b64("BTBZMqHH6r4Tts7J_aSIgg");
        byte[] salt = b64("DGv6ra1nlYgDCS1FRnbzlw");

        byte[] corpo = CriptografiaWebPush.criptografar(mensagem, publicaDoNavegador, auth, servidor, salt);

        assertThat(ChavesEc.base64Url(corpo)).isEqualTo(
                "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void converteAsChavesNosDoisSentidos() {
        KeyPair par = ChavesEc.gerarPar();
        byte[] publica = ChavesEc.crua((java.security.interfaces.ECPublicKey) par.getPublic());
        byte[] privada = ChavesEc.crua((java.security.interfaces.ECPrivateKey) par.getPrivate());

        assertThat(publica).hasSize(65);
        assertThat(ChavesEc.crua(ChavesEc.publica(publica))).isEqualTo(publica);
        assertThat(ChavesEc.crua(ChavesEc.privada(privada))).isEqualTo(privada);
    }
}
