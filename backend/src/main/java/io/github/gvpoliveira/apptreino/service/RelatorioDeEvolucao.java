package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.AbaixoDaFaixa;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioPorTipo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.DorRelatada;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Estagnado;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Frequencia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Ponto;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SemanaDeTreino;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * O PDF de evolução do aluno: as mesmas estatísticas da tela, em tabelas e texto.
 * Sem gráficos de propósito: o PDF é pra ler e mandar pra alguém analisar os números.
 * <p>
 * Usa as fontes padrão do PDF (Helvetica), que já têm os acentos do português.
 */
@Component
public class RelatorioDeEvolucao {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_CURTO = DateTimeFormatter.ofPattern("dd/MM");

    private static final Color ROXO = new Color(0x3B, 0x1A, 0x6E);
    private static final Color CINZA = new Color(0x55, 0x5B, 0x66);
    private static final Color FUNDO_CABECALHO = new Color(0xEE, 0xEA, 0xF6);
    private static final Color LINHA = new Color(0xD5, 0xD8, 0xDE);

    private static final Font TITULO = new Font(Font.HELVETICA, 18, Font.BOLD, ROXO);
    private static final Font SUBTITULO = new Font(Font.HELVETICA, 10, Font.NORMAL, CINZA);
    private static final Font SECAO = new Font(Font.HELVETICA, 13, Font.BOLD, ROXO);
    private static final Font TEXTO = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.BLACK);
    private static final Font NEGRITO = new Font(Font.HELVETICA, 10, Font.BOLD, Color.BLACK);
    private static final Font PEQUENO = new Font(Font.HELVETICA, 9, Font.NORMAL, CINZA);

    private final Clock clock;

    public RelatorioDeEvolucao(Clock clock) {
        this.clock = clock;
    }

    public byte[] gerar(EstatisticasResponse dados) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        // try-with-resources: fecha o documento (e termina de escrever o PDF) mesmo se der erro no meio
        try (Document documento = new Document(PageSize.A4, 40, 40, 40, 40)) {
            PdfWriter.getInstance(documento, saida);
            documento.addTitle("Evolução de " + dados.aluno().nome());
            documento.open();

            cabecalho(documento, dados);
            frequencia(documento, dados.frequencia());
            evolucao(documento, dados.exercicios());
            atencao(documento, dados.atencao());
            cardio(documento, dados.cardio());
            historico(documento, dados.exercicios());
        }
        return saida.toByteArray();
    }

    // ---------- Seções ----------

    private void cabecalho(Document documento, EstatisticasResponse dados) {
        documento.add(new Paragraph("Evolução de " + dados.aluno().nome(), TITULO));
        Paragraph sub = new Paragraph("AryFit · " + dados.periodo().getDescricao() + ": "
                + DIA.format(dados.inicio()) + " a " + DIA.format(dados.fim())
                + " · gerado em " + DIA.format(LocalDate.now(clock)), SUBTITULO);
        sub.setSpacingAfter(6);
        documento.add(sub);
        documento.add(new Paragraph("Só as séries de trabalho entram nas contas (o aquecimento fica de fora).",
                PEQUENO));
    }

    private void frequencia(Document documento, Frequencia frequencia) {
        secao(documento, "Frequência");
        String texto = frequencia.treinos() + (frequencia.treinos() == 1 ? " treino" : " treinos")
                + " no período, média de " + numero(frequencia.mediaPorSemana()) + " por semana";
        if (frequencia.metaSemanal() != null) {
            texto += " (a rotina prevê " + frequencia.metaSemanal() + " por semana)";
        }
        documento.add(new Paragraph(texto + ".", TEXTO));

        PdfPTable tabela = tabela(new float[]{3, 1}, "Semana", "Treinos");
        for (SemanaDeTreino semana : frequencia.semanas()) {
            celula(tabela, DIA_CURTO.format(semana.inicio()) + " a " + DIA_CURTO.format(semana.inicio().plusDays(6)));
            celula(tabela, String.valueOf(semana.treinos()));
        }
        tabela.setWidthPercentage(50);
        tabela.setHorizontalAlignment(Element.ALIGN_LEFT);
        documento.add(tabela);
    }

    private void evolucao(Document documento, List<EvolucaoExercicio> exercicios) {
        secao(documento, "Evolução por exercício");
        if (exercicios.isEmpty()) {
            documento.add(new Paragraph("Nenhum treino registrado no período.", TEXTO));
            return;
        }
        PdfPTable tabela = tabela(new float[]{4.2f, 2.2f, 2.2f, 1.6f, 3, 2.2f},
                "Exercício", "Primeiro", "Último", "Variação", "Recorde", "Situação");
        for (EvolucaoExercicio e : exercicios) {
            Ponto primeiro = e.pontos().getFirst();
            Ponto ultimo = e.pontos().getLast();
            celula(tabela, e.nome() + (e.cargaPorHalter() ? " (por halter)" : ""));
            celula(tabela, serie(e.semCarga(), e.porTempo(), primeiro.carga(), primeiro.reps()));
            celula(tabela, serie(e.semCarga(), e.porTempo(), ultimo.carga(), ultimo.reps()));
            celula(tabela, variacao(e));
            celula(tabela, serie(e.semCarga(), e.porTempo(), e.recorde().carga(), e.recorde().reps())
                    + " em " + DIA_CURTO.format(e.recorde().data()));
            celula(tabela, situacao(e));
        }
        documento.add(tabela);
    }

    private void atencao(Document documento, EstatisticasResponse.Atencao atencao) {
        secao(documento, "Pontos de atenção");
        List<String> itens = new ArrayList<>();
        for (Estagnado e : atencao.estagnados()) {
            itens.add(e.exercicio() + ": sem progresso há " + e.treinos() + " treinos (sem passar de "
                    + serie(e.semCarga(), e.porTempo(), e.carga(), e.reps())
                    + (e.cargaPorHalter() ? " por halter" : "") + ").");
        }
        for (AbaixoDaFaixa a : atencao.abaixoDaFaixa()) {
            String faixa = a.repsMin() + "–" + a.repsMax() + (a.porTempo() ? " s" : " repetições");
            String media = numero(a.mediaReps()) + (a.porTempo() ? " s" : "");
            itens.add(a.exercicio() + ": abaixo da faixa de " + faixa + " em " + a.vezes() + " de " + a.treinos()
                    + " treinos (média de " + media + ").");
        }
        if (itens.isEmpty()) {
            documento.add(new Paragraph("Nenhum exercício parado ou abaixo da faixa no período.", TEXTO));
        }
        itens.forEach(item -> documento.add(new Paragraph("• " + item, TEXTO)));

        if (atencao.dores().isEmpty()) {
            Paragraph nenhuma = new Paragraph("Nenhuma dor relatada no período.", TEXTO);
            nenhuma.setSpacingBefore(6);
            documento.add(nenhuma);
            return;
        }
        PdfPTable tabela = tabela("Dores relatadas", new float[]{1.4f, 4, 1, 3}, "Data", "Treino", "Nível", "Onde");
        for (DorRelatada dor : atencao.dores()) {
            celula(tabela, DIA_CURTO.format(dor.data()));
            celula(tabela, dor.treinoNome());
            celula(tabela, dor.nivel() + " de 10");
            celula(tabela, ondeDoeu(dor));
        }
        documento.add(tabela);
    }

    private void cardio(Document documento, EstatisticasResponse.CardioResumo cardio) {
        secao(documento, "Cardio");
        if (cardio.vezes() == 0) {
            documento.add(new Paragraph("Nenhum cardio no período.", TEXTO));
            return;
        }
        documento.add(new Paragraph(cardio.minutos() + " minutos em " + cardio.vezes()
                + (cardio.vezes() == 1 ? " cardio." : " cardios."), TEXTO));
        for (CardioPorTipo tipo : cardio.porTipo()) {
            documento.add(new Paragraph("• " + nomeDoCardio(tipo.tipo()) + ": " + tipo.minutos() + " min em "
                    + tipo.vezes() + (tipo.vezes() == 1 ? " vez" : " vezes"), TEXTO));
        }
    }

    /** Todas as séries de trabalho de cada treino: o detalhe pra quem for analisar. */
    private void historico(Document documento, List<EvolucaoExercicio> exercicios) {
        if (exercicios.isEmpty()) {
            return;
        }
        secao(documento, "Histórico por exercício");
        documento.add(new Paragraph(
                "Cada linha é um treino: as séries de trabalho, em carga × repetições (ou × tempo).", PEQUENO));
        for (EvolucaoExercicio e : exercicios) {
            // Uma tabela de uma coluna, sem bordas, por exercício: a OpenPDF mantém ela inteira na mesma
            // página (setKeepTogether), então o nome do exercício não fica sozinho no fim da folha
            PdfPTable bloco = new PdfPTable(1);
            bloco.setWidthPercentage(100);
            bloco.setSpacingBefore(10);
            bloco.setKeepTogether(true);
            bloco.addCell(linhaSemBorda(new Phrase(e.nome() + (e.cargaPorHalter() ? " (carga por halter)" : ""), NEGRITO)));
            for (Ponto ponto : e.pontos()) {
                String series = ponto.series().stream()
                        .map(s -> e.semCarga() ? quantidade(e.porTempo(), s.reps())
                                : numero(s.carga()) + " × " + quantidade(e.porTempo(), s.reps()))
                        .collect(Collectors.joining(", "));
                Phrase linha = new Phrase();
                linha.add(new Chunk(DIA_CURTO.format(ponto.data()) + ": ", NEGRITO));
                linha.add(new Chunk(series, TEXTO));
                bloco.addCell(linhaSemBorda(linha));
            }
            documento.add(bloco);
        }
    }

    // ---------- Peças ----------

    private static void secao(Document documento, String titulo) {
        Paragraph paragrafo = new Paragraph(titulo, SECAO);
        paragrafo.setSpacingBefore(16);
        paragrafo.setSpacingAfter(4);
        documento.add(paragrafo);
    }

    private static PdfPTable tabela(float[] larguras, String... cabecalhos) {
        return tabela(null, larguras, cabecalhos);
    }

    /**
     * {@code titulo} (opcional) vai dentro da tabela, como primeira linha do cabeçalho:
     * assim ele nunca fica sozinho no fim de uma página, separado das linhas.
     */
    private static PdfPTable tabela(String titulo, float[] larguras, String... cabecalhos) {
        PdfPTable tabela = new PdfPTable(larguras);
        tabela.setWidthPercentage(100);
        tabela.setSpacingBefore(6);
        if (titulo != null) {
            PdfPCell celula = new PdfPCell(new Phrase(titulo, NEGRITO));
            celula.setColspan(larguras.length);
            celula.setBorder(Rectangle.NO_BORDER);
            celula.setPaddingTop(4);
            celula.setPaddingBottom(6);
            celula.setPaddingLeft(0);
            tabela.addCell(celula);
        }
        // Repete o cabeçalho se a tabela quebrar de página
        tabela.setHeaderRows(titulo == null ? 1 : 2);
        for (String cabecalho : cabecalhos) {
            PdfPCell celula = new PdfPCell(new Phrase(cabecalho, NEGRITO));
            celula.setBackgroundColor(FUNDO_CABECALHO);
            estilo(celula);
            tabela.addCell(celula);
        }
        return tabela;
    }

    private static void celula(PdfPTable tabela, String texto) {
        PdfPCell celula = new PdfPCell(new Phrase(texto, TEXTO));
        estilo(celula);
        tabela.addCell(celula);
    }

    private static PdfPCell linhaSemBorda(Phrase texto) {
        PdfPCell celula = new PdfPCell(texto);
        celula.setBorder(Rectangle.NO_BORDER);
        celula.setPadding(0);
        celula.setPaddingBottom(3);
        return celula;
    }

    private static void estilo(PdfPCell celula) {
        celula.setPadding(4);
        celula.setBorder(Rectangle.BOTTOM);
        celula.setBorderColor(LINHA);
    }

    /** "44 kg × 10"; sem carga, "40 reps"; por tempo, "50 s" ou "10 kg × 1 min 30 s". */
    private static String serie(boolean semCarga, boolean porTempo, double carga, int reps) {
        if (semCarga) {
            return porTempo ? tempo(reps) : reps + " reps";
        }
        return kg(carga) + " × " + (porTempo ? tempo(reps) : String.valueOf(reps));
    }

    /** Repetições (só o número) ou o tempo, num exercício por tempo. */
    private static String quantidade(boolean porTempo, int reps) {
        return porTempo ? tempo(reps) : String.valueOf(reps);
    }

    /** 50 → "50 s"; 90 → "1 min 30 s"; 120 → "2 min". */
    static String tempo(int segundos) {
        if (segundos < 60) {
            return segundos + " s";
        }
        int resto = segundos % 60;
        return segundos / 60 + " min" + (resto > 0 ? " " + resto + " s" : "");
    }

    /** A mesma etiqueta da tela; em "sem progresso", há quantos treinos. */
    private static String situacao(EvolucaoExercicio e) {
        return switch (e.situacao()) {
            case NOVO -> "Primeiro treino";
            case EVOLUINDO -> "Evoluindo";
            case MANTENDO -> "Mantendo";
            case SEM_PROGRESSO -> "Sem progresso (" + e.treinosSemPassar() + " treinos)";
        };
    }

    private static String variacao(EvolucaoExercicio e) {
        if (e.variacao() == null) {
            return "–";
        }
        String sinal = e.variacao() > 0 ? "+" : "";
        return sinal + numero(e.variacao()) + (!e.semCarga() ? " kg" : e.porTempo() ? " s" : " reps");
    }

    private static String ondeDoeu(DorRelatada dor) {
        List<String> locais = new ArrayList<>();
        for (LocalDor local : dor.locais()) {
            switch (local) {
                case TORNOZELO -> locais.add("tornozelo");
                case JOELHO -> locais.add("joelho");
                case OUTRO -> locais.add(dor.outroLocal() == null ? "outro lugar" : dor.outroLocal());
            }
        }
        return locais.isEmpty() ? "–" : String.join(", ", locais);
    }

    private static String nomeDoCardio(TipoCardio tipo) {
        return switch (tipo) {
            case ESTEIRA -> "Esteira";
            case ESCADA -> "Escada";
            case BICICLETA -> "Bicicleta";
            case ELIPTICO -> "Elíptico";
            case REMO -> "Remo";
            case CORRIDA -> "Corrida na rua";
            case OUTRO -> "Outro cardio";
        };
    }

    private static String kg(double carga) {
        return numero(carga) + " kg";
    }

    /** 22 → "22"; 22.5 → "22,5"; 31.25 → "31,25" (DecimalFormat não é thread-safe: um novo a cada uso). */
    static String numero(double valor) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(PT_BR)).format(valor);
    }
}
