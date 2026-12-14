package io.github.gvpoliveira.apptreino.push;

import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;

/** Guarda as inscrições de cada usuário e envia notificações pra todos os aparelhos dele. */
@Service
public class NotificacaoService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);

    /**
     * Só aceita endpoints dos serviços de notificação conhecidos. Sem isso, alguém logado
     * poderia cadastrar um endereço qualquer (até da rede interna do servidor) e fazer o
     * servidor enviar requisições pra lá: o ataque se chama SSRF.
     */
    private static final List<String> SERVICOS = List.of(
            ".push.apple.com", "fcm.googleapis.com", "android.googleapis.com",
            ".push.services.mozilla.com", ".notify.windows.com");

    private final InscricaoPushRepository inscricoes;
    private final UsuarioRepository usuarios;
    private final ChavesVapid chaves;
    private final EnviadorPush enviador;
    private final ObjectMapper json;
    private final Clock clock;

    public NotificacaoService(InscricaoPushRepository inscricoes, UsuarioRepository usuarios, ChavesVapid chaves,
                              EnviadorPush enviador, ObjectMapper json, Clock clock) {
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.chaves = chaves;
        this.enviador = enviador;
        this.json = json;
        this.clock = clock;
    }

    /** Cria a inscrição, ou atualiza se esse aparelho já estava inscrito. */
    @Transactional
    public void inscrever(Long usuarioId, InscricaoRequest dados) {
        validarEndpoint(dados.endpoint());
        var usuario = usuarios.getReferenceById(usuarioId);
        inscricoes.findByEndpoint(dados.endpoint()).ifPresentOrElse(
                existente -> existente.renovar(usuario, dados.keys().p256dh(), dados.keys().auth(), clock.instant()),
                () -> inscricoes.save(new InscricaoPush(usuario, dados.endpoint(), dados.keys().p256dh(),
                        dados.keys().auth(), clock.instant())));
    }

    /**
     * Envia pra todos os aparelhos do usuário. Inscrição que o serviço diz não existir
     * mais (404 ou 410: o app foi removido ou a permissão, tirada) é apagada.
     */
    @Transactional
    public void enviar(Long usuarioId, String titulo, String mensagem, String url) {
        byte[] conteudo = json.writeValueAsBytes(Map.of("titulo", titulo, "mensagem", mensagem, "url", url));
        for (InscricaoPush inscricao : inscricoes.findByUsuarioId(usuarioId)) {
            byte[] corpo = CriptografiaWebPush.criptografar(conteudo,
                    ChavesEc.deBase64Url(inscricao.getP256dh()), ChavesEc.deBase64Url(inscricao.getAuth()));
            int status = enviador.enviar(inscricao.getEndpoint(), corpo,
                    chaves.autorizacao(origem(inscricao.getEndpoint())));
            if (status == 404 || status == 410) {
                inscricoes.delete(inscricao);
            } else if (status < 200 || status >= 300) {
                log.warn("Serviço de notificação respondeu {} para a inscrição {}.", status, inscricao.getId());
            }
        }
    }

    private static void validarEndpoint(String endpoint) {
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException e) {
            throw new RegraDeNegocioException("Endereço de notificação inválido.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
        boolean conhecido = SERVICOS.stream().anyMatch(s -> s.startsWith(".") ? host.endsWith(s) : host.equals(s));
        if (!"https".equals(uri.getScheme()) || !conhecido) {
            throw new RegraDeNegocioException("Endereço de notificação inválido.");
        }
    }

    // O JWT do VAPID vale só pra origem do serviço (ex.: https://web.push.apple.com)
    private static String origem(String endpoint) {
        URI uri = URI.create(endpoint);
        return uri.getScheme() + "://" + uri.getAuthority();
    }
}
