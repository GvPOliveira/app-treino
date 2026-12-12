package io.github.gvpoliveira.apptreino.security;

import io.github.gvpoliveira.apptreino.model.Usuario;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freia quem tenta adivinhar a senha: depois de {@link #MAXIMO_DE_FALHAS} senhas erradas
 * seguidas para o mesmo login, esse login fica bloqueado por {@link #BLOQUEIO}.
 * Um login certo zera a contagem.
 * <p>
 * Conta por login, e não por IP: quem ataca troca de IP fácil, mas não sabe outros logins.
 * O custo é que alguém que saiba o login consegue bloquear a conta por 15 minutos;
 * para um app de duas pessoas, com logins que não aparecem em lugar nenhum, vale a troca.
 * <p>
 * Fica só na memória: reiniciar o app zera tudo. Com um servidor só, é o bastante;
 * com vários, a contagem teria que ir para o banco ou para um Redis.
 */
@Component
public class LimiteDeTentativas {

    static final int MAXIMO_DE_FALHAS = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(15);

    /** Acima disso, a cada falha nova o mapa é limpo dos registros vencidos (logins inventados enchem a memória). */
    private static final int LIMPAR_ACIMA_DE = 1_000;

    private record Falhas(int quantidade, Instant ultima) {
    }

    private final Map<String, Falhas> falhasPorLogin = new ConcurrentHashMap<>();
    private final Clock clock;

    public LimiteDeTentativas(Clock clock) {
        this.clock = clock;
    }

    /** Quanto falta para o login voltar a ser aceito; vazio se não está bloqueado. */
    public Optional<Duration> bloqueioRestante(String login) {
        Falhas falhas = falhasPorLogin.get(chave(login));
        if (falhas == null || falhas.quantidade() < MAXIMO_DE_FALHAS) {
            return Optional.empty();
        }
        Duration restante = Duration.between(clock.instant(), falhas.ultima().plus(BLOQUEIO));
        return restante.isPositive() ? Optional.of(restante) : Optional.empty();
    }

    public void registrarFalha(String login) {
        Instant agora = clock.instant();
        if (falhasPorLogin.size() > LIMPAR_ACIMA_DE) {
            falhasPorLogin.values().removeIf(falhas -> vencida(falhas, agora));
        }
        // merge() é atômico no ConcurrentHashMap: duas tentativas ao mesmo tempo não se perdem
        falhasPorLogin.merge(chave(login), new Falhas(1, agora), (anterior, nova) ->
                vencida(anterior, agora) ? nova : new Falhas(anterior.quantidade() + 1, agora));
    }

    public void registrarSucesso(String login) {
        falhasPorLogin.remove(chave(login));
    }

    /** Para os testes: cada teste começa sem falhas guardadas. */
    public void limpar() {
        falhasPorLogin.clear();
    }

    // Falhas antigas não contam: depois do tempo do bloqueio, a contagem recomeça
    private static boolean vencida(Falhas falhas, Instant agora) {
        return falhas.ultima().plus(BLOQUEIO).isBefore(agora);
    }

    // Mesma regra do login salvo no banco: " Gabriel " e "gabriel" são a mesma conta
    private static String chave(String login) {
        return login == null ? "" : Usuario.normalizarLogin(login);
    }
}
