package io.github.gvpoliveira.apptreino.exception;

/** Vira 400: o pedido chegou certo no formato, mas fere uma regra do app. A mensagem vai pro usuário. */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
