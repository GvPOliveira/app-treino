package io.github.gvpoliveira.apptreino.exception;

import io.github.gvpoliveira.apptreino.dto.ErroResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Objects;

/**
 * Transforma exceções em respostas no formato do API.md: status HTTP + { "mensagem": "..." }.
 * <p>
 * Herda de ResponseEntityExceptionHandler, que já sabe o status certo de cada erro
 * do próprio Spring (JSON malformado = 400, rota inexistente = 404, método errado = 405...).
 * Aqui só trocamos o corpo dessas respostas pelo nosso formato.
 */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<ErroResponse> naoEncontrado(RecursoNaoEncontradoException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErroResponse(e.getMessage()));
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    ResponseEntity<ErroResponse> regraDeNegocio(RegraDeNegocioException e) {
        return ResponseEntity.badRequest().body(new ErroResponse(e.getMessage()));
    }

    /** Qualquer outro erro: registra no log com o detalhe e responde uma mensagem genérica. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErroResponse> inesperado(Exception e) {
        log.error("Erro inesperado", e);
        return ResponseEntity.internalServerError()
                .body(new ErroResponse("Algo deu errado no servidor. Tente de novo em instantes."));
    }

    /** Falha no @Valid: devolve a mensagem da primeira regra que falhou (as mensagens ficam nos DTOs). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        String mensagem = ex.getBindingResult().getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("Dados inválidos.");
        return ResponseEntity.status(status).headers(headers).body(new ErroResponse(mensagem));
    }

    /** Demais erros do Spring MVC: mantém o status que o Spring escolheu e troca só o corpo. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        String mensagem;
        if (statusCode.value() == HttpStatus.NOT_FOUND.value()) {
            mensagem = "Não encontrado.";
        } else if (statusCode.is4xxClientError()) {
            mensagem = "Requisição inválida. Confira os dados enviados.";
        } else {
            log.error("Erro no Spring MVC", ex);
            mensagem = "Algo deu errado no servidor. Tente de novo em instantes.";
        }
        return ResponseEntity.status(statusCode).headers(headers).body(new ErroResponse(mensagem));
    }
}
