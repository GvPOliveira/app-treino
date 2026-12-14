package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Monta a resposta HTTP de um PDF: o tipo certo e o nome do arquivo pra baixar. */
final class RespostaPdf {

    private RespostaPdf() {
    }

    static ResponseEntity<byte[]> evolucao(EstatisticasResponse dados, byte[] pdf) {
        String arquivo = "aryfit-evolucao-" + dados.fim() + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                // "attachment": o navegador baixa em vez de abrir no lugar da tela
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(arquivo).build().toString())
                // Dados pessoais: nada de guardar cópia em cache no caminho
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf);
    }
}
