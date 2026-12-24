package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /api/aluno/sessoes */
class RegistroSessaoTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;
    private Treino treinoA;
    private Treino treinoB;
    private SeriePrevista primeiraDoSupino;
    private SeriePrevista segundaDoSupino;

    @BeforeEach
    void criarRotina() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        treinoA = rotina.getTreinos().get(0);
        treinoB = rotina.getTreinos().get(1);
        primeiraDoSupino = treinoB.getExercicios().get(0).getSeries().get(0);
        segundaDoSupino = treinoB.getExercicios().get(0).getSeries().get(1);
    }

    private ResultActions registrar(String json) throws Exception {
        return mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void registraOTreinoDeHojeComCopiaDoPrevisto() throws Exception {
        String json = """
                {
                  "treinoId": %d,
                  "series": [
                    { "seriePrevistaId": %d, "carga": 42.5, "reps": 10, "sobra": 1 },
                    { "seriePrevistaId": %d, "carga": 42.5, "reps": 8, "sobra": null }
                  ],
                  "cardios": [ { "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6.5, "distanciaKm": null } ],
                  "observacao": "  A polia estava ocupada.  ",
                  "dor": { "nivel": 3, "locais": ["TORNOZELO"], "outroLocal": "" }
                }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(), segundaDoSupino.getId());

        registrar(json)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        Map<String, Object> sessao = jdbc.queryForMap("select * from sessao");
        assertThat(sessao.get("data")).isEqualTo(Date.valueOf(HOJE));
        assertThat(sessao.get("aluno_id")).isEqualTo(aluno.getId());
        assertThat(sessao.get("observacao")).isEqualTo("A polia estava ocupada.");
        assertThat(sessao.get("dor_nivel")).isEqualTo(3);
        assertThat(sessao.get("dor_outro_local")).isNull();
        assertThat(jdbc.queryForList("select local_dor from sessao_dor_local", String.class))
                .containsExactly("TORNOZELO");
        assertThat(jdbc.queryForMap("select tipo, minutos, velocidade_kmh from sessao_cardio"))
                .containsEntry("tipo", "ESTEIRA").containsEntry("minutos", 20).containsEntry("velocidade_kmh", 6.5);

        Map<String, Object> serie = jdbc.queryForMap(
                "select * from serie_feita where serie_prevista_id = ?", primeiraDoSupino.getId());
        assertThat(serie)
                .containsEntry("carga", 42.5)
                .containsEntry("reps", 10)
                .containsEntry("sobra", 1)
                .containsEntry("previsto_tipo", "TRABALHO")
                .containsEntry("previsto_reps_min", 8)
                .containsEntry("previsto_reps_max", 10)
                .containsEntry("previsto_carga", 40.0)
                .containsEntry("previsto_sobra_alvo", 2);

        // Fez 42,5 kg com 40 estipulados: o estipulado sobe pra 42,5 (a cópia do dia continua 40)
        assertThat(jdbc.queryForList("select carga from serie_prevista where id in (?, ?)", Double.class,
                primeiraDoSupino.getId(), segundaDoSupino.getId())).containsOnly(42.5);

        // E o início do aluno já reflete o treino feito
        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.treinouHoje").value(true))
                .andExpect(jsonPath("$.ultimoFeito.letra").value("B"));
        mvc.perform(get("/api/aluno/treinos/{id}/execucao", treinoB.getId()).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.carga").value(42.5))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.reps").value(contains(10, 8)));
    }

    @Test
    void cargaMenorTambemViraAPrevistaDeCadaSerie() throws Exception {
        // A professora sugeriu 40, mas ele usa 35 na primeira: a prevista acompanha o que ele fez
        String json = """
                {
                  "treinoId": %d,
                  "series": [
                    { "seriePrevistaId": %d, "carga": 35, "reps": 10 },
                    { "seriePrevistaId": %d, "carga": 40, "reps": 10 }
                  ]
                }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(), segundaDoSupino.getId());

        registrar(json).andExpect(status().isCreated());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(35.0);
        assertThat(cargaPrevista(segundaDoSupino)).isEqualTo(40.0);
    }

    @Test
    void treinoEnviadoDepoisNaoMudaACargaQueVeioDeUmTreinoMaisNovo() throws Exception {
        registrar("""
                { "treinoId": %d, "series": [ { "seriePrevistaId": %d, "carga": 45, "reps": 8 } ] }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId()))
                .andExpect(status().isCreated());
        // Feito sem internet anteontem, chegou só agora: o treino de hoje continua valendo
        registrar("""
                { "treinoId": %d, "series": [ { "seriePrevistaId": %d, "carga": 38, "reps": 10 } ],
                  "data": "%s" }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(), HOJE.minusDays(2)))
                .andExpect(status().isCreated());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(45.0);
    }

    @Test
    void serieSemCargaPrevistaPassaAAcompanharACargaDoAluno() throws Exception {
        // A professora deixou a carga da primeira série em branco: não sabia quanto ele usa
        jdbc.update("update serie_prevista set carga = null where id = ?", primeiraDoSupino.getId());

        registrar("""
                {
                  "treinoId": %d,
                  "series": [
                    { "seriePrevistaId": %d, "carga": 30, "reps": 10 },
                    { "seriePrevistaId": %d, "carga": 40, "reps": 10 }
                  ]
                }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(), segundaDoSupino.getId()))
                .andExpect(status().isCreated());

        // O próximo treino já sugere os 30 que ele usou
        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(30.0);
        mvc.perform(get("/api/aluno/treinos/{id}/execucao", treinoB.getId()).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].series[0].carga").value(30.0));
    }

    @Test
    void migracaoDaASerieQueFicouSemCargaACargaDoUltimoTreino() throws Exception {
        // Como estava antes da correção: as duas séries do supino sem carga prevista, e os treinos
        // registrados não mudaram isso (o Cenario registra sem passar pela regra)
        jdbc.update("update serie_prevista set carga = null where id in (?, ?)",
                primeiraDoSupino.getId(), segundaDoSupino.getId());
        cenario.treinou(aluno, treinoB, HOJE.minusDays(7), 30, 10, 10, 10);
        Sessao ultimo = cenario.treinou(aluno, treinoB, HOJE.minusDays(2), 32.5, 10, 10, 10);
        // Na segunda série, o último treino foi com o peso do corpo (0): ela continua sem carga
        jdbc.update("update serie_feita set carga = 0 where serie_prevista_id = ? and sessao_id = ?",
                segundaDoSupino.getId(), ultimo.getId());

        jdbc.execute(migracao("db/migration/V11__carga_sugerida_das_series_sem_carga.sql"));

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(32.5); // a do último, não a de 7 dias atrás
        assertThat(cargaPrevista(segundaDoSupino)).isNull();
        // O crucifixo tinha carga (12): a migração não mexe, mesmo com o treino registrando 32,5
        assertThat(jdbc.queryForObject("""
                select sp.carga from serie_prevista sp join exercicio_treino et on et.id = sp.exercicio_treino_id
                where et.treino_id = ? and sp.id not in (?, ?) and sp.tipo = 'TRABALHO'
                """, Double.class, treinoB.getId(), primeiraDoSupino.getId(), segundaDoSupino.getId()))
                .isEqualTo(12.0);
    }

    @Test
    void aquecimentoTambemAcompanhaACargaDoAluno() throws Exception {
        SeriePrevista aquecimento = treinoA.getExercicios().get(0).getSeries().get(0); // 20 kg previstos
        SeriePrevista trabalho = treinoA.getExercicios().get(0).getSeries().get(1);

        registrar("""
                {
                  "treinoId": %d,
                  "series": [
                    { "seriePrevistaId": %d, "carga": 30, "reps": 12 },
                    { "seriePrevistaId": %d, "carga": 50, "reps": 10 }
                  ]
                }
                """.formatted(treinoA.getId(), aquecimento.getId(), trabalho.getId()))
                .andExpect(status().isCreated());

        assertThat(cargaPrevista(aquecimento)).isEqualTo(30.0);
        mvc.perform(get("/api/aluno/treinos/{id}/execucao", treinoA.getId()).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].series[0].carga").value(30.0));
    }

    @Test
    void migracaoDaAoAquecimentoEmBrancoACargaDoUltimoTreino() throws Exception {
        // Como estava antes da correção: o aquecimento sem carga prevista, e os treinos registrados
        // não mudaram isso (o Cenario registra sem passar pela regra)
        SeriePrevista aquecimento = treinoA.getExercicios().get(0).getSeries().get(0);
        Sessao antigo = cenario.treinou(aluno, treinoA, HOJE.minusDays(7), 50, 10, 10);
        cenario.treinou(aluno, treinoA, HOJE.minusDays(2), 52, 10, 10);
        jdbc.update("update serie_prevista set carga = null where id = ?", aquecimento.getId());
        jdbc.update("update serie_feita set carga = 20 where serie_prevista_id = ? and sessao_id = ?",
                aquecimento.getId(), antigo.getId());
        jdbc.update("update serie_feita set carga = 25 where serie_prevista_id = ? and sessao_id <> ?",
                aquecimento.getId(), antigo.getId());
        double trabalhoAntes = jdbc.queryForObject("select carga from serie_prevista where id = ?", Double.class,
                treinoA.getExercicios().get(0).getSeries().get(1).getId());

        jdbc.execute(migracao("db/migration/V12__carga_sugerida_do_aquecimento.sql"));

        assertThat(cargaPrevista(aquecimento)).isEqualTo(25.0); // a do último treino
        // Série de trabalho com carga: a migração não mexe
        assertThat(cargaPrevista(treinoA.getExercicios().get(0).getSeries().get(1))).isEqualTo(trabalhoAntes);
    }

    private static String migracao(String caminho) throws IOException {
        return new ClassPathResource(caminho).getContentAsString(StandardCharsets.UTF_8);
    }

    private Double cargaPrevista(SeriePrevista serie) {
        return jdbc.queryForObject("select carga from serie_prevista where id = ?", Double.class, serie.getId());
    }

    @Test
    void semDorOsLocaisSaoIgnorados() throws Exception {
        registrar("""
                { "treinoId": %d, "cardios": [ { "tipo": "CORRIDA", "minutos": 30, "distanciaKm": 5 } ],
                  "dor": { "nivel": 0, "locais": ["JOELHO"], "outroLocal": "costas" } }
                """.formatted(treinoB.getId()))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("select dor_nivel from sessao", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from sessao_dor_local", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select dor_outro_local from sessao", String.class)).isNull();
    }

    /** Cada caso: um corpo inválido e a mensagem que o aluno deve ver. %1$d = treino, %2$d = série. */
    static Stream<Arguments> corposInvalidos() {
        return Stream.of(
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [], \"cardios\": [] }",
                        "Registre pelo menos uma série ou um cardio."),
                Arguments.of("{ \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 40, \"reps\": 10 } ] }",
                        "Informe o treino."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": -1, \"reps\": 10 } ] }",
                        "A carga não pode ser negativa."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 1200, \"reps\": 10 } ] }",
                        "A carga pode ser de no máximo 1000 kg."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 40, \"reps\": -1 } ] }",
                        "As repetições não podem ser negativas."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"reps\": 10 } ] }",
                        "Informe a carga de todas as séries feitas."),
                Arguments.of("{ \"treinoId\": %1$d, \"cardios\": [ { \"tipo\": \"ESTEIRA\", \"velocidadeKmh\": 6 } ] }",
                        "No cardio, informe o tempo."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 40, \"reps\": 10 } ], \"dor\": { \"nivel\": 11 } }",
                        "O nível de dor vai de 0 a 10."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 40, \"reps\": 10 } ], \"dor\": { \"nivel\": 2, \"outroLocal\": \"" + "x".repeat(61) + "\" } }",
                        "O outro local de dor pode ter no máximo 60 caracteres."),
                Arguments.of("{ \"treinoId\": %1$d, \"series\": [ { \"seriePrevistaId\": %2$d, \"carga\": 40, \"reps\": 10 } ], \"observacao\": \"" + "x".repeat(1001) + "\" }",
                        "A observação pode ter no máximo 1000 caracteres."));
    }

    @ParameterizedTest
    @MethodSource("corposInvalidos")
    void corpoInvalidoResponde400ComMensagem(String json, String mensagem) throws Exception {
        registrar(json.formatted(treinoB.getId(), primeiraDoSupino.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));

        assertThat(jdbc.queryForObject("select count(*) from sessao", Integer.class)).isZero();
    }

    @Test
    void serieDeOutroTreinoResponde400() throws Exception {
        Treino treinoA = treinoB.getRotina().getTreinos().get(0);
        registrar("""
                { "treinoId": %d, "series": [ { "seriePrevistaId": %d, "carga": 40, "reps": 10 } ] }
                """.formatted(treinoA.getId(), primeiraDoSupino.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Uma das séries não é deste treino. Recarregue a página."));
    }

    @Test
    void mesmaSerieDuasVezesResponde400() throws Exception {
        registrar("""
                { "treinoId": %d, "series": [
                    { "seriePrevistaId": %d, "carga": 40, "reps": 10 },
                    { "seriePrevistaId": %d, "carga": 40, "reps": 9 } ] }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(), primeiraDoSupino.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A mesma série foi enviada duas vezes."));
    }

    @Test
    void treinoDeOutroAlunoResponde400() throws Exception {
        Usuario outroAluno = cenario.aluno("Maria", "maria", professora);
        Treino treinoDaMaria = cenario.rotinaEmSequencia(outroAluno, professora, HOJE).getTreinos().get(2);

        registrar("""
                { "treinoId": %d, "cardios": [ { "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6 } ] }
                """.formatted(treinoDaMaria.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Treino inválido."));
    }

    @Test
    void cardioGuardaOsCamposDeCadaAparelho() throws Exception {
        // Escada só tem nível; esteira tem velocidade e inclinação. Só o tempo é obrigatório.
        registrar("""
                { "treinoId": %d, "cardios": [
                    { "tipo": "ESCADA", "minutos": 15, "nivel": 8 },
                    { "tipo": "ESTEIRA", "minutos": 10, "velocidadeKmh": 6, "inclinacao": 4 } ] }
                """.formatted(treinoB.getId()))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForList("select tipo, nivel, inclinacao from sessao_cardio order by ordem"))
                .extracting(m -> m.get("tipo") + "/" + m.get("nivel") + "/" + m.get("inclinacao"))
                .containsExactly("ESCADA/8/null", "ESTEIRA/null/4.0");
    }

    @Test
    void jsonMalformadoResponde400() throws Exception {
        registrar("{ \"treinoId\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Requisição inválida. Confira os dados enviados."));
    }

    // ---------- Treino feito sem internet, enviado depois ----------

    private String treinoGuardadoNoCelular(String data, String idCliente) {
        return """
                {
                  "treinoId": %d,
                  "series": [ { "seriePrevistaId": %d, "carga": 40, "reps": 10 } ],
                  "data": %s,
                  "idCliente": "%s"
                }
                """.formatted(treinoB.getId(), primeiraDoSupino.getId(),
                data == null ? "null" : "\"" + data + "\"", idCliente);
    }

    @Test
    void mesmoTreinoEnviadoDuasVezesGravaUmaSo() throws Exception {
        String json = treinoGuardadoNoCelular(null, "5f0c7a52-1e5b-4b9e-9a8e-1f2d3c4b5a69");

        String primeira = registrar(json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        // A resposta se perdeu e o celular tentou de novo: 200 com o mesmo id, sem duplicar
        String segunda = registrar(json).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(segunda).isEqualTo(primeira);
        assertThat(jdbc.queryForObject("select count(*) from sessao", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from serie_feita", Integer.class)).isEqualTo(1);
    }

    @Test
    void treinoEnviadoDepoisGuardaODiaEmQueFoiFeito() throws Exception {
        registrar(treinoGuardadoNoCelular(HOJE.minusDays(2).toString(), "0b9e2c1d-7a4f-4c3e-8d2b-6f5e4d3c2b1a"))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("select data from sessao", Date.class)).isEqualTo(Date.valueOf(HOJE.minusDays(2)));
    }

    @Test
    void dataNoFuturoOuAntigaDemaisResponde400() throws Exception {
        registrar(treinoGuardadoNoCelular(HOJE.plusDays(1).toString(), "1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A data do treino não pode ser no futuro."));
        registrar(treinoGuardadoNoCelular(HOJE.minusDays(31).toString(), "2d3e4f5a-6b7c-4d8e-9f0a-1b2c3d4e5f6a"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Esse treino é de mais de 30 dias atrás e não pode mais ser enviado."));
        assertThat(jdbc.queryForObject("select count(*) from sessao", Integer.class)).isZero();
    }
}
