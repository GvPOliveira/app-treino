package io.github.gvpoliveira.apptreino.push;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Aviso de fim do descanso: inscrição do aparelho, agendamento, cancelamento e envio.
 * O envio de verdade (HTTP pra Apple/Google) é trocado por um que só anota o que receberia.
 */
@Import(NotificacaoTest.EnvioDeTeste.class)
class NotificacaoTest extends TesteDeIntegracao {

    private static final String ENDPOINT = "https://web.push.apple.com/QGuQyavXutnMGL2Jf";

    @org.springframework.beans.factory.annotation.Autowired
    private EnviadorAnotado enviador;

    private Usuario aluno;
    private KeyPair navegador;
    private byte[] auth;

    @BeforeEach
    void montarCenario() {
        enviador.envios.clear();
        enviador.status = 201;
        Usuario professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        // O "navegador": um par de chaves e um segredo, como o pushManager.subscribe() cria
        navegador = ChavesEc.gerarPar();
        auth = new byte[16];
        Arrays.fill(auth, (byte) 7);
    }

    @Test
    void devolveAChavePublicaPraOsNavegadores() throws Exception {
        String chave = mvc.perform(get("/api/notificacoes/chave").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"chavePublica\":\"([^\"]+)\".*", "$1");
        assertThat(ChavesEc.deBase64Url(chave)).hasSize(65).startsWith((byte) 4);
    }

    @Test
    void avisaQuandoODescansoAcabaComAMensagemCriptografada() throws Exception {
        inscrever(ENDPOINT).andExpect(status().isNoContent());

        descanso(1, "série 2 de Supino reto").andExpect(status().isNoContent());
        esperarEnvios(1);

        Envio envio = enviador.envios.getFirst();
        assertThat(envio.endpoint()).isEqualTo(ENDPOINT);
        assertThat(envio.autorizacao()).startsWith("vapid t=").contains(", k=");
        // Só o navegador consegue abrir: decifra com a chave privada dele
        assertThat(decifrar(envio.corpo()))
                .contains("\"titulo\":\"Descanso acabou\"")
                .contains("Hora da série 2 de Supino reto.")
                .contains("\"url\":\"aluno/treino.html?id=5\"");
    }

    @Test
    void cancelarOuMarcarOutraSerieTrocaOAviso() throws Exception {
        inscrever(ENDPOINT).andExpect(status().isNoContent());

        descanso(1, "série 2").andExpect(status().isNoContent());
        mvc.perform(delete("/api/aluno/descanso").with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        Thread.sleep(1500);
        assertThat(enviador.envios).isEmpty();

        descanso(2, "série 3").andExpect(status().isNoContent());
        descanso(1, "série 4").andExpect(status().isNoContent());
        esperarEnvios(1);
        Thread.sleep(1500);
        assertThat(enviador.envios).hasSize(1);
        assertThat(decifrar(enviador.envios.getFirst().corpo())).contains("série 4");
    }

    @Test
    void inscricaoQueOServicoNaoReconheceMaisEhApagada() throws Exception {
        inscrever(ENDPOINT).andExpect(status().isNoContent());
        enviador.status = 410;

        descanso(1, "série 2").andExpect(status().isNoContent());
        esperarEnvios(1);
        Thread.sleep(300);

        assertThat(jdbc.queryForObject("select count(*) from inscricao_push", Integer.class)).isZero();
    }

    @Test
    void soAceitaEnderecosDosServicosDeNotificacao() throws Exception {
        for (String endereco : List.of("http://web.push.apple.com/x", "https://localhost:8080/x",
                "https://apple.com.atacante.net/x", "nada")) {
            inscrever(endereco)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value("Endereço de notificação inválido."));
        }
    }

    @Test
    void professoraNaoAgendaDescanso() throws Exception {
        Usuario professora = cenario.professora("Bia", "bia");
        mvc.perform(post("/api/aluno/descanso").with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"segundos\": 60, \"proximo\": \"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void descansoForaDoLimiteResponde400() throws Exception {
        descanso(901, "série 2")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O descanso vai de 1 a 900 segundos."));
    }

    // ---------- Ajudantes ----------

    private ResultActions inscrever(String endpoint) throws Exception {
        String corpo = """
                {"endpoint": "%s", "keys": {"p256dh": "%s", "auth": "%s"}}
                """.formatted(endpoint, ChavesEc.base64Url(ChavesEc.crua((ECPublicKey) navegador.getPublic())),
                ChavesEc.base64Url(auth));
        return mvc.perform(post("/api/notificacoes/inscricoes").with(logadoComo(aluno)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions descanso(int segundos, String proximo) throws Exception {
        return mvc.perform(post("/api/aluno/descanso").with(logadoComo(aluno)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"segundos\": %d, \"proximo\": \"%s\", \"treinoId\": 5}".formatted(segundos, proximo)));
    }

    private void esperarEnvios(int quantos) throws InterruptedException {
        for (int i = 0; i < 50 && enviador.envios.size() < quantos; i++) {
            Thread.sleep(100);
        }
        assertThat(enviador.envios).hasSizeGreaterThanOrEqualTo(quantos);
    }

    /** O que o navegador faz ao receber: o caminho inverso da RFC 8291. */
    private String decifrar(byte[] corpo) throws Exception {
        byte[] salt = Arrays.copyOfRange(corpo, 0, 16);
        int tamanhoDaChave = corpo[20];
        byte[] publicaDoServidor = Arrays.copyOfRange(corpo, 21, 21 + tamanhoDaChave);
        byte[] cifrado = Arrays.copyOfRange(corpo, 21 + tamanhoDaChave, corpo.length);

        KeyAgreement ecdh = KeyAgreement.getInstance("ECDH");
        ecdh.init(navegador.getPrivate());
        ecdh.doPhase(ChavesEc.publica(publicaDoServidor), true);
        byte[] publicaDoNavegador = ChavesEc.crua((ECPublicKey) navegador.getPublic());

        byte[] prkChave = hmac(auth, ecdh.generateSecret());
        ByteArrayOutputStream info = new ByteArrayOutputStream();
        info.writeBytes("WebPush: info\0".getBytes(StandardCharsets.US_ASCII));
        info.writeBytes(publicaDoNavegador);
        info.writeBytes(publicaDoServidor);
        info.write(1);
        byte[] prk = hmac(salt, hmac(prkChave, info.toByteArray()));
        byte[] cek = Arrays.copyOf(hmac(prk, "Content-Encoding: aes128gcm\0\1".getBytes(StandardCharsets.US_ASCII)), 16);
        byte[] nonce = Arrays.copyOf(hmac(prk, "Content-Encoding: nonce\0\1".getBytes(StandardCharsets.US_ASCII)), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] aberto = aes.doFinal(cifrado);
        assertThat(aberto[aberto.length - 1]).isEqualTo((byte) 2); // marca de último registro
        return new String(aberto, 0, aberto.length - 1, StandardCharsets.UTF_8);
    }

    private static byte[] hmac(byte[] chave, byte[] dados) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    record Envio(String endpoint, byte[] corpo, String autorizacao) {
    }

    static class EnviadorAnotado implements EnviadorPush {
        final List<Envio> envios = new CopyOnWriteArrayList<>();
        volatile int status = 201;

        @Override
        public int enviar(String endpoint, byte[] corpo, String autorizacao) {
            envios.add(new Envio(endpoint, corpo, autorizacao));
            return status;
        }
    }

    @TestConfiguration
    static class EnvioDeTeste {
        @Bean
        @Primary
        EnviadorAnotado enviadorAnotado() {
            return new EnviadorAnotado();
        }
    }
}
