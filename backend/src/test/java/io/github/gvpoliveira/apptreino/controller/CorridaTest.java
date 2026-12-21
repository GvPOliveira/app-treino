package io.github.gvpoliveira.apptreino.controller;

import com.jayway.jsonpath.JsonPath;
import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/**
 * Corrida: o plano montado pela professora (PUT/DELETE /api/professor/alunos/{id}/plano-corrida)
 * e as corridas registradas pelo aluno (/api/aluno/corridas). HOJE é quinta, 10/12/2026.
 */
class CorridaTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;

    /** Duas semanas: na 1, duas corridas leves; na 2, um longão. Começa na quarta 09/12, então a semana 1 é a de 07/12. */
    private static final String PLANO = """
            { "nome": "Volta aos 10 km", "objetivo": "Correr 10 km sem dor", "dataInicio": "2026-12-09",
              "semanas": [
                { "corridas": [
                    { "tipo": "LEVE", "duracaoMin": 20, "paceDeSeg": 375, "paceAteSeg": 420, "descricao": "Dá pra conversar" },
                    { "tipo": "LEVE", "duracaoMin": 25 } ] },
                { "corridas": [ { "tipo": "LONGO", "distanciaKm": 6 } ] }
              ] }
            """;

    @BeforeEach
    void criarUsuarios() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
    }

    private ResultActions salvarPlano(Usuario quem, Usuario doAluno, String corpo) throws Exception {
        return mvc.perform(put("/api/professor/alunos/{id}/plano-corrida", doAluno.getId())
                .with(logadoComo(quem)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions registrar(Usuario quem, String corpo) throws Exception {
        return mvc.perform(post("/api/aluno/corridas").with(logadoComo(quem)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions corrigir(Usuario quem, long id, String corpo) throws Exception {
        return mvc.perform(put("/api/aluno/corridas/{id}", id).with(logadoComo(quem)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions painel(Usuario quem) throws Exception {
        return mvc.perform(get("/api/aluno/corridas").with(logadoComo(quem)));
    }

    private static long id(ResultActions resposta, String caminho) throws Exception {
        return ((Number) JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), caminho)).longValue();
    }

    private static String corrida(String data, Long previstaId) {
        return """
                { "previstaId": %s, "data": "%s", "tipo": "LEVE", "local": "RUA", "distanciaKm": 4.2, "duracaoSeg": 1500 }
                """.formatted(previstaId, data);
    }

    @Test
    void professoraMontaOPlanoEAlunoRegistraACorridaPrevista() throws Exception {
        ResultActions plano = salvarPlano(professora, aluno, PLANO)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Volta aos 10 km"))
                .andExpect(jsonPath("$.dataInicio").value("2026-12-07"))
                .andExpect(jsonPath("$.dataFim").value("2026-12-20"))
                .andExpect(jsonPath("$.totalSemanas").value(2))
                .andExpect(jsonPath("$.semanaAtual").value(1))
                .andExpect(jsonPath("$.semanas[0].inicio").value("2026-12-07"))
                .andExpect(jsonPath("$.semanas[0].corridas", hasSize(2)))
                .andExpect(jsonPath("$.semanas[0].corridas[0].paceDeSeg").value(375))
                .andExpect(jsonPath("$.semanas[0].corridas[0].feita").isEmpty())
                .andExpect(jsonPath("$.semanas[1].corridas[0].tipo").value("LONGO"));
        long primeira = id(plano, "$.semanas[0].corridas[0].id");

        ResultActions feita = registrar(aluno, corrida("2026-12-09", primeira))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paceSeg").value(357)) // 1500 s ÷ 4,2 km = 5:57/km
                .andExpect(jsonPath("$.prevista.semana").value(1))
                .andExpect(jsonPath("$.prevista.duracaoMin").value(20));
        long corridaId = id(feita, "$.id");

        painel(aluno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aluno.nome").value("Gabriel"))
                .andExpect(jsonPath("$.hoje").value("2026-12-10"))
                .andExpect(jsonPath("$.plano.semanas[0].corridas[0].feita.id").value(corridaId))
                .andExpect(jsonPath("$.plano.semanas[0].corridas[0].feita.data").value("2026-12-09"))
                .andExpect(jsonPath("$.plano.semanas[0].corridas[1].feita").isEmpty())
                .andExpect(jsonPath("$.semanas", hasSize(1)))
                .andExpect(jsonPath("$.semanas[0].km").value(4.2))
                .andExpect(jsonPath("$.semanas[0].paceLeveSeg").value(357))
                .andExpect(jsonPath("$.corridas", hasSize(1)))
                .andExpect(jsonPath("$.alertas", hasSize(0)));

        // A mesma corrida do plano não pode ser registrada duas vezes
        registrar(aluno, corrida("2026-12-10", primeira))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Essa corrida do plano já foi registrada. Corrija o registro dela."));
        // Corrida avulsa (sem previstaId) pode
        registrar(aluno, corrida("2026-12-10", null)).andExpect(status().isCreated());
    }

    @Test
    void editarOPlanoMantemOFeitoETirarACorridaDoPlanoNaoApagaOHistorico() throws Exception {
        ResultActions plano = salvarPlano(professora, aluno, PLANO).andExpect(status().isCreated());
        long primeira = id(plano, "$.semanas[0].corridas[0].id");
        long corridaId = id(registrar(aluno, corrida("2026-12-09", primeira)).andExpect(status().isCreated()), "$.id");

        // Editou a primeira (mais tempo) e tirou a segunda: a primeira continua feita, com o mesmo id
        salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [ { "id": %d, "tipo": "LEVE", "duracaoMin": 30 } ] } ] }
                """.formatted(primeira))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSemanas").value(1))
                .andExpect(jsonPath("$.semanas[0].corridas", hasSize(1)))
                .andExpect(jsonPath("$.semanas[0].corridas[0].id").value(primeira))
                .andExpect(jsonPath("$.semanas[0].corridas[0].duracaoMin").value(30))
                .andExpect(jsonPath("$.semanas[0].corridas[0].feita.id").value(corridaId));

        // Tirou a corrida que já tinha sido feita: o registro continua, só sem a ligação com o plano
        salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [ { "tipo": "LONGO", "distanciaKm": 5 } ] } ] }
                """).andExpect(status().isOk());
        painel(aluno)
                .andExpect(jsonPath("$.corridas", hasSize(1)))
                .andExpect(jsonPath("$.corridas[0].id").value(corridaId))
                .andExpect(jsonPath("$.corridas[0].prevista").isEmpty())
                .andExpect(jsonPath("$.plano.semanas[0].corridas[0].feita").isEmpty());
        assertThat(jdbc.queryForObject("select count(*) from plano_corrida", Integer.class)).isEqualTo(1);
    }

    @Test
    void diaDaCorridaVemComADataEOrdenaASemana() throws Exception {
        // Vieram fora de ordem: domingo, uma sem dia e quinta. Gravadas na ordem dos dias, a sem dia no fim
        ResultActions plano = salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [
                      { "diaSemana": "SUNDAY", "tipo": "LONGO", "distanciaKm": 6 },
                      { "tipo": "LEVE", "duracaoMin": 20 },
                      { "diaSemana": "THURSDAY", "tipo": "LEVE", "duracaoMin": 30 } ] } ] }
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semanas[0].corridas[0].diaSemana").value("THURSDAY"))
                .andExpect(jsonPath("$.semanas[0].corridas[0].data").value("2026-12-10"))
                .andExpect(jsonPath("$.semanas[0].corridas[1].diaSemana").value("SUNDAY"))
                .andExpect(jsonPath("$.semanas[0].corridas[1].data").value("2026-12-13"))
                .andExpect(jsonPath("$.semanas[0].corridas[2].diaSemana").isEmpty())
                .andExpect(jsonPath("$.semanas[0].corridas[2].data").isEmpty())
                .andExpect(jsonPath("$.semanas[0].corridas[2].duracaoMin").value(20));
        long quinta = id(plano, "$.semanas[0].corridas[0].id");
        long semDia = id(plano, "$.semanas[0].corridas[2].id");

        // A sem dia ganhou a segunda: vai pra frente, e as duas mantêm o id
        salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [
                      { "id": %d, "diaSemana": "THURSDAY", "tipo": "LEVE", "duracaoMin": 30 },
                      { "id": %d, "diaSemana": "MONDAY", "tipo": "LEVE", "duracaoMin": 20 } ] } ] }
                """.formatted(quinta, semDia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas[0].corridas[0].id").value(semDia))
                .andExpect(jsonPath("$.semanas[0].corridas[0].data").value("2026-12-07"))
                .andExpect(jsonPath("$.semanas[0].corridas[1].id").value(quinta));

        // Dia que não existe
        salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [ { "diaSemana": "QUINTA", "tipo": "LEVE", "duracaoMin": 30 } ] } ] }
                """).andExpect(status().isBadRequest());
    }

    @Test
    void corridasDeHojeTrazSoAsMarcadasPraHojeFeitasOuNao() throws Exception {
        // Sem plano: lista vazia
        mvc.perform(get("/api/aluno/corridas/hoje").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-12-10"))
                .andExpect(jsonPath("$.corridas", hasSize(0)));

        // HOJE é quinta da semana 1. Só a de quinta da semana 1 entra: não a sem dia, não a de
        // domingo, nem a de quinta da semana 2
        ResultActions plano = salvarPlano(professora, aluno, """
                { "nome": "Volta aos 10 km", "dataInicio": "2026-12-07",
                  "semanas": [
                    { "corridas": [
                        { "diaSemana": "THURSDAY", "tipo": "LEVE", "duracaoMin": 30, "descricao": "Depois do tornozelo." },
                        { "tipo": "LEVE", "duracaoMin": 20 },
                        { "diaSemana": "SUNDAY", "tipo": "LONGO", "distanciaKm": 6 } ] },
                    { "corridas": [ { "diaSemana": "THURSDAY", "tipo": "LEVE", "duracaoMin": 35 } ] }
                  ] }
                """).andExpect(status().isCreated());
        long quinta = id(plano, "$.semanas[0].corridas[0].id");

        mvc.perform(get("/api/aluno/corridas/hoje").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corridas", hasSize(1)))
                .andExpect(jsonPath("$.corridas[0].id").value(quinta))
                .andExpect(jsonPath("$.corridas[0].data").value("2026-12-10"))
                .andExpect(jsonPath("$.corridas[0].duracaoMin").value(30))
                .andExpect(jsonPath("$.corridas[0].descricao").value("Depois do tornozelo."))
                .andExpect(jsonPath("$.corridas[0].feita").isEmpty());

        // Depois de registrar, continua na lista, com o que foi feito
        long corridaId = id(registrar(aluno, corrida("2026-12-10", quinta)).andExpect(status().isCreated()), "$.id");
        mvc.perform(get("/api/aluno/corridas/hoje").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.corridas", hasSize(1)))
                .andExpect(jsonPath("$.corridas[0].feita.id").value(corridaId));

        // A professora não usa essa rota (o perfil dela é outro)
        mvc.perform(get("/api/aluno/corridas/hoje").with(logadoComo(professora)))
                .andExpect(status().isForbidden());
    }

    @Test
    void encerrarOPlanoTiraDaTelaENaoDeixaRegistrarNele() throws Exception {
        long primeira = id(salvarPlano(professora, aluno, PLANO), "$.semanas[0].corridas[0].id");

        mvc.perform(delete("/api/professor/alunos/{id}/plano-corrida", aluno.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/professor/alunos/{id}/plano-corrida", aluno.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf()))
                .andExpect(status().isNotFound());

        painel(aluno).andExpect(jsonPath("$.plano").isEmpty());
        registrar(aluno, corrida("2026-12-09", primeira))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Essa corrida não está mais no plano. Recarregue a página."));

        // Um plano novo depois do encerrado: é criado (201), e o antigo fica guardado
        salvarPlano(professora, aluno, PLANO).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from plano_corrida", Integer.class)).isEqualTo(2);
    }

    @Test
    void corrigeEExcluiACorrida() throws Exception {
        long id = id(registrar(aluno, """
                { "data": "2026-12-08", "tipo": "LEVE", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800,
                  "dorNivel": 2, "dorLocais": ["TORNOZELO", "OUTRO"], "dorOutroLocal": "canela", "esforco": 4 }
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dorLocais", hasSize(2)))
                .andExpect(jsonPath("$.dorOutroLocal").value("canela")), "$.id");

        // Corrigiu: sem dor (os locais saem) e informou a dor no dia seguinte
        corrigir(aluno, id, """
                { "data": "2026-12-08", "tipo": "LONGO", "local": "ESTEIRA", "distanciaKm": 6, "duracaoSeg": 2160,
                  "dorNivel": 0, "dorLocais": ["TORNOZELO"], "dorDiaSeguinte": 0, "observacao": "  Tranquila  " }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("LONGO"))
                .andExpect(jsonPath("$.local").value("ESTEIRA"))
                .andExpect(jsonPath("$.paceSeg").value(360))
                .andExpect(jsonPath("$.dorLocais", hasSize(0)))
                .andExpect(jsonPath("$.dorOutroLocal").isEmpty())
                .andExpect(jsonPath("$.dorDiaSeguinte").value(0))
                .andExpect(jsonPath("$.esforco").isEmpty())
                .andExpect(jsonPath("$.observacao").value("Tranquila"));

        // Outro aluno não mexe na corrida
        Usuario outro = cenario.aluno("Bia", "bia", professora);
        corrigir(outro, id, corrida("2026-12-08", null)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/aluno/corridas/{id}", id).with(logadoComo(outro)).with(comTokenCsrf()))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/aluno/corridas/{id}", id).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from corrida", Integer.class)).isZero();
    }

    @Test
    void recusaCorridaComErroDeDigitacaoOuNoFuturo() throws Exception {
        registrar(aluno, """
                { "data": "2026-12-11", "tipo": "LEVE", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A data da corrida não pode ser no futuro."));
        // 10 km em 10 minutos: pace de 1:00/km, alguém digitou errado
        registrar(aluno, """
                { "data": "2026-12-10", "tipo": "LEVE", "local": "RUA", "distanciaKm": 10, "duracaoSeg": 600 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "O pace ficou fora do normal (entre 2:30 e 20:00 por km). Confira a distância e o tempo."));
        registrar(aluno, """
                { "data": "2026-12-10", "tipo": "LEVE", "local": "RUA", "distanciaKm": 0, "duracaoSeg": 1800 }
                """)
                .andExpect(jsonPath("$.mensagem").value("A distância vai de 0,1 a 100 km."));
        registrar(aluno, """
                { "data": "2026-12-10", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800 }
                """)
                .andExpect(jsonPath("$.mensagem").value("Escolha o tipo da corrida."));
        registrar(aluno, """
                { "data": "2026-12-10", "tipo": "LEVE", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800, "dorNivel": 11 }
                """)
                .andExpect(jsonPath("$.mensagem").value("A dor vai de 0 a 10."));

        // Corrida prevista do plano de outro aluno
        Usuario outro = cenario.aluno("Bia", "bia", professora);
        long doOutro = id(salvarPlano(professora, outro, PLANO), "$.semanas[0].corridas[0].id");
        registrar(aluno, corrida("2026-12-09", doOutro))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Essa corrida não está mais no plano. Recarregue a página."));

        assertThat(jdbc.queryForObject("select count(*) from corrida", Integer.class)).isZero();
    }

    @Test
    void recusaPlanoVazioOuComCorridaSemNada() throws Exception {
        salvarPlano(professora, aluno, """
                { "nome": "Plano", "dataInicio": "2026-12-07", "semanas": [ { "corridas": [] } ] }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Coloque pelo menos uma corrida no plano."));
        salvarPlano(professora, aluno, """
                { "nome": "Plano", "dataInicio": "2026-12-07", "semanas": [ { "corridas": [ { "tipo": "LEVE" } ] } ] }
                """)
                .andExpect(jsonPath("$.mensagem").value("Em cada corrida, informe o tempo, a distância ou uma descrição."));
        salvarPlano(professora, aluno, """
                { "nome": "Plano", "dataInicio": "2026-12-07",
                  "semanas": [ { "corridas": [ { "tipo": "LEVE", "duracaoMin": 30, "paceDeSeg": 420, "paceAteSeg": 360 } ] } ] }
                """)
                .andExpect(jsonPath("$.mensagem").value("No pace, o primeiro valor é o mais rápido (o menor), ex.: de 6:00 a 6:30."));
        salvarPlano(professora, aluno, """
                { "nome": " ", "dataInicio": "2026-12-07", "semanas": [ { "corridas": [ { "tipo": "LEVE", "duracaoMin": 30 } ] } ] }
                """)
                .andExpect(jsonPath("$.mensagem").value("Dê um nome ao plano."));

        assertThat(jdbc.queryForObject("select count(*) from plano_corrida", Integer.class)).isZero();
    }

    @Test
    void avisaQuandoADorPassaDe3OuPioraNoDiaSeguinte() throws Exception {
        long id = id(registrar(aluno, """
                { "data": "2026-12-08", "tipo": "LEVE", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800,
                  "dorNivel": 5, "dorLocais": ["TORNOZELO"] }
                """), "$.id");
        painel(aluno)
                .andExpect(jsonPath("$.alertas", hasSize(1)))
                .andExpect(jsonPath("$.alertas[0].tipo").value("DOR_ALTA"))
                .andExpect(jsonPath("$.alertas[0].corridaId").value(id))
                .andExpect(jsonPath("$.alertas[0].mensagem").value(
                        "Dor 5/10 (tornozelo) na corrida de 08/12. Acima de 3, a regra da dor é voltar ao volume da semana anterior."))
                .andExpect(jsonPath("$.semanas[0].dorMaxima").value(5));

        corrigir(aluno, id, """
                { "data": "2026-12-08", "tipo": "LEVE", "local": "RUA", "distanciaKm": 5, "duracaoSeg": 1800,
                  "dorNivel": 2, "dorLocais": ["TORNOZELO"], "dorDiaSeguinte": 3 }
                """).andExpect(status().isOk());
        painel(aluno)
                .andExpect(jsonPath("$.alertas[0].tipo").value("DOR_DIA_SEGUINTE"))
                .andExpect(jsonPath("$.alertas[0].mensagem").value(
                        "No dia seguinte à corrida de 08/12, a dor foi 3/10, pior que durante a corrida (2/10). "
                                + "Pela regra da dor, volte ao volume da semana anterior antes de avançar."));
    }

    @Test
    void professoraSoVeEMontaPlanoDosAlunosDela() throws Exception {
        registrar(aluno, corrida("2026-12-09", null)).andExpect(status().isCreated());
        mvc.perform(get("/api/professor/alunos/{id}/corridas", aluno.getId()).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aluno.nome").value("Gabriel"))
                .andExpect(jsonPath("$.corridas", hasSize(1)));

        Usuario outra = cenario.professora("Carla", "carla");
        mvc.perform(get("/api/professor/alunos/{id}/corridas", aluno.getId()).with(logadoComo(outra)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Aluno não encontrado."));
        salvarPlano(outra, aluno, PLANO).andExpect(status().isNotFound());

        // Aluno não usa as rotas da professora, e a professora não registra corrida
        salvarPlano(aluno, aluno, PLANO).andExpect(status().isForbidden());
        registrar(professora, corrida("2026-12-09", null)).andExpect(status().isForbidden());
    }
}
