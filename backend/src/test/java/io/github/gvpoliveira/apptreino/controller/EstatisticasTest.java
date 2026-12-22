package io.github.gvpoliveira.apptreino.controller;

import com.jayway.jsonpath.JsonPath;
import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Estatísticas de evolução do aluno (tela e PDF), pro aluno e pra professora dele. */
class EstatisticasTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;
    private Treino treinoA; // Agachamento: aquecimento + 2 de trabalho (8–10 reps, 50 kg)
    private Treino treinoB; // Supino: 2 de trabalho (8–10, 40 kg); Crucifixo: 1 de trabalho (10–12, 12 kg por halter)

    @BeforeEach
    void montarCenario() {
        professora = cenario.professora();
        aluno = cenario.aluno("Beto", "beto", professora);
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        treinoA = rotina.getTreinos().get(0);
        treinoB = rotina.getTreinos().get(1);
    }

    @Test
    void evolucaoMostraOsTreinosDoPeriodoEORecordeDeTodosOsTempos() throws Exception {
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 9, 1), 50, 10, 10, 10);  // antes dos 3 meses
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 11, 20), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 3), 44, 10, 8, 12);

        mvc.perform(get("/api/aluno/estatisticas").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aluno.nome").value("Beto"))
                .andExpect(jsonPath("$.periodo").value("MESES_3"))
                .andExpect(jsonPath("$.inicio").value("2026-09-11"))
                .andExpect(jsonPath("$.fim").value("2026-12-10"))
                .andExpect(jsonPath("$.frequencia.treinos").value(2))
                .andExpect(jsonPath("$.frequencia.metaSemanal").value(3))
                .andExpect(jsonPath("$.frequencia.semanas[0].inicio").value("2026-09-07"))
                .andExpect(jsonPath("$.frequencia.semanas[-1:].inicio").value("2026-12-07"))
                .andExpect(jsonPath("$.frequencia.semanas[?(@.inicio == '2026-11-16')].treinos").value(1))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].pontos.length()").value(2))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].pontos[1].carga").value(44.0))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].pontos[1].reps").value(10))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].pontos[1].series.length()").value(2))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].variacao").value(4.0))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].recorde.carga").value(50.0))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].recorde.data").value("2026-09-01"))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Crucifixo')].cargaPorHalter").value(true));

        mvc.perform(get("/api/aluno/estatisticas").param("periodo", "TUDO").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-09-01"))
                .andExpect(jsonPath("$.frequencia.treinos").value(3))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].pontos.length()").value(3))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].variacao").value(-6.0));

        mvc.perform(get("/api/aluno/estatisticas").param("periodo", "SEMANAS_4").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-11-13"))
                .andExpect(jsonPath("$.frequencia.semanas.length()").value(5))
                .andExpect(jsonPath("$.frequencia.mediaPorSemana").value(0.5));
    }

    @Test
    void apontaExercicioParadoEAbaixoDaFaixa() throws Exception {
        // Agachamento: 4 treinos seguidos com 50 kg e 7 repetições (a faixa é 8–10)
        for (LocalDate data : new LocalDate[]{LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 23),
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7)}) {
            cenario.treinou(aluno, treinoA, data, 50, 7, 7);
        }
        // Supino: subiu a carga no último treino, então não está parado
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 11, 17), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 11, 24), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 1), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 8), 42, 10, 10, 12);

        mvc.perform(get("/api/aluno/estatisticas").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atencao.estagnados.length()").value(1))
                .andExpect(jsonPath("$.atencao.estagnados[0].exercicio").value("Agachamento"))
                .andExpect(jsonPath("$.atencao.estagnados[0].treinos").value(4))
                .andExpect(jsonPath("$.atencao.estagnados[0].carga").value(50.0))
                .andExpect(jsonPath("$.atencao.estagnados[0].reps").value(7))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Agachamento')].situacao").value("SEM_PROGRESSO"))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].situacao").value("EVOLUINDO"))
                // Na ordem da rotina: o treino A antes do B
                .andExpect(jsonPath("$.exercicios[0].nome").value("Agachamento"))
                .andExpect(jsonPath("$.exercicios[0].treino.letra").value("A"))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].treino.letra").value("B"))
                .andExpect(jsonPath("$.exercicios[?(@.nome == 'Supino')].repsMax").value(10))
                // O calendário: os 8 dias com treino, do mais antigo pro mais novo
                .andExpect(jsonPath("$.frequencia.dias.length()").value(8))
                .andExpect(jsonPath("$.frequencia.dias[0].data").value("2026-11-16"))
                .andExpect(jsonPath("$.frequencia.dias[0].treinos[0].letra").value("A"))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa.length()").value(1))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa[0].exercicio").value("Agachamento"))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa[0].vezes").value(4))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa[0].mediaReps").value(7.0))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa[0].repsMin").value(8))
                .andExpect(jsonPath("$.atencao.abaixoDaFaixa[0].repsMax").value(10));

        // Os avisos levam ao exercício: o id é o mesmo da lista
        String json = mvc.perform(get("/api/aluno/estatisticas").with(logadoComo(aluno)))
                .andReturn().getResponse().getContentAsString();
        Integer agachamento = idDo(json, "Agachamento");
        assertThat((Integer) JsonPath.read(json, "$.atencao.estagnados[0].exercicioId")).isEqualTo(agachamento);
        assertThat((Integer) JsonPath.read(json, "$.atencao.abaixoDaFaixa[0].exercicioId")).isEqualTo(agachamento);
    }

    @Test
    void evolucaoDeUmExercicioSo() throws Exception {
        cenario.treinou(aluno, treinoA, LocalDate.of(2026, 9, 1), 50, 8, 8);           // fora das 4 semanas
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 9, 1), 50, 10, 10, 10);     // fora dos 3 meses
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 11, 20), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 3), 44, 10, 8, 12);
        String json = mvc.perform(get("/api/aluno/estatisticas").param("periodo", "TUDO").with(logadoComo(aluno)))
                .andReturn().getResponse().getContentAsString();
        Integer supino = idDo(json, "Supino");
        Integer agachamento = idDo(json, "Agachamento");

        // O mesmo item da lista de estatísticas, com o período
        mvc.perform(get("/api/aluno/estatisticas/exercicios/{id}", supino).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aluno.nome").value("Beto"))
                .andExpect(jsonPath("$.periodo").value("MESES_3"))
                .andExpect(jsonPath("$.inicio").value("2026-09-11"))
                .andExpect(jsonPath("$.fim").value("2026-12-10"))
                .andExpect(jsonPath("$.exercicio.nome").value("Supino"))
                .andExpect(jsonPath("$.exercicio.treino.letra").value("B"))
                .andExpect(jsonPath("$.exercicio.pontos.length()").value(2))
                .andExpect(jsonPath("$.exercicio.recorde.carga").value(50.0))
                .andExpect(jsonPath("$.exercicio.situacao").value("MANTENDO"));

        // Feito só antes do período: 404 com o motivo; com "Tudo", aparece
        mvc.perform(get("/api/aluno/estatisticas/exercicios/{id}", agachamento)
                        .param("periodo", "SEMANAS_4").with(logadoComo(aluno)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Esse exercício não foi feito no período."));
        mvc.perform(get("/api/aluno/estatisticas/exercicios/{id}", agachamento)
                        .param("periodo", "TUDO").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicio.situacao").value("NOVO"));
        mvc.perform(get("/api/aluno/estatisticas/exercicios/{id}", 999_999).with(logadoComo(aluno)))
                .andExpect(status().isNotFound());

        // A professora vê o do aluno dela; outra professora, não
        Usuario outraProfessora = cenario.professora("Bia", "bia");
        mvc.perform(get("/api/professor/alunos/{id}/estatisticas/exercicios/{exercicio}", aluno.getId(), supino)
                        .with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicio.nome").value("Supino"));
        mvc.perform(get("/api/professor/alunos/{id}/estatisticas/exercicios/{exercicio}", aluno.getId(), supino)
                        .with(logadoComo(outraProfessora)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Aluno não encontrado."));
        mvc.perform(get("/api/professor/alunos/{id}/estatisticas/exercicios/{exercicio}", aluno.getId(), supino)
                        .with(logadoComo(aluno)))
                .andExpect(status().isForbidden());
    }

    @Test
    void doresECardioDoPeriodo() throws Exception {
        cenario.treinouComDor(aluno, treinoA, LocalDate.of(2026, 12, 2), 6, LocalDor.TORNOZELO);
        cenario.treinouComDor(aluno, treinoA, LocalDate.of(2026, 12, 4), 0); // nível 0 é "sem dor"
        cenario.treinouComCardio(aluno, treinoB, LocalDate.of(2026, 12, 5),
                new Cardio(TipoCardio.ESTEIRA, 10, 6.5, 3.0, null, null),
                new Cardio(TipoCardio.ESCADA, 15, null, null, 9, null));
        cenario.treinouComCardio(aluno, treinoB, LocalDate.of(2026, 12, 9),
                new Cardio(TipoCardio.ESTEIRA, 20, 7.0, null, null, null));

        mvc.perform(get("/api/aluno/estatisticas").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atencao.dores.length()").value(1))
                .andExpect(jsonPath("$.atencao.dores[0].data").value("2026-12-02"))
                .andExpect(jsonPath("$.atencao.dores[0].treinoLetra").value("A"))
                .andExpect(jsonPath("$.atencao.dores[0].nivel").value(6))
                .andExpect(jsonPath("$.atencao.dores[0].locais[0]").value("TORNOZELO"))
                .andExpect(jsonPath("$.cardio.vezes").value(3))
                .andExpect(jsonPath("$.cardio.minutos").value(45))
                .andExpect(jsonPath("$.cardio.porTipo[0].tipo").value("ESTEIRA"))
                .andExpect(jsonPath("$.cardio.porTipo[0].vezes").value(2))
                .andExpect(jsonPath("$.cardio.porTipo[0].minutos").value(30));
    }

    @Test
    void semTreinosRespondeComTudoVazio() throws Exception {
        mvc.perform(get("/api/aluno/estatisticas").param("periodo", "TUDO").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-12-10"))
                .andExpect(jsonPath("$.frequencia.treinos").value(0))
                .andExpect(jsonPath("$.exercicios.length()").value(0))
                .andExpect(jsonPath("$.cardio.vezes").value(0));

        byte[] pdf = mvc.perform(get("/api/aluno/estatisticas/pdf").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(textoDoPdf(pdf)).contains("Nenhum treino registrado no período");
    }

    @Test
    void periodoInvalidoResponde400() throws Exception {
        mvc.perform(get("/api/aluno/estatisticas").param("periodo", "ANO").with(logadoComo(aluno)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pdfVemComOsDadosParaBaixar() throws Exception {
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 11, 20), 40, 10, 10, 12);
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 3), 42.5, 10, 9, 12);

        byte[] pdf = mvc.perform(get("/api/aluno/estatisticas/pdf").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"aryfit-evolucao-2026-12-10.pdf\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        String texto = textoDoPdf(pdf);
        assertThat(texto)
                .contains("Evolução de Beto")
                .contains("Supino")
                .contains("42,5 kg × 10")
                .contains("+2,5 kg")
                .contains("Crucifixo (por halter)");
    }

    @Test
    void pdfTrazACorridaEOPesoMesmoDeAntesDoPrimeiroTreino() throws Exception {
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 8), 40, 10, 10, 12);
        // A corrida e o peso são de antes do primeiro treino de musculação, mas dentro dos 3 meses
        mvc.perform(post("/api/aluno/corridas").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "previstaId": null, "data": "2026-12-01", "tipo": "LEVE", "local": "RUA",
                                  "distanciaKm": 5, "duracaoSeg": 1860, "esforco": 4, "dorNivel": 1,
                                  "dorLocais": ["TORNOZELO"], "dorOutroLocal": null, "dorDiaSeguinte": 2,
                                  "observacao": null }"""))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/aluno/medidas/{data}", "2026-12-01").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"pesoKg\": 81.5 }"))
                .andExpect(status().isCreated());

        byte[] pdf = mvc.perform(get("/api/aluno/estatisticas/pdf").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(textoDoPdf(pdf)).contains("Corrida por corrida").contains("6:12/km").contains("81,5 kg");
    }

    @Test
    void professoraVeAsEstatisticasSoDosAlunosDela() throws Exception {
        cenario.treinou(aluno, treinoB, LocalDate.of(2026, 12, 3), 42, 10, 9, 12);
        Usuario outraProfessora = cenario.professora("Bia", "bia");

        mvc.perform(get("/api/professor/alunos/{id}/estatisticas", aluno.getId())
                        .param("periodo", "SEMANAS_4").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aluno.nome").value("Beto"))
                .andExpect(jsonPath("$.periodo").value("SEMANAS_4"))
                .andExpect(jsonPath("$.frequencia.treinos").value(1));

        byte[] pdf = mvc.perform(get("/api/professor/alunos/{id}/estatisticas/pdf", aluno.getId())
                        .with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(textoDoPdf(pdf)).contains("Evolução de Beto");

        mvc.perform(get("/api/professor/alunos/{id}/estatisticas", aluno.getId()).with(logadoComo(outraProfessora)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/professor/alunos/{id}/estatisticas/pdf", aluno.getId())
                        .with(logadoComo(outraProfessora)))
                .andExpect(status().isNotFound());
        // O aluno não usa as rotas da professora
        mvc.perform(get("/api/professor/alunos/{id}/estatisticas", aluno.getId()).with(logadoComo(aluno)))
                .andExpect(status().isForbidden());
    }

    @Test
    void semLoginResponde401() throws Exception {
        mvc.perform(get("/api/aluno/estatisticas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/aluno/estatisticas/pdf")).andExpect(status().isUnauthorized());
    }

    private static Integer idDo(String json, String nome) {
        List<Integer> ids = JsonPath.read(json, "$.exercicios[?(@.nome == '" + nome + "')].id");
        return ids.getFirst();
    }

    private static String textoDoPdf(byte[] pdf) throws Exception {
        try (PdfReader leitor = new PdfReader(pdf)) {
            PdfTextExtractor extrator = new PdfTextExtractor(leitor);
            StringBuilder texto = new StringBuilder();
            for (int pagina = 1; pagina <= leitor.getNumberOfPages(); pagina++) {
                texto.append(extrator.getTextFromPage(pagina)).append('\n');
            }
            return texto.toString();
        }
    }
}
