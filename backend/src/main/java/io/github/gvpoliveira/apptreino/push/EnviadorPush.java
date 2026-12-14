package io.github.gvpoliveira.apptreino.push;

/**
 * Entrega uma notificação já criptografada ao serviço de push (Apple, Google...).
 * É uma interface pra os testes trocarem o envio de verdade por um que só anota.
 */
public interface EnviadorPush {

    /** Devolve o status HTTP da resposta do serviço (201 = aceito; 404 ou 410 = inscrição não vale mais). */
    int enviar(String endpoint, byte[] corpo, String autorizacao);
}
