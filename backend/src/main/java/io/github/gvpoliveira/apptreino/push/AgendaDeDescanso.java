package io.github.gvpoliveira.apptreino.push;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Agenda o aviso de fim do descanso. Cada usuário tem no máximo um aviso pendente:
 * marcar outra série troca o aviso, desmarcar cancela.
 * <p>
 * Fica só na memória: se o app reiniciar durante um descanso, aquele aviso se perde.
 * Pra um descanso de alguns minutos, enquanto o aluno está usando o app (e o servidor
 * está acordado), é um risco pequeno; guardar no banco seria complicar sem ganho.
 */
@Component
public class AgendaDeDescanso {

    private static final Logger log = LoggerFactory.getLogger(AgendaDeDescanso.class);

    private final NotificacaoService notificacoes;
    private final ScheduledExecutorService relogio = Executors.newSingleThreadScheduledExecutor(tarefa -> {
        Thread thread = new Thread(tarefa, "aviso-de-descanso");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<Long, ScheduledFuture<?>> pendentes = new ConcurrentHashMap<>();

    public AgendaDeDescanso(NotificacaoService notificacoes) {
        this.notificacoes = notificacoes;
    }

    public void agendar(Long usuarioId, DescansoRequest descanso) {
        String url = descanso.treinoId() == null ? "aluno/inicio.html" : "aluno/treino.html?id=" + descanso.treinoId();
        ScheduledFuture<?> novo = relogio.schedule(() -> avisar(usuarioId, descanso.proximo(), url),
                descanso.segundos(), TimeUnit.SECONDS);
        ScheduledFuture<?> anterior = pendentes.put(usuarioId, novo);
        if (anterior != null) {
            anterior.cancel(false);
        }
    }

    public void cancelar(Long usuarioId) {
        ScheduledFuture<?> pendente = pendentes.remove(usuarioId);
        if (pendente != null) {
            pendente.cancel(false);
        }
    }

    private void avisar(Long usuarioId, String proximo, String url) {
        try {
            notificacoes.enviar(usuarioId, "Descanso acabou", "Hora da " + proximo + ".", url);
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o aviso de descanso.", e);
        }
    }

    @PreDestroy
    void parar() {
        relogio.shutdownNow();
    }
}
