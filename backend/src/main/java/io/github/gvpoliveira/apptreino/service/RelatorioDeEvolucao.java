package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CorridaResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse.Alerta;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse.ResumoDaSemana;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.AbaixoDaFaixa;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioPorTipo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.DorRelatada;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Estagnado;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Frequencia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Ponto;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.QuedaDeVolume;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SemanaDeTreino;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SerieDoDia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Situacao;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.TreinoRef;
import io.github.gvpoliveira.apptreino.dto.MedidaResponse;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.HeaderFooter;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * O PDF de evolução do aluno: musculação, corrida e peso num arquivo só, em tabelas e texto.
 * Na tela cada assunto tem a sua página; aqui ficam juntos porque um explica o outro (a corrida
 * pesa nas pernas, e a dor aparece nos dois).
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
    private static final Font GRUPO = new Font(Font.HELVETICA, 9, Font.BOLD, ROXO);
    private static final Font PEQUENO = new Font(Font.HELVETICA, 9, Font.NORMAL, CINZA);

    private final Clock clock;

    public RelatorioDeEvolucao(Clock clock) {
        this.clock = clock;
    }

    /**
     * @param corridas a página de corrida do aluno, inteira: o relatório separa o que é do período
     * @param medidas  todas as medições, da mais nova pra mais antiga
     */
    public byte[] gerar(EstatisticasResponse dados, CorridasResponse corridas, List<MedidaResponse> medidas) {
        LocalDate desde = inicioSemRecorte(dados);
        List<CorridaResponse> feitas = corridas.corridas().stream()
                .filter(c -> !c.data().isBefore(desde) && !c.data().isAfter(dados.fim()))
                .toList();
        List<MedidaResponse> pesagens = medidas.stream()
                .filter(m -> m.pesoKg() != null && !m.data().isBefore(desde) && !m.data().isAfter(dados.fim()))
                .toList()
                .reversed(); // da mais antiga pra mais nova

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        // try-with-resources: fecha o documento (e termina de escrever o PDF) mesmo se der erro no meio
        try (Document documento = new Document(PageSize.A4, 40, 40, 40, 40)) {
            PdfWriter.getInstance(documento, saida);
            documento.addTitle("Evolução de " + dados.aluno().nome());
            HeaderFooter rodape = new HeaderFooter(new Phrase("AryFit · página ", PEQUENO), true);
            rodape.setBorder(Rectangle.NO_BORDER);
            rodape.setAlignment(Element.ALIGN_RIGHT);
            documento.setFooter(rodape); // antes do open(), pra sair também na primeira página
            documento.open();

            // Com um treino só no período não tem evolução pra mostrar: esses vão numa tabela à parte
            List<EvolucaoExercicio> comparaveis = dados.exercicios().stream().filter(e -> e.pontos().size() > 1).toList();
            List<EvolucaoExercicio> feitosUmaVez = dados.exercicios().stream().filter(e -> e.pontos().size() == 1).toList();

            cabecalho(documento, dados);
            resumo(documento, dados, comparaveis, feitas, pesagens);
            atencao(documento, dados.atencao());
            frequencia(documento, dados);
            evolucao(documento, comparaveis, !feitosUmaVez.isEmpty());
            corrida(documento, corridas, feitas, desde);
            cardio(documento, dados.cardio());
            peso(documento, pesagens);
            feitosUmaVez(documento, feitosUmaVez);
            historico(documento, comparaveis);
        }
        return saida.toByteArray();
    }

    // ---------- Seções ----------

    private void cabecalho(Document documento, EstatisticasResponse dados) {
        documento.add(new Paragraph("Evolução de " + dados.aluno().nome(), TITULO));
        // Quem começou há 9 dias não tem "últimos 3 meses": diz o que o período é de verdade
        boolean encurtado = dados.inicio().isAfter(dados.periodo().inicio(dados.fim(), null));
        String periodo = encurtado ? Periodo.TUDO.getDescricao() : dados.periodo().getDescricao();
        Paragraph sub = new Paragraph("AryFit · " + periodo + ": "
                + DIA.format(dados.inicio()) + " a " + DIA.format(dados.fim())
                + " · gerado em " + DIA.format(LocalDate.now(clock)), SUBTITULO);
        sub.setSpacingAfter(6);
        documento.add(sub);
        documento.add(new Paragraph("Só as séries de trabalho entram nas contas (o aquecimento fica de fora).",
                PEQUENO));
    }

    /**
     * O período das estatísticas começa no primeiro treino de musculação. Pra corrida e pro peso isso
     * esconderia o que veio antes dele, então aqui vale o período escolhido, inteiro. Começa na segunda-feira,
     * pra a lista de corridas bater com a soma da primeira semana.
     */
    private static LocalDate inicioSemRecorte(EstatisticasResponse dados) {
        return dados.periodo() == Periodo.TUDO ? LocalDate.MIN
                : dados.periodo().inicio(dados.fim(), null).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** O que dá pra saber em 10 segundos, antes das tabelas. */
    private void resumo(Document documento, EstatisticasResponse dados, List<EvolucaoExercicio> comparaveis,
                        List<CorridaResponse> corridas, List<MedidaResponse> pesagens) {
        secao(documento, "Resumo");
        int treinos = dados.frequencia().treinos();
        long dias = ChronoUnit.DAYS.between(dados.inicio(), dados.fim()) + 1;
        item(documento, "Musculação: " + plural(treinos, "treino", "treinos") + " em " + plural(dias, "dia", "dias") + ".");
        if (!comparaveis.isEmpty()) {
            String situacoes = Stream.of(Situacao.EVOLUINDO, Situacao.MANTENDO, Situacao.SEM_PROGRESSO)
                    .map(s -> {
                        long quantos = comparaveis.stream().filter(e -> e.situacao() == s).count();
                        return quantos == 0 ? null : quantos + " " + nomeDaSituacao(s).toLowerCase(PT_BR);
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", "));
            item(documento, "Exercícios com mais de um treino pra comparar: " + comparaveis.size() + " (" + situacoes + ").");
        }
        if (!corridas.isEmpty()) {
            item(documento, "Corrida: " + plural(corridas.size(), "corrida", "corridas") + ", "
                    + km(corridas.stream().mapToDouble(CorridaResponse::distanciaKm).sum()) + ".");
        }
        if (pesagens.size() > 1) {
            item(documento, "Peso: de " + kg(pesagens.getFirst().pesoKg()) + " para " + kg(pesagens.getLast().pesoKg()) + ".");
        }
        int pior = Math.max(dados.atencao().dores().stream().mapToInt(DorRelatada::nivel).max().orElse(0),
                corridas.stream().flatMap(c -> Stream.of(c.dorNivel(), c.dorDiaSeguinte())).filter(Objects::nonNull)
                        .mapToInt(Integer::intValue).max().orElse(0));
        item(documento, pior == 0 ? "Nenhuma dor relatada." : "Dor mais forte relatada: " + pior + " de 10.");
    }

    private void frequencia(Document documento, EstatisticasResponse dados) {
        Frequencia frequencia = dados.frequencia();
        secao(documento, "Frequência");
        String texto = plural(frequencia.treinos(), "treino", "treinos") + " no período";
        // Com menos de duas semanas, a média por semana é uma projeção, não um hábito
        if (ChronoUnit.DAYS.between(dados.inicio(), dados.fim()) + 1 >= 14) {
            texto += ", média de " + numero(frequencia.mediaPorSemana()) + " por semana";
        }
        if (frequencia.metaSemanal() != null) {
            texto += " (a rotina prevê " + frequencia.metaSemanal() + " por semana)";
        }
        documento.add(new Paragraph(texto + ".", TEXTO));

        PdfPTable tabela = tabela(new float[]{3, 1}, "Semana", "Treinos");
        for (SemanaDeTreino semana : frequencia.semanas()) {
            LocalDate domingo = semana.inicio().plusDays(6);
            celula(tabela, DIA_CURTO.format(semana.inicio()) + " a " + DIA_CURTO.format(domingo)
                    + (domingo.isAfter(dados.fim()) ? " (em andamento)" : ""));
            celula(tabela, frequencia.metaSemanal() == null ? String.valueOf(semana.treinos())
                    : semana.treinos() + " de " + frequencia.metaSemanal());
        }
        tabela.setWidthPercentage(50);
        tabela.setHorizontalAlignment(Element.ALIGN_LEFT);
        documento.add(tabela);
    }

    private void evolucao(Document documento, List<EvolucaoExercicio> comparaveis, boolean temFeitoUmaVez) {
        secao(documento, "Evolução por exercício");
        if (comparaveis.isEmpty()) {
            documento.add(new Paragraph(temFeitoUmaVez
                    ? "Ainda não tem exercício com mais de um treino no período pra comparar."
                    : "Nenhum treino registrado no período.", TEXTO));
            return;
        }
        documento.add(new Paragraph("Primeiro, Último e Variação olham a melhor série do treino. Volume é a soma de carga "
                + "× repetições de todas as séries; sem carga, a soma das repetições ou do tempo. Só compara treinos "
                + "com o mesmo número de séries.", PEQUENO));
        PdfPTable tabela = tabela(new float[]{3.3f, 2.1f, 2.1f, 1.6f, 1.4f, 2.8f, 1.9f},
                "Exercício", "Primeiro", "Último", "Variação", "Volume", "Recorde", "Situação");
        TreinoRef grupo = null;
        for (EvolucaoExercicio e : comparaveis) {
            grupo = grupo(tabela, 7, grupo, e.treino());
            Ponto primeiro = e.pontos().getFirst();
            Ponto ultimo = e.pontos().getLast();
            celula(tabela, nome(e));
            celula(tabela, serie(e.semCarga(), e.porTempo(), primeiro.carga(), primeiro.reps()));
            celula(tabela, serie(e.semCarga(), e.porTempo(), ultimo.carga(), ultimo.reps()));
            celula(tabela, variacao(e));
            celula(tabela, variacaoDoVolume(e));
            celula(tabela, serie(e.semCarga(), e.porTempo(), e.recorde().carga(), e.recorde().reps())
                    + " (" + DIA_CURTO.format(e.recorde().data()) + ")");
            celula(tabela, situacao(e));
        }
        documento.add(tabela);
    }

    /** O ponto de partida: com um treino só, primeiro, último e recorde seriam a mesma série repetida três vezes. */
    private void feitosUmaVez(Document documento, List<EvolucaoExercicio> exercicios) {
        if (exercicios.isEmpty()) {
            return;
        }
        secao(documento, "Exercícios feitos uma vez");
        documento.add(new Paragraph("O ponto de partida: na próxima vez, passam pra Evolução por exercício."
                + notaDaSobra(exercicios), PEQUENO));
        PdfPTable tabela = tabela(new float[]{4, 1, 5}, "Exercício", "Data", "Séries de trabalho");
        TreinoRef grupo = null;
        for (EvolucaoExercicio e : exercicios) {
            grupo = grupo(tabela, 3, grupo, e.treino());
            celula(tabela, nome(e));
            celula(tabela, DIA_CURTO.format(e.pontos().getFirst().data()));
            celula(tabela, series(e, e.pontos().getFirst()));
        }
        documento.add(tabela);
    }

    private static String notaDaSobra(List<EvolucaoExercicio> exercicios) {
        boolean informada = exercicios.stream().flatMap(e -> e.pontos().stream()).flatMap(p -> p.series().stream())
                .anyMatch(serie -> serie.sobra() != null);
        return informada ? " Entre parênteses, quantas repetições sobraram." : "";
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
            boolean metaUnica = a.repsMin() == a.repsMax(); // "12–12" não diz nada: vira "meta de 12"
            String faixa = (metaUnica ? "" : a.repsMin() + "–") + a.repsMax() + (a.porTempo() ? " s" : " repetições");
            String media = numero(a.mediaReps()) + (a.porTempo() ? " s" : "");
            itens.add(a.exercicio() + ": abaixo " + (metaUnica ? "da meta de " : "da faixa de ") + faixa
                    + " em " + a.vezes() + " de " + a.treinos()
                    + " treinos (média de " + media + ").");
        }
        for (QuedaDeVolume q : atencao.quedasDeVolume()) {
            String unidade = q.porTempo() ? " s" : " repetições";
            itens.add(q.exercicio() + ": rendeu " + q.percentual() + "% menos em " + DIA_CURTO.format(q.depois())
                    + " que em " + DIA_CURTO.format(q.antes())
                    + (q.repsAntes() == q.repsDepois() ? "" : " (de " + q.repsAntes() + " para " + q.repsDepois() + unidade
                    + " no total)") + ".");
        }
        if (itens.isEmpty()) {
            documento.add(new Paragraph("Nenhum exercício parado, abaixo da faixa ou rendendo menos no período.", TEXTO));
        }
        itens.forEach(item -> item(documento, item));

        if (atencao.dores().isEmpty()) {
            Paragraph nenhuma = new Paragraph("Nenhuma dor relatada nos treinos do período.", TEXTO);
            nenhuma.setSpacingBefore(6);
            documento.add(nenhuma);
            return;
        }
        PdfPTable tabela = tabela("Dores relatadas nos treinos", new float[]{1.4f, 4, 1, 3}, "Data", "Treino", "Nível", "Onde");
        for (DorRelatada dor : atencao.dores()) {
            celula(tabela, DIA_CURTO.format(dor.data()));
            celula(tabela, dor.treinoNome());
            celula(tabela, dor.nivel() + " de 10");
            celula(tabela, ondeDoeu(dor));
        }
        documento.add(tabela);
    }

    private void corrida(Document documento, CorridasResponse corridas, List<CorridaResponse> feitas, LocalDate desde) {
        secao(documento, "Corrida");
        if (feitas.isEmpty()) {
            documento.add(new Paragraph("Nenhuma corrida registrada no período. Aqui entra o que é registrado na página "
                    + "Corrida; esteira feita como cardio do treino fica em Cardio, sem pace nem dor.", TEXTO));
            return;
        }
        for (Alerta alerta : corridas.alertas()) {
            // A Helvetica do PDF não tem a seta que o alerta usa na tela
            item(documento, "Atenção: " + alerta.mensagem().replace(" → ", " para "));
        }

        List<ResumoDaSemana> semanas = corridas.semanas().stream()
                .filter(s -> !s.inicio().plusDays(6).isBefore(desde))
                .toList();
        PdfPTable porSemana = tabela("Por semana", new float[]{2.4f, 1.4f, 1.4f, 1.5f, 1.6f, 1.5f, 1.5f, 1.4f},
                "Semana", "Corridas", "Km", "Variação", "Tempo", "Pace leve", "Maior", "Dor máx.");
        for (ResumoDaSemana s : semanas) {
            celula(porSemana, DIA_CURTO.format(s.inicio()) + " a " + DIA_CURTO.format(s.inicio().plusDays(6)));
            celula(porSemana, String.valueOf(s.corridas()));
            celula(porSemana, km(s.km()));
            // A semana de hoje ainda não acabou: comparar com a anterior inteira daria sempre queda
            boolean emAndamento = s.inicio().plusDays(6).isAfter(corridas.hoje());
            celula(porSemana, s.variacaoPercentual() == null || emAndamento ? "–" : percentual(s.variacaoPercentual()));
            celula(porSemana, s.corridas() == 0 ? "–" : relogio(s.duracaoSeg()));
            celula(porSemana, s.paceLeveSeg() == null ? "–" : relogio(s.paceLeveSeg()) + "/km");
            celula(porSemana, s.maiorDistanciaKm() == null ? "–" : km(s.maiorDistanciaKm()));
            celula(porSemana, s.dorMaxima() == null ? "–" : s.dorMaxima() + " de 10");
        }
        documento.add(porSemana);
        documento.add(new Paragraph("Pace leve: a média só das corridas leves. O esforço delas é sempre o mesmo, então pace "
                + "caindo é condicionamento melhorando. Dor máx.: a maior entre durante e no dia seguinte.", PEQUENO));

        PdfPTable tabela = tabela("Corrida por corrida", new float[]{1.1f, 1.9f, 1.4f, 1.4f, 1.5f, 1.4f, 1.6f, 1.9f},
                "Data", "Tipo", "Distância", "Tempo", "Pace", "Esforço", "Dor durante", "Dor no dia seguinte");
        for (CorridaResponse c : feitas.reversed()) { // da mais antiga pra mais nova, como o resto do relatório
            celula(tabela, DIA_CURTO.format(c.data()));
            celula(tabela, nomeDaCorrida(c.tipo()));
            celula(tabela, km(c.distanciaKm()));
            celula(tabela, relogio(c.duracaoSeg()));
            celula(tabela, relogio(c.paceSeg()) + "/km");
            celula(tabela, deDez(c.esforco()));
            celula(tabela, deDez(c.dorNivel()));
            celula(tabela, deDez(c.dorDiaSeguinte()));
        }
        tabela.setSpacingBefore(10);
        documento.add(tabela);
    }

    private void peso(Document documento, List<MedidaResponse> pesagens) {
        secao(documento, "Peso");
        if (pesagens.isEmpty()) {
            documento.add(new Paragraph("Nenhuma pesagem registrada no período.", TEXTO));
            return;
        }
        PdfPTable tabela = tabela(new float[]{2, 1.4f, 2}, "Data", "Peso", "Desde a anterior");
        Double anterior = null;
        for (MedidaResponse m : pesagens) {
            celula(tabela, DIA.format(m.data()));
            celula(tabela, kg(m.pesoKg()));
            celula(tabela, anterior == null ? "–" : comSinal(m.pesoKg() - anterior) + " kg");
            anterior = m.pesoKg();
        }
        tabela.setWidthPercentage(50);
        tabela.setHorizontalAlignment(Element.ALIGN_LEFT);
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
                    + tipo.vezes() + (tipo.vezes() == 1 ? " vez" : " vezes")
                    + (tipo.km() == null ? "" : ", " + km(tipo.km())), TEXTO));
        }
    }

    /** Todas as séries de trabalho de cada treino: o detalhe pra quem for analisar. */
    private void historico(Document documento, List<EvolucaoExercicio> exercicios) {
        if (exercicios.isEmpty()) {
            return;
        }
        secao(documento, "Histórico por exercício");
        documento.add(new Paragraph("Exercícios com mais de um treino. Cada linha é um treino: as séries de trabalho, "
                + "em carga × repetições (ou × tempo)." + notaDaSobra(exercicios), PEQUENO));
        for (EvolucaoExercicio e : exercicios) {
            // Uma tabela de uma coluna, sem bordas, por exercício: a OpenPDF mantém ela inteira na mesma
            // página (setKeepTogether), então o nome do exercício não fica sozinho no fim da folha
            PdfPTable bloco = new PdfPTable(1);
            bloco.setWidthPercentage(100);
            bloco.setSpacingBefore(10);
            bloco.setKeepTogether(true);
            bloco.addCell(linhaSemBorda(new Phrase(e.nome() + (e.cargaPorHalter() ? " (carga por halter)" : ""), NEGRITO)));
            for (Ponto ponto : e.pontos()) {
                Phrase linha = new Phrase();
                linha.add(new Chunk(DIA_CURTO.format(ponto.data()) + ": ", NEGRITO));
                linha.add(new Chunk(series(e, ponto), TEXTO));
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

    private static void item(Document documento, String texto) {
        Paragraph paragrafo = new Paragraph("• " + texto, TEXTO);
        paragrafo.setIndentationLeft(8);
        paragrafo.setFirstLineIndent(-8); // a segunda linha alinha com o texto, não com a bolinha
        documento.add(paragrafo);
    }

    /** Uma linha com o nome do treino, quando ele muda. Devolve o treino atual, pra próxima volta. */
    private static TreinoRef grupo(PdfPTable tabela, int colunas, TreinoRef anterior, TreinoRef atual) {
        if (!atual.equals(anterior)) {
            PdfPCell celula = new PdfPCell(new Phrase(atual.nome(), GRUPO));
            estilo(celula);
            celula.setPaddingTop(8);
            celula.setColspan(colunas);
            tabela.addCell(celula);
        }
        return atual;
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

    private static String nome(EvolucaoExercicio e) {
        return e.nome() + (e.cargaPorHalter() ? " (por halter)" : "");
    }

    /** As séries de trabalho de um treino: "18 × 10 (2), 18 × 9 (0)", com a sobra quando foi informada. */
    private static String series(EvolucaoExercicio e, Ponto ponto) {
        return ponto.series().stream()
                .map(s -> (e.semCarga() ? "" : numero(s.carga()) + " × ") + quantidade(e.porTempo(), s.reps()) + sobra(s))
                .collect(Collectors.joining(", "));
    }

    private static String sobra(SerieDoDia serie) {
        return serie.sobra() == null ? "" : " (" + serie.sobra() + ")";
    }

    /** Quanto o volume mudou do primeiro pro último treino do período. */
    private static String variacaoDoVolume(EvolucaoExercicio e) {
        Ponto primeiro = e.pontos().getFirst();
        Ponto ultimo = e.pontos().getLast();
        double antes = CalculoDeEstatisticas.volume(primeiro, e.semCarga());
        if (antes == 0 || primeiro.series().size() != ultimo.series().size()) {
            return "–";
        }
        return percentual((int) Math.round((CalculoDeEstatisticas.volume(ultimo, e.semCarga()) - antes) / antes * 100));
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
        return nomeDaSituacao(e.situacao())
                + (e.situacao() == Situacao.SEM_PROGRESSO ? " (" + e.treinosSemPassar() + " treinos)" : "");
    }

    private static String nomeDaSituacao(Situacao situacao) {
        return switch (situacao) {
            case NOVO -> "Primeiro treino";
            case EVOLUINDO -> "Evoluindo";
            case MANTENDO -> "Mantendo";
            case SEM_PROGRESSO -> "Sem progresso";
        };
    }

    private static String variacao(EvolucaoExercicio e) {
        if (e.variacao() == null) {
            return "–";
        }
        return comSinal(e.variacao()) + (!e.semCarga() ? " kg" : e.porTempo() ? " s" : " reps");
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

    private static String nomeDaCorrida(TipoCorrida tipo) {
        return switch (tipo) {
            case LEVE -> "Leve";
            case LONGO -> "Longão";
            case RITMO -> "Ritmo";
            case INTERVALADO -> "Intervalado";
            case PROVA -> "Prova ou teste";
        };
    }

    /** 357 → "5:57"; 3725 → "1:02:05". Serve pro tempo da corrida e pro pace. */
    static String relogio(int segundos) {
        int horas = segundos / 3600;
        int minutos = segundos % 3600 / 60;
        int resto = segundos % 60;
        return horas > 0 ? String.format("%d:%02d:%02d", horas, minutos, resto) : String.format("%d:%02d", minutos, resto);
    }

    private static String deDez(Integer nota) {
        return nota == null ? "–" : nota + " de 10";
    }

    private static String plural(long quantos, String um, String varios) {
        return quantos + " " + (quantos == 1 ? um : varios);
    }

    private static String percentual(int valor) {
        return (valor > 0 ? "+" : "") + valor + "%";
    }

    private static String comSinal(double valor) {
        String texto = numero(valor);
        return texto.equals("-0") ? "0" : (valor > 0 && !texto.equals("0") ? "+" : "") + texto;
    }

    /** 5.25 → "5,25 km" (a distância do relógio tem 2 casas). */
    private static String km(double valor) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(PT_BR)).format(valor) + " km";
    }

    private static String kg(double carga) {
        return numero(carga) + " kg";
    }

    /** 22 → "22"; 22.5 → "22,5"; 31.25 → "31,25" (DecimalFormat não é thread-safe: um novo a cada uso). */
    static String numero(double valor) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(PT_BR)).format(valor);
    }
}
