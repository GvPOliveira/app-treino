package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A professora monta, edita e remove treinos. */
class TreinoProfessoraTest extends TesteDeIntegracao {

    @Autowired
    private ExercicioRepository exercicioRepository;

    @Autowired
    private RotinaRepository rotinaRepository;

    private Usuario professora;
    private Usuario aluno;
    private Long legPress;
    private Long rosca;

    @BeforeEach
    void montarCenario() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        legPress = exercicioRepository.save(new Exercicio("Leg press", "Pernas", false)).getId();
        rosca = exercicioRepository.save(new Exercicio("Rosca alternada", "Bíceps", true)).getId();
    }

    @Test
    void criaOTreinoComAProximaLetraEOAlunoJaVe() throws Exception {
        Rotina rotina = rotinaVazia(TipoDivisao.SEQUENCIA);

        Long idA = criarTreino(rotina.getId(), treino("Pernas", null, legPress)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replaceAll("\\D", "").transform(Long::valueOf);
        criarTreino(rotina.getId(), treino("Braços", null, rosca)).andExpect(status().isCreated());

        mvc.perform(get("/api/professor/treinos/{id}", idA).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.letra").value("A"))
                .andExpect(jsonPath("$.nome").value("Pernas"))
                .andExpect(jsonPath("$.rotina.aluno.nome").value("Gabriel"))
                .andExpect(jsonPath("$.exercicios", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[0].exercicio.nome").value("Leg press"))
                .andExpect(jsonPath("$.exercicios[0].descansoSegundos").value(90))
                .andExpect(jsonPath("$.exercicios[0].observacao").value("Desce devagar"))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].series[0].tipo").value("AQUECIMENTO"))
                .andExpect(jsonPath("$.exercicios[0].series[1].carga").value(100.0));

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximoTreino.letra").value("A"))
                .andExpect(jsonPath("$.proximoTreino.totalSeries").value(2))
                .andExpect(jsonPath("$.rotina.treinos[1].letra").value("B"));
    }

    @Test
    void cardioDoTreinoAparecePraProfessoraEPraOAlunoEEditarTroca() throws Exception {
        Rotina rotina = rotinaVazia(TipoDivisao.SEQUENCIA);
        String comCardio = treino("Pernas", null, legPress).replaceFirst("\\]}\\s*$", """
                ], "cardios": [
                  {"momento": "ANTES", "tipo": "ESTEIRA", "minutos": 10, "velocidadeKmh": 6.5, "inclinacao": 3},
                  {"momento": "DEPOIS", "tipo": "ESCADA", "minutos": 15, "nivel": 8, "observacao": " Ritmo leve "}
                ]}
                """);

        Long id = criarTreino(rotina.getId(), comCardio).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replaceAll("\\D", "").transform(Long::valueOf);

        mvc.perform(get("/api/professor/treinos/{id}", id).with(logadoComo(professora)))
                .andExpect(jsonPath("$.cardios", hasSize(2)))
                .andExpect(jsonPath("$.cardios[0].tipo").value("ESTEIRA"))
                .andExpect(jsonPath("$.cardios[0].momento").value("ANTES"))
                .andExpect(jsonPath("$.cardios[0].inclinacao").value(3.0))
                .andExpect(jsonPath("$.cardios[1].nivel").value(8))
                .andExpect(jsonPath("$.cardios[1].observacao").value("Ritmo leve"));

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", id).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardios", hasSize(2)))
                .andExpect(jsonPath("$.cardios[0].velocidadeKmh").value(6.5))
                .andExpect(jsonPath("$.cardios[1].tipo").value("ESCADA"));

        // Editar sem cardio tira o cardio do treino
        mvc.perform(put("/api/professor/treinos/{id}", id).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(treino("Pernas", null, legPress)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from treino_cardio", Integer.class)).isZero();
    }

    @Test
    void porDiaDaSemanaODiaEhObrigatorioENaoRepete() throws Exception {
        Rotina rotina = rotinaVazia(TipoDivisao.DIA_DA_SEMANA);

        criarTreino(rotina.getId(), treino("Pernas", null, legPress))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Escolha o dia da semana do treino."));
        criarTreino(rotina.getId(), treino("Pernas", "MONDAY", legPress)).andExpect(status().isCreated());
        criarTreino(rotina.getId(), treino("Braços", "MONDAY", rosca))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Já existe um treino na segunda-feira."));
        criarTreino(rotina.getId(), treino("Braços", "SATURDAY", rosca)).andExpect(status().isCreated());

        // A meta da semana vem dos dias com treino
        mvc.perform(get("/api/professor/rotinas/{id}", rotina.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.metaSemanal").value(2))
                .andExpect(jsonPath("$.treinos[1].diaSemana").value("SATURDAY"));
    }

    @Test
    void editarMontaDeNovoSemMudarOHistoricoDoAluno() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE.minusDays(10));
        Treino a = rotina.getTreinos().getFirst(); // Agachamento: aquecimento + 2 de trabalho
        cenario.treinou(aluno, a, HOJE.minusDays(1));

        mvc.perform(put("/api/professor/treinos/{id}", a.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(treino("Pernas novo", null, legPress)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/professor/treinos/{id}", a.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.nome").value("Pernas novo"))
                .andExpect(jsonPath("$.exercicios", hasSize(1)))
                .andExpect(jsonPath("$.exercicios[0].exercicio.nome").value("Leg press"));

        // As 3 séries feitas continuam, com a cópia do previsto; só o vínculo com a série antiga sumiu
        assertThat(jdbc.queryForObject("select count(*) from serie_feita", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from serie_feita where serie_prevista_id is null",
                Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(distinct previsto_carga) from serie_feita", Integer.class))
                .isEqualTo(2); // 20 kg do aquecimento e 50 kg do trabalho
    }

    @Test
    void editarComOsIdsAtualizaNoLugarEOAlunoFinalizaOTreinoQueComecou() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE.minusDays(10));
        Treino b = rotina.getTreinos().get(1); // Supino (2 de trabalho) e Crucifixo (1 de trabalho)
        var supino = b.getExercicios().get(0);
        Long primeiraDoSupino = supino.getSeries().get(0).getId();
        Long segundaDoSupino = supino.getSeries().get(1).getId();
        Long serieDoCrucifixo = b.getExercicios().get(1).getSeries().getFirst().getId();

        // O aluno abriu o treino B (tem os ids das séries no celular) e a professora edita no meio:
        // Leg press novo em primeiro, Supino com carga nova e uma série a mais, Crucifixo sai
        mvc.perform(put("/api/professor/treinos/{id}", b.getId()).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nome": "Peito novo", "exercicios": [
                                  {"exercicioId": %d, "series": [{"tipo": "TRABALHO", "repsMin": 10, "repsMax": 12}]},
                                  {"id": %d, "exercicioId": %d, "descansoSegundos": 120, "series": [
                                    {"id": %d, "tipo": "TRABALHO", "repsMin": 6, "repsMax": 8, "carga": 44},
                                    {"id": %d, "tipo": "TRABALHO", "repsMin": 6, "repsMax": 8, "carga": 44},
                                    {"tipo": "TRABALHO", "repsMin": 6, "repsMax": 8, "carga": 44}
                                  ]}
                                ]}
                                """.formatted(legPress, supino.getId(), supino.getExercicio().getId(),
                                primeiraDoSupino, segundaDoSupino)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/professor/treinos/{id}", b.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.exercicios", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].exercicio.nome").value("Leg press"))
                .andExpect(jsonPath("$.exercicios[1].id").value(supino.getId()))
                .andExpect(jsonPath("$.exercicios[1].descansoSegundos").value(120))
                .andExpect(jsonPath("$.exercicios[1].series", hasSize(3)))
                .andExpect(jsonPath("$.exercicios[1].series[0].id").value(primeiraDoSupino))
                .andExpect(jsonPath("$.exercicios[1].series[1].id").value(segundaDoSupino))
                .andExpect(jsonPath("$.exercicios[1].series[1].carga").value(44.0))
                .andExpect(jsonPath("$.exercicios[1].series[1].repsMax").value(8));

        // Finalizar com as séries do Supino funciona: o id delas não mudou
        mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"treinoId": %d, "series": [{"seriePrevistaId": %d, "carga": 44, "reps": 8}]}
                                """.formatted(b.getId(), primeiraDoSupino)))
                .andExpect(status().isCreated());
        // A série que saiu do treino (Crucifixo) não existe mais
        mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"treinoId": %d, "series": [{"seriePrevistaId": %d, "carga": 12, "reps": 12}]}
                                """.formatted(b.getId(), serieDoCrucifixo)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trocarOExercicioDoCatalogoOuMandarIdDeOutroTreinoCriaUmNovo() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE.minusDays(10));
        Treino a = rotina.getTreinos().get(0);
        Treino b = rotina.getTreinos().get(1);
        var agachamento = a.getExercicios().getFirst();
        Long serieDoAgachamento = agachamento.getSeries().get(1).getId();
        Long serieDoSupino = b.getExercicios().getFirst().getSeries().getFirst().getId();

        // Mesmo id do exercício, mas agora Leg press; e uma série com id do treino B
        mvc.perform(put("/api/professor/treinos/{id}", a.getId()).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nome": "Pernas", "exercicios": [
                                  {"id": %d, "exercicioId": %d, "series": [
                                    {"id": %d, "tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 100},
                                    {"id": %d, "tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 100}
                                  ]}
                                ]}
                                """.formatted(agachamento.getId(), legPress, serieDoAgachamento, serieDoSupino)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/professor/treinos/{id}", a.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.exercicios[0].exercicio.nome").value("Leg press"))
                .andExpect(jsonPath("$.exercicios[0].id").value(org.hamcrest.Matchers.not(agachamento.getId().intValue())));
        assertThat(jdbc.queryForObject("select count(*) from serie_prevista where id = ?", Integer.class,
                serieDoAgachamento)).isZero();
        // A série do treino B continua lá, intacta: um id de fora nunca muda outro treino
        assertThat(jdbc.queryForObject("select exercicio_treino_id from serie_prevista where id = ?", Long.class,
                serieDoSupino)).isEqualTo(b.getExercicios().getFirst().getId());
        assertThat(jdbc.queryForObject("select carga from serie_prevista where id = ?", Double.class,
                serieDoSupino)).isEqualTo(40.0);
    }

    @Test
    void removeTreinoQueNuncaFoiFeitoMasNaoOQueEstaNoHistorico() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE.minusDays(10));
        Treino a = rotina.getTreinos().get(0);
        Treino c = rotina.getTreinos().get(2);
        cenario.treinou(aluno, a, HOJE.minusDays(1));

        mvc.perform(delete("/api/professor/treinos/{id}", a.getId()).with(logadoComo(professora)).with(comTokenCsrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "Esse treino já foi feito pelo aluno e faz parte do histórico. Edite em vez de remover."));
        mvc.perform(delete("/api/professor/treinos/{id}", c.getId()).with(logadoComo(professora)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/professor/rotinas/{id}", rotina.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.treinos", hasSize(2)));
        // O próximo treino criado continua a partir da maior letra que sobrou (B), então vira C de novo
        criarTreino(rotina.getId(), treino("Costas", null, rosca)).andExpect(status().isCreated());
        mvc.perform(get("/api/professor/rotinas/{id}", rotina.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.treinos[2].letra").value("C"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            sem exercícios      | {"nome": "T", "exercicios": []}                                                                                   | Adicione pelo menos um exercício.
            sem nome            | {"nome": " ", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10}]}]}  | Dê um nome pro treino.
            exercício sem série | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": []}]}                                                  | Cada exercício precisa de pelo menos uma série.
            faixa invertida     | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 12, "repsMax": 8}]}]}  | O mínimo de repetições não pode ser maior que o máximo.
            carga negativa      | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": -1}]}]} | A carga não pode ser negativa.
            cardio sem tempo    | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10}]}], "cardios": [{"momento": "DEPOIS", "tipo": "ESTEIRA"}]} | No cardio, informe o tempo.
            cardio sem momento  | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10}]}], "cardios": [{"tipo": "ESCADA", "minutos": 10}]} | Escolha se o cardio é antes ou depois da musculação.
            inclinação demais   | {"nome": "T", "exercicios": [{"exercicioId": 1, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10}]}], "cardios": [{"momento": "ANTES", "tipo": "ESTEIRA", "minutos": 10, "inclinacao": 40}]} | A inclinação pode ser de no máximo 30%.
            exercício que não existe | {"nome": "T", "exercicios": [{"exercicioId": 99999999, "series": [{"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10}]}]} | Um dos exercícios não existe mais no catálogo. Recarregue a página.
            """)
    void treinoInvalidoResponde400ComMensagem(String caso, String corpo, String mensagem) throws Exception {
        Rotina rotina = rotinaVazia(TipoDivisao.SEQUENCIA);

        criarTreino(rotina.getId(), corpo.replace("\"exercicioId\": 1,", "\"exercicioId\": " + legPress + ","))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(mensagem));
    }

    @Test
    void treinoDeAlunoDeOutraProfessoraResponde404() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        Long treinoId = rotina.getTreinos().getFirst().getId();
        Usuario outra = cenario.professora("Bia", "bia");

        mvc.perform(get("/api/professor/treinos/{id}", treinoId).with(logadoComo(outra)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/professor/treinos/{id}", treinoId).with(logadoComo(outra)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(treino("X", null, legPress)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/professor/treinos/{id}", treinoId).with(logadoComo(outra)).with(comTokenCsrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/professor/rotinas/{id}/treinos", rotina.getId()).with(logadoComo(outra))
                        .with(comTokenCsrf()).contentType(MediaType.APPLICATION_JSON).content(treino("X", null, legPress)))
                .andExpect(status().isNotFound());
    }

    @Test
    void exercicioPorTempoTemAFaixaEmSegundosESemSobra() throws Exception {
        Long prancha = exercicioRepository.save(new Exercicio("Prancha", "Abdômen", false, true)).getId();
        Rotina rotina = rotinaVazia(TipoDivisao.SEQUENCIA);
        String comPrancha = """
                {"nome": "Core", "exercicios": [
                  {"exercicioId": %d, "series": [{"tipo": "TRABALHO", "repsMin": 60, "repsMax": 120, "sobraAlvo": 2}]}
                ]}
                """.formatted(prancha);

        Long id = criarTreino(rotina.getId(), comPrancha).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().replaceAll("\\D", "").transform(Long::valueOf);
        // A sobra é contada em repetições: num exercício por tempo ela não se aplica
        assertThat(jdbc.queryForObject("select sobra_alvo from serie_prevista where reps_max = 120", Integer.class))
                .isNull();

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", id).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].porTempo").value(true))
                .andExpect(jsonPath("$.exercicios[0].series[0].repsMax").value(120));

        // 120 "repetições" num exercício que não é por tempo é engano de digitação
        criarTreino(rotina.getId(), comPrancha.replace("\"exercicioId\": " + prancha, "\"exercicioId\": " + legPress))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("As repetições vão de 1 a 100 (Leg press). "
                        + "Se ele é feito por tempo, marque isso no exercício do catálogo."));
        criarTreino(rotina.getId(), comPrancha.replace("\"repsMax\": 120", "\"repsMax\": 601"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O tempo vai de 1 a 600 segundos."));
    }

    private Rotina rotinaVazia(TipoDivisao divisao) {
        return rotinaRepository.save(new Rotina(aluno, professora, "Rotina nova", Objetivo.HIPERTROFIA,
                Dificuldade.INICIANTE, divisao, 3, null, HOJE));
    }

    private ResultActions criarTreino(Long rotinaId, String corpo) throws Exception {
        return mvc.perform(post("/api/professor/rotinas/{id}/treinos", rotinaId)
                .with(logadoComo(professora)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    /** Um treino com um exercício: aquecimento 12–15 com 40 kg e trabalho 8–10 com 100 kg. */
    private static String treino(String nome, String dia, Long exercicioId) {
        return """
                {"nome": "%s", "diaSemana": %s, "exercicios": [
                  {"exercicioId": %d, "descansoSegundos": 90, "observacao": " Desce devagar ", "series": [
                    {"tipo": "AQUECIMENTO", "repsMin": 12, "repsMax": 15, "carga": 40},
                    {"tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 100, "sobraAlvo": 2}
                  ]}
                ]}
                """.formatted(nome, dia == null ? "null" : "\"" + dia + "\"", exercicioId);
    }
}
