package io.github.gvpoliveira.apptreino.exception;

/** Vira 404. Também é usada quando o recurso existe mas é de outra pessoa: não contamos que ele existe. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
