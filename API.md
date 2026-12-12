# Contrato da API

Este arquivo define o que o front espera do backend. O mock em `docs/js/mock/server.js` responde os mesmos formatos, e o backend Spring Boot (pasta `backend/`) implementa estas rotas.

- Base: `/api` (mesmo endereço do front, então sem CORS)
- Autenticação: sessão do Spring Security (cookie). Sem sessão válida, qualquer rota responde `401`.
- CSRF: o backend manda o cookie `XSRF-TOKEN`; todo `POST`, `PUT` e `DELETE` precisa repetir o valor dele no cabeçalho `X-XSRF-TOKEN`, senão recebe `403`. O `api.js` já faz isso.
- Datas: `"AAAA-MM-DD"`, no fuso de São Paulo
- Erros: status HTTP + `{ "mensagem": "texto para mostrar ao usuário" }`
- Regra de acesso: o aluno só acessa os próprios treinos e sessões; a professora só os alunos vinculados a ela. O backend confere isso pelo usuário logado, nunca pelo id que veio na URL. Rotas `/api/aluno/**` exigem o perfil `ALUNO` e `/api/professor/**` o perfil `PROFESSOR` (`403` para os outros).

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

## Login

### `POST /api/login`

Formulário (`application/x-www-form-urlencoded`), não JSON: campos `login` e `senha`. O login ignora maiúsculas e espaços nas pontas.

- `200` com o usuário logado (mesmo formato de `GET /api/me`) e o cookie de sessão;
- `401` com `{ "mensagem": "Usuário ou senha incorretos." }`.

Depois do login, o front manda a professora para `professora/inicio.html` e o aluno para `aluno/inicio.html`.

Não há rota de cadastro: as contas vêm da configuração do backend (ver README). No mock do GitHub Pages, qualquer senha entra; o login `professora` entra como professora e qualquer outro como aluno.

### `POST /api/logout`

Encerra a sessão. Responde `204`.

### `GET /api/me`

```json
{ "id": 1, "nome": "Gabriel", "perfis": ["ALUNO"] }
```

## Aluno

### `GET /api/aluno/inicio`

Próximo treino, semana e rotina ativa.

- Rotina `SEQUENCIA`: o próximo é o treino seguinte ao último feito (depois do último, volta pro primeiro). Faltar um dia não muda a ordem. A semana não tem `FALTOU` nem `PREVISTO`.
- Rotina `DIA_DA_SEMANA`: o próximo é o treino do dia de hoje. Se hoje não tem treino, ou se o aluno já treinou hoje, é o do próximo dia que tiver treino. Dia com treino e sem sessão, já passado, é `FALTOU`; futuro é `PREVISTO`. Dias antes do início da rotina nunca são `FALTOU`.
- `TREINOU` vale para qualquer sessão do aluno naquele dia.
- Sem rotina ativa (ou rotina sem treinos): `404` com a mensagem para mostrar.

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
- `ultimaExecucao` é a sessão mais recente em que o aluno fez o exercício do catálogo, em qualquer treino ou rotina (o histórico continua depois de trocar de rotina). Considera só as séries de trabalho: `carga` é a maior, `reps` são as de cada série, em ordem. É `null` se nunca foi feito.
- `sobraAlvo` é opcional (`null`); `carga` também pode ser `null` (exercício sem carga).
- Treino que não é da rotina ativa do aluno: `404`.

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
- `dor.nivel` de 0 a 10; `outroLocal` até 60 caracteres; `observacao` até 1000;
- o treino tem que ser da rotina ativa do aluno (`"Treino inválido."`);
- cada `seriePrevistaId` tem que ser desse treino, sem repetir.

`series`, `cardios` e `dor` podem faltar. Com `dor.nivel` 0, `locais` e `outroLocal` são ignorados. Textos em branco são gravados como vazios (`null`).

O backend guarda uma **cópia do previsto** (tipo, faixa, carga, sobra alvo) junto com cada série feita, pra que editar o treino depois não mude o histórico.

## Professora

A definir na próxima etapa: alunos, ficha do aluno, rotinas, treinos e catálogo de exercícios.
