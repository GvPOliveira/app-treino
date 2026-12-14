package io.github.gvpoliveira.apptreino.push;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Envia de verdade, por HTTP, com o cliente que já vem no Java. */
@Component
public class EnviadorWebPush implements EnviadorPush {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Override
    public int enviar(String endpoint, byte[] corpo, String autorizacao) {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", autorizacao)
                .header("Content-Encoding", "aes128gcm")
                .header("Content-Type", "application/octet-stream")
                // Aviso de descanso: se não chegar em 1 minuto, já não serve mais
                .header("TTL", "60")
                .header("Urgency", "high")
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo))
                .build();
        try {
            return http.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            return -1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return -1;
        }
    }
}
