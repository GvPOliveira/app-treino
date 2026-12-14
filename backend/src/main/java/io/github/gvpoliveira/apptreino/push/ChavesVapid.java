package io.github.gvpoliveira.apptreino.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * O par de chaves VAPID do AryFit. Com ele o servidor assina cada notificação, e a Apple
 * ou o Google conferem que ela veio de quem o navegador autorizou.
 * <p>
 * De onde vem: das variáveis APP_PUSH_CHAVE_PUBLICA e APP_PUSH_CHAVE_PRIVADA, se existirem.
 * Senão, o app gera um par na primeira vez que sobe e guarda no banco (tabela chave_vapid).
 * As chaves não podem mudar depois: as inscrições dos celulares ficam presas à chave pública.
 */
@Component
public class ChavesVapid {

    private static final Logger log = LoggerFactory.getLogger(ChavesVapid.class);

    private final KeyPair par;
    private final String publicaBase64;
    private final String assunto;
    private final Clock clock;

    public ChavesVapid(JdbcTemplate jdbc, Clock clock,
                       @Value("${app.push.chave-publica:}") String publicaConfigurada,
                       @Value("${app.push.chave-privada:}") String privadaConfigurada,
                       @Value("${app.push.assunto:https://github.com/GvPOliveira/app-treino}") String assunto) {
        this.clock = clock;
        this.assunto = assunto;
        if (!publicaConfigurada.isBlank() && !privadaConfigurada.isBlank()) {
            this.par = parDe(publicaConfigurada, privadaConfigurada);
        } else {
            this.par = doBancoOuNovo(jdbc);
        }
        this.publicaBase64 = ChavesEc.base64Url(ChavesEc.crua((ECPublicKey) par.getPublic()));
    }

    /** A chave pública, que o navegador precisa pra se inscrever (applicationServerKey). */
    public String publica() {
        return publicaBase64;
    }

    /**
     * O cabeçalho Authorization de um envio: um JWT assinado (ES256) que vale por 12 horas
     * para o serviço daquele endpoint (aud), mais a chave pública.
     */
    public String autorizacao(String origemDoServico) {
        long expira = clock.instant().plus(Duration.ofHours(12)).getEpochSecond();
        String cabecalho = base64Json("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        String dados = base64Json("{\"aud\":\"" + origemDoServico + "\",\"exp\":" + expira
                + ",\"sub\":\"" + assunto + "\"}");
        String assinado = cabecalho + "." + dados;
        try {
            // P1363 = assinatura em 64 bytes (r e s), o formato que o JWT usa
            Signature ecdsa = Signature.getInstance("SHA256withECDSAinP1363Format");
            ecdsa.initSign(par.getPrivate());
            ecdsa.update(assinado.getBytes(StandardCharsets.US_ASCII));
            return "vapid t=" + assinado + "." + ChavesEc.base64Url(ecdsa.sign()) + ", k=" + publicaBase64;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível assinar a notificação.", e);
        }
    }

    KeyPair par() {
        return par;
    }

    private static String base64Json(String json) {
        return ChavesEc.base64Url(json.getBytes(StandardCharsets.UTF_8));
    }

    private static KeyPair parDe(String publica, String privada) {
        return new KeyPair(ChavesEc.publica(ChavesEc.deBase64Url(publica)),
                ChavesEc.privada(ChavesEc.deBase64Url(privada)));
    }

    private static KeyPair doBancoOuNovo(JdbcTemplate jdbc) {
        List<KeyPair> salvo = jdbc.query("select publica, privada from chave_vapid where id = 1",
                (linha, n) -> parDe(linha.getString("publica"), linha.getString("privada")));
        if (!salvo.isEmpty()) {
            return salvo.getFirst();
        }
        KeyPair novo = ChavesEc.gerarPar();
        // "on conflict do nothing": se duas instâncias subirem juntas, vale a primeira
        jdbc.update("insert into chave_vapid (id, publica, privada) values (1, ?, ?) on conflict (id) do nothing",
                ChavesEc.base64Url(ChavesEc.crua((ECPublicKey) novo.getPublic())),
                ChavesEc.base64Url(ChavesEc.crua((ECPrivateKey) novo.getPrivate())));
        log.info("Par de chaves das notificações criado e guardado no banco.");
        return doBancoOuNovo(jdbc);
    }
}
