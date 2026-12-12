# Contrato da API

Este arquivo define o que o front espera do backend. O mock em `docs/js/mock/server.js` responde exatamente estes formatos; o backend Spring Boot vai implementar as mesmas rotas.

- Base: `/api` (mesmo endereço do front, então sem CORS)
- Autenticação: sessão do Spring Security (cookie). Sem sessão válida, qualquer rota responde `401`.
- Datas: `"AAAA-MM-DD"`, no fuso de São Paulo
- Erros: status HTTP + `{ "mensagem": "texto para mostrar ao usuário" }`
- Regra de acesso: o aluno só acessa os próprios treinos e sessões; a professora só os alunos vinculados a ela. O backend confere isso pelo usuário logado, nunca pelo id que veio na URL.

## Enums

| Enum | Valores |
| --- | --- |
| Perfil | `PROFESSOR`, `ALUNO` |
| Objetivo | `HIPERTROFIA`, `EMAGRECIMENTO`, `FORCA`, `CONDICIONAMENTO`, `QUALIDADE_DE_VIDA` |
| Dificuldade | `ADAPTACAO`, `INICIANTE`, `INTERMEDIARIO`, `AVANCADO` |
| TipoDivisao | `DIA_DA_SEMANA`, `SEQUENCIA` |
| TipoSerie | `AQUECIMENTO`, `TRABALHO` |
| TipoCardio | `ESTEIRA`, `CORRIDA`, `BICICLETA`, `OUTRO` |
| LocalDor | `TORNOZELO`, `JOELHO`, `OUTRO` |
| StatusDia | `TREINOU`, `FALTOU`, `PREVISTO`, `HOJE`, `SEM_TREINO` |

## Aluno

### `GET /api/me`

```json
{ "id": 1, "nome": "Gabriel", "perfis": ["ALUNO"] }
```

### `GET /api/aluno/inicio`

Próximo treino, semana e rotina ativa.

- Rotina `SEQUENCIA`: o próximo é o treino seguinte ao último feito (depois do último, volta pro primeiro). Faltar um dia não muda a ordem. A semana não tem `FALTOU` nem `PREVISTO`.
- Rotina `DIA_DA_SEMANA`: o próximo é o treino do dia de hoje. Dia com treino e sem sessão, já passado, é `FALTOU`; futuro é `PREVISTO`.

```json
{
  "proximoTreino": { "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps", "totalExercicios": 3, "totalSeries": 10 },
  "treinouHoje": false,
  "ultimoFeito": { "letra": "A", "nome": "Treino A: pernas", "data": "2026-12-10" },
  "semana": {
    "meta": 3,
    "feitos": 1,
    "dias": [
      { "data": "2026-12-07", "status": "SEM_TREINO" },
      { "data": "2026-12-10", "status": "TREINOU" },
      { "data": "2026-12-12", "status": "HOJE" }
    ]
  },
  "rotina": {
    "id": 10,
    "nome": "Rotina de dezembro",
    "objetivo": "HIPERTROFIA",
    "tipoDivisao": "SEQUENCIA",
    "orientacoes": "Descanse de 60 a 90 segundos entre as séries.",
    "treinos": [
      { "id": 1, "letra": "A", "nome": "Treino A: pernas", "totalExercicios": 5, "ultimaData": "2026-12-10", "proximo": false },
      { "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps", "totalExercicios": 3, "ultimaData": null, "proximo": true }
    ]
  }
}
```

`semana.dias` sempre tem os 7 dias, de segunda a domingo (o exemplo mostra só 3).

### `GET /api/aluno/treinos/{id}/execucao`

O treino pronto para executar, com a última execução de cada exercício.

```json
{
  "id": 2,
  "letra": "B",
  "nome": "Treino B: peito e tríceps",
  "exercicios": [
    {
      "id": 1010,
      "ordem": 2,
      "nome": "Crucifixo com halteres",
      "grupoMuscular": "Peito",
      "cargaPorHalter": true,
      "descansoSegundos": 60,
      "observacao": "Desce em 3 segundos",
      "ultimaExecucao": { "data": "2026-12-05", "carga": 12, "reps": [12, 11, 10] },
      "series": [
        { "id": 1012, "ordem": 1, "tipo": "TRABALHO", "repsMin": 10, "repsMax": 12, "carga": 12, "sobraAlvo": 2 }
      ]
    }
  ]
}
```

- `id` do exercício é o id do exercício **dentro do treino** (com ordem, descanso e séries), não o id do catálogo.
- `ultimaExecucao` considera só as séries de trabalho; é `null` se nunca foi feito.
- `sobraAlvo` é opcional (`null`).

### `POST /api/aluno/sessoes`

Registra o treino feito hoje. Responde `201` com `{ "id": 503 }`.

```json
{
  "treinoId": 2,
  "series": [
    { "seriePrevistaId": 1012, "carga": 12, "reps": 12, "sobra": 2 }
  ],
  "cardios": [
    { "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6.5, "distanciaKm": null }
  ],
  "observacao": "A polia estava ocupada, troquei a ordem.",
  "dor": { "nivel": 3, "locais": ["TORNOZELO"], "outroLocal": "" }
}
```

Validações (`400` com mensagem):

- pelo menos uma série ou um cardio;
- `carga` ≥ 0 e `reps` ≥ 0 em toda série;
- cardio com `minutos` e com `velocidadeKmh` ou `distanciaKm`;
- `dor.nivel` de 0 a 10; `outroLocal` até 60 caracteres; `observacao` até 1000.

O backend guarda uma **cópia do previsto** (tipo, faixa, carga, sobra alvo) junto com cada série feita, pra que editar o treino depois não mude o histórico.

## Professora

A definir na próxima etapa: alunos, ficha do aluno, rotinas, treinos e catálogo de exercícios.
