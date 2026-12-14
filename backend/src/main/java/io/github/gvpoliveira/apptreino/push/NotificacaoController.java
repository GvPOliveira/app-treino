package io.github.gvpoliveira.apptreino.push;

import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificacaoController {

    private final ChavesVapid chaves;
    private final NotificacaoService notificacoes;
    private final AgendaDeDescanso agenda;

    public NotificacaoController(ChavesVapid chaves, NotificacaoService notificacoes, AgendaDeDescanso agenda) {
        this.chaves = chaves;
        this.notificacoes = notificacoes;
        this.agenda = agenda;
    }

    public record ChaveResponse(String chavePublica) {
    }

    @GetMapping("/api/notificacoes/chave")
    public ChaveResponse chave() {
        return new ChaveResponse(chaves.publica());
    }

    @PostMapping("/api/notificacoes/inscricoes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inscrever(@RequestBody @Valid InscricaoRequest dados, @AuthenticationPrincipal UsuarioLogado usuario) {
        notificacoes.inscrever(usuario.getId(), dados);
    }

    @PostMapping("/api/aluno/descanso")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void comecarDescanso(@RequestBody @Valid DescansoRequest dados, @AuthenticationPrincipal UsuarioLogado aluno) {
        agenda.agendar(aluno.getId(), dados);
    }

    @DeleteMapping("/api/aluno/descanso")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelarDescanso(@AuthenticationPrincipal UsuarioLogado aluno) {
        agenda.cancelar(aluno.getId());
    }
}
