package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Histórico do aluno: GET, PUT e DELETE de /api/aluno/sessoes. */
class HistoricoTest extends TesteDeIntegracao {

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
        treinoB = rotina.getTreinos().get(1); // Supino 2 × 40 kg (8 a 10) e Crucifixo 1 × 12 kg
        primeiraDoSupino = treinoB.getExercicios().get(0).getSeries().get(0);
        segundaDoSupino = treinoB.getExercicios().get(0).getSeries().get(1);
    }

    @Test
    void listaDoMaisNovoProMaisAntigoSoOsTreinosDoAluno() throws Exception {
        cenario.treinou(aluno, treinoA, HOJE.minusDays(3));
        cenario.treinouComDor(aluno, treinoB, HOJE.minusDays(1), 4, LocalDor.JOELHO);
        Usuario outro = cenario.aluno("Maria", "maria", professora);
        cenario.treinou(outro, cenario.rotinaEmSequencia(outro, professora, HOJE).getTreinos().getFirst(), HOJE);

        mvc.perform(get("/api/aluno/sessoes").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessoes", hasSize(2)))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.temMais").value(false))
                .andExpect(jsonPath("$.sessoes[0].letra").value("B"))
                .andExpect(jsonPath("$.sessoes[0].data").value(HOJE.minusDays(1).toString()))
                .andExpect(jsonPath("$.sessoes[0].exercicios").value(2))
                .andExpect(jsonPath("$.sessoes[0].series").value(3))
                .andExpect(jsonPath("$.sessoes[0].dor").value(4))
                .andExpect(jsonPath("$.sessoes[1].letra").value("A"))
                .andExpect(jsonPath("$.sessoes[1].dor").isEmpty());
    }

    @Test
    void paginaDeVinteEmVinte() throws Exception {
        for (int dias = 0; dias < 21; dias++) {
            cenario.treinou(aluno, treinoA, HOJE.minusDays(dias));
        }

        mvc.perform(get("/api/aluno/sessoes").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.sessoes", hasSize(20)))
                .andExpect(jsonPath("$.temMais").value(true));
        mvc.perform(get("/api/aluno/sessoes?pagina=1").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.sessoes", hasSize(1)))
                .andExpect(jsonPath("$.sessoes[0].data").value(HOJE.minusDays(20).toString()))
                .andExpect(jsonPath("$.temMais").value(false));
        mvc.perform(get("/api/aluno/sessoes?pagina=-1").with(logadoComo(aluno)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detalheMostraOFeitoAoLadoDoPrevistoPorExercicio() throws Exception {
        Long id = cenario.treinou(aluno, treinoB, HOJE.minusDays(1), 42, 10, 9, 12).getId();

        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.letra").value("B"))
                .andExpect(jsonPath("$.exercicios", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].nome").value("Supino"))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].series[0].previstoCarga").value(40.0))
                .andExpect(jsonPath("$.exercicios[0].series[0].carga").value(42.0))
                .andExpect(jsonPath("$.exercicios[0].series[1].reps").value(9))
                .andExpect(jsonPath("$.exercicios[1].nome").value("Crucifixo"))
                .andExpect(jsonPath("$.exercicios[1].cargaPorHalter").value(true));
    }

    @Test
    void detalheMostraAsSeriesQueFicaramSemMarcarEOCardioPrevisto() throws Exception {
        jdbc.update("""
                insert into treino_cardio (treino_id, ordem, momento, tipo, minutos, velocidade_kmh)
                values (?, 0, 'DEPOIS', 'ESTEIRA', 20, 6)
                """, treinoB.getId());
        // Finalizou depois da 1ª série do Supino: faltou a 2ª e o Crucifixo inteiro
        Long id = registrar(HOJE, primeiraDoSupino, 40);

        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicios", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].nome").value("Supino"))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas[0].seriePrevistaId").value(segundaDoSupino.getId()))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas[0].ordem").value(2))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas[0].previstoCarga").value(40.0))
                .andExpect(jsonPath("$.exercicios[1].nome").value("Crucifixo"))
                .andExpect(jsonPath("$.exercicios[1].series", hasSize(0)))
                .andExpect(jsonPath("$.exercicios[1].naoFeitas", hasSize(1)))
                .andExpect(jsonPath("$.cardios", hasSize(0)))
                .andExpect(jsonPath("$.cardiosPrevistos", hasSize(1)))
                .andExpect(jsonPath("$.cardiosPrevistos[0].tipo").value("ESTEIRA"))
                .andExpect(jsonPath("$.cardiosPrevistos[0].minutos").value(20));
    }

    @Test
    void completarOTreinoAcrescentaASerieQueFaltouEACargaPrevistaAcompanha() throws Exception {
        Long id = registrar(HOJE, primeiraDoSupino, 40);

        corrigir(id, """
                {"series": [{"id": %d, "carga": 40, "reps": 10}],
                 "novas": [{"seriePrevistaId": %d, "carga": 36, "reps": 9}],
                 "cardios": [{"tipo": "ESTEIRA", "minutos": 20}]}
                """.formatted(serieFeitaDa(id, primeiraDoSupino), segundaDoSupino.getId()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].series[1].ordem").value(2))
                .andExpect(jsonPath("$.exercicios[0].series[1].carga").value(36.0))
                .andExpect(jsonPath("$.exercicios[0].series[1].reps").value(9))
                .andExpect(jsonPath("$.exercicios[0].series[1].previstoCarga").value(40.0))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas", hasSize(0)))
                .andExpect(jsonPath("$.cardios", hasSize(1)));
        // É o último treino com essa série: a carga prevista acompanha
        assertThat(cargaPrevista(segundaDoSupino)).isEqualTo(36.0);
    }

    @Test
    void completarUmTreinoAntigoNaoMudaACargaQueVeioDoMaisNovo() throws Exception {
        Long antigo = registrar(HOJE.minusDays(3), primeiraDoSupino, 40);
        registrarComCarga(40, HOJE.minusDays(1)); // as duas séries do Supino, a 2ª com 40
        jdbc.update("update serie_prevista set carga = 45 where id = ?", segundaDoSupino.getId());

        corrigir(antigo, """
                {"series": [{"id": %d, "carga": 40, "reps": 10}],
                 "novas": [{"seriePrevistaId": %d, "carga": 30, "reps": 10}]}
                """.formatted(serieFeitaDa(antigo, primeiraDoSupino), segundaDoSupino.getId()))
                .andExpect(status().isNoContent());

        assertThat(cargaPrevista(segundaDoSupino)).isEqualTo(45.0);
        assertThat(jdbc.queryForObject("select count(*) from serie_feita where sessao_id = ?", Integer.class, antigo))
                .isEqualTo(2);
    }

    @Test
    void soAcrescentaSerieDesteTreinoQueAindaNaoEstaNele() throws Exception {
        Long id = registrar(HOJE, primeiraDoSupino, 40);
        Long primeira = serieFeitaDa(id, primeiraDoSupino);
        Long doTreinoA = treinoA.getExercicios().getFirst().getSeries().getFirst().getId();
        String mensagem = "Uma das séries acrescentadas não é deste treino, ou já está nele. Recarregue a página.";

        for (Long seriePrevista : new Long[] {doTreinoA, primeiraDoSupino.getId()}) {
            corrigir(id, """
                    {"series": [{"id": %d, "carga": 40, "reps": 10}],
                     "novas": [{"seriePrevistaId": %d, "carga": 40, "reps": 10}]}
                    """.formatted(primeira, seriePrevista))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value(mensagem));
        }
        corrigir(id, """
                {"series": [{"id": %1$d, "carga": 40, "reps": 10}],
                 "novas": [{"seriePrevistaId": %2$d, "carga": 40, "reps": 10},
                           {"seriePrevistaId": %2$d, "carga": 40, "reps": 9}]}
                """.formatted(primeira, segundaDoSupino.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));
        corrigir(id, """
                {"series": [{"id": %d, "carga": 40, "reps": 10}],
                 "novas": [{"seriePrevistaId": %d, "reps": 10}]}
                """.formatted(primeira, segundaDoSupino.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe a carga de todas as séries feitas."));

        // Nada mudou
        assertThat(jdbc.queryForObject("select count(*) from serie_feita where sessao_id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThat(cargaPrevista(segundaDoSupino)).isEqualTo(40.0);
    }

    @Test
    void corrigirACargaErradaDesfazASubidaDoPrevisto() throws Exception {
        Long id = registrarComCarga(400); // digitou 400 no lugar de 40
        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(400.0);
        Long serieFeita = jdbc.queryForObject(
                "select id from serie_feita where serie_prevista_id = ?", Long.class, primeiraDoSupino.getId());

        corrigir(id, """
                {"series": [{"id": %d, "carga": 40, "reps": 10, "sobra": 1}]}
                """.formatted(serieFeita)).andExpect(status().isNoContent());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(40.0);
        assertThat(jdbc.queryForObject("select carga from serie_feita where id = ?", Double.class, serieFeita))
                .isEqualTo(40.0);
    }

    @Test
    void corrigirPraUmaCargaAindaMaiorQueAPrevistaSobeComACargaCerta() throws Exception {
        Long id = registrarComCarga(420);
        Long serieFeita = jdbc.queryForObject(
                "select id from serie_feita where serie_prevista_id = ?", Long.class, primeiraDoSupino.getId());

        corrigir(id, """
                {"series": [{"id": %d, "carga": 42, "reps": 10}]}
                """.formatted(serieFeita)).andExpect(status().isNoContent());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(42.0);
    }

    @Test
    void corrigirPraMenosTambemBaixaAPrevista() throws Exception {
        Long id = registrarComCarga(40);

        corrigir(id, """
                {"series": [{"id": %d, "carga": 35, "reps": 10}]}
                """.formatted(serieFeitaDa(id, primeiraDoSupino))).andExpect(status().isNoContent());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(35.0);
    }

    @Test
    void corrigirOuExcluirUmTreinoAntigoNaoMudaACargaQueVeioDoMaisNovo() throws Exception {
        Long antigo = registrarComCarga(42, HOJE.minusDays(3));
        registrarComCarga(45, HOJE.minusDays(1));
        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(45.0);

        corrigir(antigo, """
                {"series": [{"id": %d, "carga": 30, "reps": 10}]}
                """.formatted(serieFeitaDa(antigo, primeiraDoSupino))).andExpect(status().isNoContent());
        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(45.0);

        mvc.perform(delete("/api/aluno/sessoes/{id}", antigo).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(45.0);
    }

    @Test
    void excluirOUltimoTreinoVoltaPraCargaDoAnterior() throws Exception {
        registrarComCarga(42, HOJE.minusDays(3));
        Long ultimo = registrarComCarga(45, HOJE.minusDays(1));

        mvc.perform(delete("/api/aluno/sessoes/{id}", ultimo).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(42.0);
    }

    @Test
    void corrigirTiraSerieTrocaCardioObservacaoEDor() throws Exception {
        Long id = cenario.treinouComDor(aluno, treinoB, HOJE.minusDays(1), 5, LocalDor.TORNOZELO).getId();
        Long primeira = serieFeitaDa(id, primeiraDoSupino);

        corrigir(id, """
                {"series": [{"id": %d, "carga": 40, "reps": 10}],
                 "cardios": [{"tipo": "BICICLETA", "minutos": 15, "nivel": 6}],
                 "observacao": "  Corrigido  ",
                 "dor": {"nivel": 0, "locais": ["TORNOZELO"]}}
                """.formatted(primeira)).andExpect(status().isNoContent());

        // As séries tiradas voltam a aparecer como não feitas: dá pra acrescentar de novo
        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[0].naoFeitas", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[1].series", hasSize(0)))
                .andExpect(jsonPath("$.exercicios[1].naoFeitas", hasSize(1)))
                .andExpect(jsonPath("$.cardios", hasSize(1)))
                .andExpect(jsonPath("$.cardios[0].tipo").value("BICICLETA"))
                .andExpect(jsonPath("$.observacao").value("Corrigido"))
                .andExpect(jsonPath("$.dor.nivel").value(0))
                .andExpect(jsonPath("$.dor.locais", hasSize(0)));
    }

    @Test
    void correcaoInvalidaResponde400() throws Exception {
        Long id = cenario.treinou(aluno, treinoB, HOJE.minusDays(1)).getId();
        Long deOutroTreino = cenario.treinou(aluno, treinoA, HOJE.minusDays(2)).getSeries().getFirst().getId();
        Long primeira = serieFeitaDa(id, primeiraDoSupino);

        corrigir(id, """
                {"series": [{"id": %d, "carga": 40, "reps": 10}]}
                """.formatted(deOutroTreino))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Uma das séries não é deste treino, ou veio repetida. Recarregue a página."));
        corrigir(id, """
                {"series": [{"id": %1$d, "carga": 40, "reps": 10}, {"id": %1$d, "carga": 40, "reps": 9}]}
                """.formatted(primeira))
                .andExpect(status().isBadRequest());
        corrigir(id, """
                {"series": [], "cardios": []}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "O treino precisa de pelo menos uma série ou um cardio. Pra apagar tudo, exclua o treino."));
        corrigir(id, """
                {"series": [{"id": %d, "carga": 1500, "reps": 10}]}
                """.formatted(primeira))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A carga pode ser de no máximo 1000 kg."));
        // Nada mudou
        assertThat(jdbc.queryForObject("select count(*) from serie_feita where sessao_id = ?", Integer.class, id))
                .isEqualTo(3);
    }

    @Test
    void excluirTiraDoHistoricoEDesfazASubidaDaCarga() throws Exception {
        Long id = registrarComCarga(400);

        mvc.perform(delete("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());

        assertThat(cargaPrevista(primeiraDoSupino)).isEqualTo(40.0);
        assertThat(jdbc.queryForObject("select count(*) from sessao", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from serie_feita", Integer.class)).isZero();
        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(aluno)))
                .andExpect(status().isNotFound());
    }

    @Test
    void treinoDeOutroAlunoResponde404EmTudo() throws Exception {
        Long id = cenario.treinou(aluno, treinoB, HOJE.minusDays(1)).getId();
        Usuario outro = cenario.aluno("Maria", "maria", professora);

        mvc.perform(get("/api/aluno/sessoes/{id}", id).with(logadoComo(outro)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/aluno/sessoes/{id}", id).with(logadoComo(outro)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cardios\": [{\"tipo\": \"ESTEIRA\", \"minutos\": 10}]}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/aluno/sessoes/{id}", id).with(logadoComo(outro)).with(comTokenCsrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/aluno/sessoes").with(logadoComo(professora)))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from sessao", Integer.class)).isEqualTo(1);
    }

    /** Registra o treino B de hoje pela API (a carga prevista acompanha) com essa carga na 1ª série do Supino. */
    private Long registrarComCarga(double carga) throws Exception {
        return registrarComCarga(carga, HOJE);
    }

    private Long registrarComCarga(double carga, LocalDate data) throws Exception {
        String resposta = mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"treinoId": %d, "data": "%s", "series": [
                                  {"seriePrevistaId": %d, "carga": %s, "reps": 10},
                                  {"seriePrevistaId": %d, "carga": 40, "reps": 10}
                                ]}
                                """.formatted(treinoB.getId(), data, primeiraDoSupino.getId(), carga,
                                segundaDoSupino.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.valueOf(resposta.replaceAll("\\D", ""));
    }

    /** Registra pela API o treino B com uma série só, como se o aluno tivesse finalizado antes da hora. */
    private Long registrar(LocalDate data, SeriePrevista serie, double carga) throws Exception {
        String resposta = mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"treinoId": %d, "data": "%s", "series": [
                                  {"seriePrevistaId": %d, "carga": %s, "reps": 10}
                                ]}
                                """.formatted(treinoB.getId(), data, serie.getId(), carga)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.valueOf(resposta.replaceAll("\\D", ""));
    }

    private ResultActions corrigir(Long sessaoId, String json) throws Exception {
        return mvc.perform(put("/api/aluno/sessoes/{id}", sessaoId).with(logadoComo(aluno)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private Double cargaPrevista(SeriePrevista serie) {
        return jdbc.queryForObject("select carga from serie_prevista where id = ?", Double.class, serie.getId());
    }

    private Long serieFeitaDa(Long sessaoId, SeriePrevista prevista) {
        return jdbc.queryForObject("select id from serie_feita where sessao_id = ? and serie_prevista_id = ?",
                Long.class, sessaoId, prevista.getId());
    }
}
