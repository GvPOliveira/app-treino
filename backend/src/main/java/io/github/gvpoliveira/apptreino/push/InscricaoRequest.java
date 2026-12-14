package io.github.gvpoliveira.apptreino.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** O que o navegador devolve em pushManager.subscribe(), do jeito que ele manda (subscription.toJSON()). */
public record InscricaoRequest(
        @NotBlank(message = "Endereço de notificação inválido.")
        @Size(max = 1000, message = "Endereço de notificação inválido.")
        String endpoint,

        @NotNull(message = "Chaves da notificação ausentes.")
        @Valid
        Chaves keys) {

    public record Chaves(
            @NotBlank(message = "Chaves da notificação ausentes.")
            @Size(max = 200, message = "Chaves da notificação inválidas.")
            String p256dh,

            @NotBlank(message = "Chaves da notificação ausentes.")
            @Size(max = 100, message = "Chaves da notificação inválidas.")
            String auth) {
    }
}
