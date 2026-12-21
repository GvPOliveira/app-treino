package io.github.gvpoliveira.apptreino.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Resposta de GET /api/aluno/corridas/hoje: as corridas que o plano ativo marca pra hoje, feitas
 * ou não (é o aviso "Hoje tem corrida" do início). data é o dia a que a resposta se refere: uma
 * resposta guardada no celular (sem internet) pode ser de outro dia, e a tela confere.
 */
public record CorridasDeHojeResponse(LocalDate data, List<PlanoCorridaResponse.CorridaPrevista> corridas) {
}
