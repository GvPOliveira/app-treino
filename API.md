# Contrato da API

Este arquivo define o que o front espera do backend. O mock em `docs/js/mock/server.js` responde os mesmos formatos, e o backend Spring Boot (pasta `backend/`) implementa estas rotas.

- Base: `/api` (mesmo endereço do front, então sem CORS)
- Autenticação: sessão do Spring Security (cookie `SESSION`). A sessão fica guardada no banco (Spring Session JDBC), então sobrevive quando o app reinicia, e dura 30 dias sem uso. Sem sessão válida, qualquer rota responde `401`; o front manda para `login.html?voltar=<página>` e, depois de entrar, volta para a página.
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
| TipoCardio | `ESTEIRA`, `ESCADA`, `BICICLETA`, `ELIPTICO`, `REMO`, `CORRIDA` (na rua), `OUTRO` |
| MomentoCardio | `ANTES`, `DEPOIS` (da musculação) |
| LocalDor | `TORNOZELO`, `JOELHO`, `OUTRO` |
| StatusDia | `TREINOU`, `FALTOU`, `PREVISTO`, `HOJE`, `SEM_TREINO` |
| Periodo | `SEMANAS_4`, `MESES_3`, `TUDO` (desde o primeiro treino) |
| TipoCorrida | `LEVE`, `LONGO` (longão), `RITMO`, `INTERVALADO`, `PROVA` (prova ou teste) |
| LocalCorrida | `RUA`, `ESTEIRA`, `PISTA`, `OUTRO` |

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
  "proximoTreino": { "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps", "totalExercicios": 3, "totalSeries": 10, "diaSemana": null },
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

`proximoTreino.diaSemana` só vem preenchido em `DIA_DA_SEMANA` (`MONDAY` … `SUNDAY`). A tela usa para saber se o treino é de hoje ou se hoje é dia de descanso.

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
      "porTempo": false,
      "descansoSegundos": 60,
      "observacao": "Desce em 3 segundos",
      "ultimaExecucao": { "data": "2026-12-05", "carga": 12, "reps": [12, 11, 10], "podeSubirCarga": false },
      "series": [
        { "id": 1012, "ordem": 1, "tipo": "TRABALHO", "repsMin": 10, "repsMax": 12, "carga": 12, "sobraAlvo": 2 }
      ]
    }
  ],
  "cardios": [
    { "momento": "ANTES", "tipo": "ESTEIRA", "minutos": 10, "velocidadeKmh": 6.5, "inclinacao": 3,
      "nivel": null, "distanciaKm": null, "observacao": null }
  ]
}
```

- `cardios` é o cardio que a professora montou no treino, na ordem dela (lista vazia se não tem). O aluno não adiciona cardio por conta própria: ele registra o que a professora previu.
- `id` do exercício é o id do exercício **dentro do treino** (com ordem, descanso e séries), não o id do catálogo.
- `ultimaExecucao` é a sessão mais recente em que o aluno fez o exercício do catálogo, em qualquer treino ou rotina (o histórico continua depois de trocar de rotina). Considera só as séries de trabalho: `carga` é a maior, `reps` são as de cada série, em ordem. `podeSubirCarga` é `true` quando, nessa vez, o aluno fez o máximo da faixa em todas as séries de trabalho com a carga prevista ou mais. É `null` se nunca foi feito.
- `sobraAlvo` é opcional (`null`); `carga` também pode ser `null` (exercício sem carga).
- Treino que não é da rotina ativa do aluno: `404`.

### `POST /api/aluno/sessoes`

Registra um treino feito. Responde `201` com `{ "id": 503 }`, ou `200` com o mesmo corpo quando o `idCliente` já tinha sido gravado (envio repetido).

```json
{
  "treinoId": 2,
  "series": [
    { "seriePrevistaId": 1012, "carga": 12, "reps": 12, "sobra": 2 }
  ],
  "cardios": [
    { "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6.5, "inclinacao": 3, "nivel": null, "distanciaKm": null }
  ],
  "observacao": "A polia estava ocupada, troquei a ordem.",
  "dor": { "nivel": 3, "locais": ["TORNOZELO"], "outroLocal": "" },
  "data": "2026-12-14",
  "idCliente": "5f0c7a52-1e5b-4b9e-9a8e-1f2d3c4b5a69"
}
```

`data` e `idCliente` são opcionais e existem para o treino finalizado sem internet, que fica guardado no celular e é enviado depois:

- `data`: o dia em que o treino foi feito. Sem ela, vale hoje. Não pode ser no futuro nem de mais de 30 dias atrás.
- `idCliente`: UUID gerado pelo celular. Enviar de novo o mesmo `idCliente` não cria outro treino: devolve o id do que já existe (idempotência). Assim o app pode tentar de novo sem medo quando a resposta se perde no caminho.

Validações (`400` com mensagem):

- pelo menos uma série ou um cardio;
- `carga` de 0 a 1000 e `reps` ≥ 0 em toda série;
- cardio com `minutos`; `velocidadeKmh`, `inclinacao`, `nivel` e `distanciaKm` são opcionais (cada aparelho usa só alguns);
- `dor.nivel` de 0 a 10; `outroLocal` até 60 caracteres; `observacao` até 1000;
- o treino tem que ser da rotina ativa do aluno (`"Treino inválido."`);
- cada `seriePrevistaId` tem que ser desse treino, sem repetir.

`series`, `cardios` e `dor` podem faltar. Com `dor.nivel` 0, `locais` e `outroLocal` são ignorados. Textos em branco são gravados como vazios (`null`).

O backend guarda uma **cópia do previsto** (tipo, faixa, carga, sobra alvo) junto com cada série feita, pra que editar o treino depois não mude o histórico.

**A carga prevista acompanha a do último treino**, pra cima ou pra baixo: a carga feita numa série de trabalho vira a prevista dessa série, e o próximo treino já sugere ela. A professora sugere a carga de partida; depois quem decide é o aluno (ele sobe quando bate o máximo da faixa, e às vezes a sugestão estava alta demais). Ela vê no resumo do treino quando a carga mudou (`mudancasDeCarga`). O aquecimento acompanha também (pra ele saber com quanto aqueceu da última vez); o aviso de carga mudada pra professora, as estatísticas e o "pode subir a carga" só olham as séries de trabalho. Série que a professora deixou sem carga passa a acompanhar quando o aluno registra uma carga maior que zero; com 0 (peso do corpo), continua sem carga. Na tela do treino, um aquecimento ainda sem carga sugere metade da carga de trabalho ("~25").

Vale o último treino por data (no mesmo dia, o registrado por último): um treino feito sem internet e enviado dias depois não muda a carga se já existe um treino mais novo com a mesma série.

Como um erro de digitação (120 no lugar de 12, ou 4 no lugar de 40) mudaria a carga prevista, a tela do treino pede confirmação antes de enviar quando a carga fica 50% acima ou abaixo da prevista (e com pelo menos 5 kg de diferença). Baixar 10% num dia ruim não pergunta nada. Se o erro passar mesmo assim, o aluno corrige no histórico (`PUT /api/aluno/sessoes/{id}`), e a carga prevista é corrigida junto.

### `GET /api/aluno/sessoes?pagina=0`

O histórico do aluno logado: os treinos feitos, do mais novo pro mais antigo, 20 por página. `pagina` começa em 0 e é opcional; negativa responde `400`.

```json
{
  "sessoes": [
    { "id": 503, "data": "2026-12-14", "letra": "B", "treino": "Treino B: peito e tríceps",
      "exercicios": 3, "series": 10, "minutosDeCardio": 15, "dor": 2 }
  ],
  "pagina": 0,
  "temMais": true
}
```

- `temMais`: existe a próxima página (a tela mostra "Ver mais"). O backend usa `Slice`, que busca um item a mais em vez de contar o total: não precisa saber quantas páginas existem, só se existe a próxima.
- `dor`: `null` quando o aluno não informou.

### `GET /api/aluno/sessoes/{id}`

Um treino do histórico, completo, com o que ficou sem marcar. `404` se não existir ou for de outro aluno (a resposta é a mesma, pra não revelar que o id existe).

```json
{
  "id": 503, "data": "2026-12-14", "registradaEm": "2026-12-14T21:40:12Z",
  "letra": "B", "treino": "Treino B: peito e tríceps",
  "observacao": "A polia estava ocupada.",
  "dor": { "nivel": 2, "locais": ["TORNOZELO"], "outroLocal": null },
  "exercicios": [
    {
      "nome": "Supino reto com barra", "cargaPorHalter": false,
      "series": [
        { "id": 9001, "ordem": 3, "tipo": "TRABALHO", "previstoRepsMin": 8, "previstoRepsMax": 10,
          "previstoCarga": 40, "previstoSobraAlvo": 2, "carga": 42, "reps": 10, "sobra": 1 }
      ],
      "naoFeitas": [
        { "seriePrevistaId": 14, "ordem": 4, "tipo": "TRABALHO", "previstoRepsMin": 8, "previstoRepsMax": 10,
          "previstoCarga": 42, "previstoSobraAlvo": 2 }
      ]
    }
  ],
  "cardios": [
    { "tipo": "ESTEIRA", "minutos": 15, "velocidadeKmh": 6, "inclinacao": 2, "nivel": null, "distanciaKm": null }
  ],
  "cardiosPrevistos": [
    { "momento": "DEPOIS", "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6, "inclinacao": null, "nivel": null,
      "distanciaKm": null, "observacao": null }
  ]
}
```

- O `id` de cada série é o da série **feita** (o que a correção manda de volta). Os campos `previsto*` são a cópia do que valia naquele dia.
- `naoFeitas`: as séries do treino que não estão neste registro (o aluno finalizou antes de marcar, ou pulou). Um exercício pulado inteiro vem no fim, com `series` vazia. Como elas não foram feitas, não houve cópia no dia: o previsto é o do treino agora.
- `cardiosPrevistos`: o cardio que a professora montou no treino. A tela usa pra acrescentar o cardio que ficou sem marcar já com os valores dela.

### `PUT /api/aluno/sessoes/{id}`

Corrige um treino do histórico. Responde `204`. Manda o treino inteiro, como deve ficar:

```json
{
  "series": [ { "id": 9001, "carga": 40, "reps": 10, "sobra": 1 } ],
  "novas": [ { "seriePrevistaId": 14, "carga": 40, "reps": 9, "sobra": 1 } ],
  "cardios": [ { "tipo": "ESTEIRA", "minutos": 10, "velocidadeKmh": null, "inclinacao": null, "nivel": null, "distanciaKm": null } ],
  "observacao": "A polia estava ocupada.",
  "dor": { "nivel": 0, "locais": [], "outroLocal": "" }
}
```

- Série que **não vier** sai do treino.
- `novas`: séries que o aluno fez e não marcou (por exemplo, finalizou o treino antes da hora). Só entram séries de `naoFeitas`: do treino e que ainda não estão nele. Não dá pra inventar série fora do treino, porque cada série feita aponta pra uma série prevista, e quem prevê é a professora. Uma série tirada nesta correção volta pra `naoFeitas` e pode ser acrescentada de novo em outra.
- `cardios` substitui a lista inteira: pode tirar, mudar ou acrescentar cardio.
- `dor` ausente (`null`) mantém a dor que estava.
- **Carga:** se este é o último treino com a série, a carga prevista (que veio dele) passa a ser a carga corrigida, ou a da série acrescentada. Num treino antigo, a carga prevista não muda: ela veio de um treino mais novo. E se a professora mudou a carga depois do treino, fica a dela: quem decidiu por último vale.

Validações (`400`): as mesmas de carga, repetições, cardio, dor e observação do registro; pelo menos uma série ou um cardio (pra apagar tudo, exclua); cada `id` tem que ser uma série deste treino, sem repetir; cada `seriePrevistaId` de `novas` tem que estar em `naoFeitas`, sem repetir. Se uma regra falha, nada muda. `404` se o treino não for do aluno.

### `DELETE /api/aluno/sessoes/{id}`

Exclui um treino do histórico, com as séries, o cardio e a dor. Responde `204`; `404` se não for do aluno. Se ele é o último treino com a série, a carga prevista volta pra que valia antes dele (a do treino anterior ou a da professora); se não, ela não muda.

### `GET /api/aluno/medidas`

Peso e medidas do aluno logado (a professora vê e registra as mesmas, em `/api/professor/alunos/{id}/medidas`), da mais nova pra mais antiga. Sem paginação: pesando toda semana são umas 50 por ano, e o gráfico usa todas. O que não foi medido vem `null`.

```json
[
  { "data": "2026-12-14", "pesoKg": 79.2, "gorduraPercentual": 18.5, "cinturaCm": 85, "abdomenCm": 89,
    "quadrilCm": null, "peitoCm": null, "bracoCm": 36, "coxaCm": null, "panturrilhaCm": null }
]
```

### `PUT /api/aluno/medidas/{data}`

Registra a medida do dia (`data` no formato `2026-12-14`). Uma por dia: se o dia já tem medida, substitui inteira (campo que não vier fica `null`). Responde `201` quando cria e `200` quando substitui, com a medida gravada no corpo.

É `PUT`, e não `POST`, porque o endereço identifica a medida (o aluno e o dia) e repetir o pedido dá o mesmo resultado.

```json
{ "pesoKg": 79.2, "gorduraPercentual": 18.5, "cinturaCm": 85 }
```

Validações (`400`): pelo menos um valor; peso de 20 a 400 kg; gordura de 1% a 75%; circunferências de 10 a 250 cm; a data não pode ser no futuro; data fora do formato. As faixas são largas de propósito: servem pra pegar erro de digitação (78 virou 780).

### `DELETE /api/aluno/medidas/{data}`

Exclui a medida do dia. `204`; `404` se não existir.

### `GET /api/aluno/corridas`

Tudo da página de corrida: o plano ativo (ou `null`), o resumo por semana, os alertas de dor e as corridas feitas, da mais nova pra mais antiga. `hoje` é a data no fuso de São Paulo. Pace sempre em segundos por km (`357` = 5:57/km) e tempo em segundos.

```json
{
  "aluno": { "id": 1, "nome": "Gabriel" },
  "hoje": "2026-12-18",
  "plano": {
    "id": 3, "nome": "Volta aos 10 km", "objetivo": "Correr 10 km sem dor",
    "dataInicio": "2026-11-30", "dataFim": "2027-01-24", "totalSemanas": 8, "semanaAtual": 3,
    "semanas": [
      { "numero": 3, "inicio": "2026-12-14", "fim": "2026-12-20", "corridas": [
        { "id": 21, "diaSemana": "THURSDAY", "data": "2026-12-17", "tipo": "LEVE", "duracaoMin": 30,
          "distanciaKm": null, "paceDeSeg": 375, "paceAteSeg": 420, "descricao": "No fim, 4 a 6 educativos",
          "feita": { "id": 40, "data": "2026-12-17", "distanciaKm": 4.9, "duracaoSeg": 1830, "paceSeg": 373 } },
        { "id": 22, "diaSemana": null, "data": null, "tipo": "LONGO", "duracaoMin": null, "distanciaKm": 5.5,
          "paceDeSeg": null, "paceAteSeg": null, "descricao": null, "feita": null }
      ] }
    ]
  },
  "semanas": [
    { "inicio": "2026-12-14", "corridas": 1, "km": 4.9, "duracaoSeg": 1830, "paceLeveSeg": 373,
      "maiorDistanciaKm": 4.9, "variacaoPercentual": -56, "dorMaxima": 4 }
  ],
  "alertas": [
    { "tipo": "DOR_ALTA", "corridaId": 40,
      "mensagem": "Dor 4/10 (tornozelo) na corrida de 15/12. Acima de 3, a regra da dor é voltar ao volume da semana anterior." }
  ],
  "corridas": [
    { "id": 40, "data": "2026-12-15", "tipo": "LEVE", "local": "RUA", "distanciaKm": 4.9, "duracaoSeg": 1830,
      "paceSeg": 373, "esforco": 5, "dorNivel": 4, "dorLocais": ["TORNOZELO"], "dorOutroLocal": null,
      "dorDiaSeguinte": null, "observacao": null,
      "prevista": { "id": 21, "semana": 3, "tipo": "LEVE", "duracaoMin": 30, "distanciaKm": null,
                    "paceDeSeg": 375, "paceAteSeg": 420, "descricao": "No fim, 4 a 6 educativos" } }
  ]
}
```

- `plano.semanaAtual`: a semana do plano em que cai hoje. Pode ser `0` ou menos (o plano ainda não começou) ou passar de `totalSemanas` (já acabou). A semana 1 começa na segunda-feira de `dataInicio`.
- `diaSemana` de uma corrida prevista: o dia que a professora marcou (`MONDAY` a `SUNDAY`, como o `java.time.DayOfWeek`), e `data` é esse dia naquela semana do plano. Os dois vêm `null` quando ela não marcou dia. Na semana, as corridas vêm na ordem dos dias, e as sem dia no fim.
- `semanas`: semanas do calendário (segunda a domingo), da mais antiga pra mais nova, da primeira corrida até a atual (no máximo 12), com as semanas paradas zeradas. `paceLeveSeg` usa só as corridas `LEVE`; `variacaoPercentual` compara os km com a semana anterior (`null` se ela não teve corrida); `dorMaxima` junta a dor durante e a do dia seguinte.
- `alertas`: a regra da dor, olhando a corrida mais recente com dor informada nos últimos 14 dias. `DOR_ALTA`: dor acima de 3. `DOR_DIA_SEGUINTE`: no dia seguinte, acima de 3 ou pior que durante. `DOR_SUBINDO`: a dor máxima subiu duas semanas seguidas. Não tem alerta de volume (a regra dos 10%): a progressão é do plano da professora.
- `prevista` de uma corrida: o que o plano pedia. `null` numa corrida avulsa ou se a professora tirou essa corrida do plano.

### `GET /api/aluno/corridas/hoje`

As corridas do plano ativo marcadas pra hoje, feitas ou não: é o aviso "Hoje tem corrida" do início do aluno.

```json
{
  "data": "2026-12-17",
  "corridas": [
    { "id": 21, "diaSemana": "THURSDAY", "data": "2026-12-17", "tipo": "LEVE", "duracaoMin": 30, "distanciaKm": null,
      "paceDeSeg": null, "paceAteSeg": null, "descricao": "Depois do treino de tornozelo.", "feita": null }
  ]
}
```

- Cada corrida tem o formato das corridas de `plano.semanas` acima. `feita` vem preenchida depois que o aluno registra.
- Só entram as corridas com dia marcado: a sem dia o aluno faz quando quiser, então não é "de hoje". Sem plano ativo ou fora das semanas dele, `corridas` vem vazia.
- `data` é o dia a que a resposta se refere. Sem internet, a tela pode receber uma resposta guardada de outro dia: confere `data` antes de mostrar o aviso.

### `POST /api/aluno/corridas`

Registra uma corrida. `201` com a corrida (como na lista acima).

```json
{ "previstaId": 22, "data": "2026-12-18", "tipo": "LONGO", "local": "RUA", "distanciaKm": 5.6, "duracaoSeg": 2190,
  "esforco": 4, "dorNivel": 1, "dorLocais": ["TORNOZELO"], "dorOutroLocal": null, "dorDiaSeguinte": null,
  "observacao": "Percurso do parque" }
```

- `previstaId` é opcional: com ele, a corrida cumpre essa corrida do plano.
- Obrigatórios: `data`, `tipo`, `local`, `distanciaKm`, `duracaoSeg`. O resto é opcional.

Validações (`400`):
- a data não pode ser no futuro;
- distância de 0,1 a 100 km;
- tempo de 1 minuto a 10 horas;
- o pace (tempo ÷ distância) tem que ficar entre 2:30 e 20:00 por km, senão é erro de digitação;
- esforço de 1 a 10; dor e dor do dia seguinte de 0 a 10;
- a `previstaId` tem que estar no plano ativo do aluno e ainda não ter sido registrada.

### `PUT /api/aluno/corridas/{id}`

Corrige uma corrida: o mesmo corpo do `POST`, e vale o que veio, inteiro. É aqui que o aluno informa a dor do dia seguinte. Manter a mesma `previstaId` sempre vale, mesmo que o plano já tenha sido encerrado. `200`; `404` se a corrida não for dele.

### `DELETE /api/aluno/corridas/{id}`

Exclui a corrida. Se ela cumpria uma corrida do plano, essa volta a aparecer como não feita. `204`; `404` se não for dele.

### `POST /api/aluno/descanso`

Começou um descanso: o backend manda uma notificação para os aparelhos inscritos do aluno daqui a `segundos`. Responde `204`. Cada aluno tem no máximo um aviso pendente: um novo substitui o anterior.

```json
{ "segundos": 90, "proximo": "série 2 de Supino reto com barra", "treinoId": 2 }
```

- `segundos` de 1 a 900; `proximo` obrigatório, até 120 caracteres. A notificação diz "Descanso acabou" e "Hora da {proximo}.".
- `treinoId` é opcional: tocar na notificação abre esse treino.
- O aviso fica só na memória do servidor: se o app reiniciar durante o descanso, ele se perde.

### `DELETE /api/aluno/descanso`

Cancela o aviso pendente (o aluno desmarcou a série ou finalizou o treino). Responde `204`.

### `GET /api/aluno/estatisticas?periodo=MESES_3`

As estatísticas de evolução do aluno logado no período (contado até hoje). `periodo` é opcional (padrão `MESES_3`); valor inválido responde `400`. O período começa no primeiro treino do aluno quando ele é mais novo que o início do filtro (quem começou há duas semanas não tem "3 meses" de média), e `TUDO` começa sempre no primeiro treino.

```json
{
  "aluno": { "id": 1, "nome": "Gabriel" },
  "periodo": "MESES_3",
  "inicio": "2026-10-19",
  "fim": "2026-12-14",
  "frequencia": {
    "metaSemanal": 3,
    "treinos": 8,
    "mediaPorSemana": 1,
    "semanas": [{ "inicio": "2026-10-19", "treinos": 1 }, { "inicio": "2026-12-07", "treinos": 2 }],
    "dias": [{ "data": "2026-10-19", "treinos": [{ "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps" }] }]
  },
  "exercicios": [
    {
      "id": 1004,
      "nome": "Supino reto com barra",
      "cargaPorHalter": false,
      "porTempo": false,
      "semCarga": false,
      "treino": { "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps" },
      "repsMin": 8,
      "repsMax": 10,
      "situacao": "EVOLUINDO",
      "treinosSemPassar": 1,
      "pontos": [
        { "data": "2026-10-19", "carga": 32, "reps": 10, "series": [{ "carga": 32, "reps": 10, "sobra": 2 }, { "carga": 32, "reps": 10, "sobra": null }] }
      ],
      "recorde": { "data": "2026-12-07", "carga": 40, "reps": 10 },
      "variacao": 8
    }
  ],
  "atencao": {
    "estagnados": [{ "exercicioId": 1007, "exercicio": "Crucifixo com halteres", "cargaPorHalter": true, "porTempo": false, "semCarga": false, "treinos": 7, "carga": 12, "reps": 10 }],
    "abaixoDaFaixa": [{ "exercicioId": 1012, "exercicio": "Tríceps na polia com corda", "vezes": 6, "treinos": 7, "mediaReps": 9.4, "repsMin": 10, "repsMax": 12 }],
    "quedasDeVolume": [{ "exercicioId": 1010, "exercicio": "Supino inclinado com halteres", "porTempo": false, "antes": "2026-12-07", "depois": "2026-12-14", "repsAntes": 39, "repsDepois": 35, "percentual": 10 }],
    "dores": [{ "data": "2026-11-09", "treinoLetra": "B", "treinoNome": "Treino B: peito e tríceps", "nivel": 4, "locais": ["TORNOZELO"], "outroLocal": null }]
  },
  "cardio": { "vezes": 7, "minutos": 75, "porTipo": [{ "tipo": "ESTEIRA", "vezes": 7, "minutos": 75, "km": 8.1 }] }
}
```

- Só as **séries de trabalho** entram nas contas; o aquecimento fica de fora.
- `sobra` de uma série: quantas repetições ainda dava pra fazer (`null` se o aluno não informou).
- `atencao.quedasDeVolume`: o último treino do exercício rendeu pelo menos 10% menos que o anterior (carga × repetições; sem carga, só as repetições), com o mesmo número de séries e sem melhorar a melhor série.
- `cardio.porTipo[].km`: soma da distância, ou velocidade × tempo quando só a velocidade foi informada. `null` se nenhum cardio desse tipo tem um dos dois.
- `frequencia.semanas`: cada semana do período, de segunda a domingo (`inicio` é a segunda). `mediaPorSemana` = treinos ÷ (dias do período ÷ 7). `metaSemanal` é a da rotina ativa (`null` sem rotina).
- `frequencia.dias`: os dias com treino, do mais antigo para o mais novo, com o treino da rotina de cada um (a tela monta o calendário com eles).
- `exercicios`: os feitos no período, na ordem da rotina (rotina mais nova primeiro, depois a ordem dos treinos e dos exercícios dentro deles). Cada ponto é um treino: a melhor série de trabalho (mais carga; empatou, mais repetições) e todas as séries de trabalho do dia. `recorde` é a melhor série **de todos os tempos**, não só do período. `variacao` é o último treino menos o primeiro do período (`null` com um treino só).
- `treino`: o treino da rotina em que o exercício foi feito por último (a tela agrupa por ele). `repsMin` e `repsMax`: a faixa prevista na última vez.
- `situacao`: olha a melhor série de cada treino de todos os tempos. Passar dela é ter mais carga ou, com a mesma carga, mais repetições (na dupla progressão as repetições sobem antes da carga). `NOVO`: feito uma vez só. `SEM_PROGRESSO`: 4 treinos ou mais seguidos sem passar da melhor série. `EVOLUINDO`: passou dela em algum treino do período. `MANTENDO`: o resto. `treinosSemPassar` conta os treinos desde a última vez que passou, contando aquele (1 = o último treino foi o recorde).
- `semCarga`: exercício sempre feito com carga 0 (prancha, abdominal…). Aí `variacao` e o gráfico são em repetições.
- `estagnados`: os exercícios `SEM_PROGRESSO`, com a melhor série em que pararam (`carga` × `reps`; só `reps` se sem carga). Baixar a carga e voltar ao mesmo peso não conta como passar.
- `exercicioId` (em `estagnados` e `abaixoDaFaixa`): o exercício, para abrir a evolução dele (rota abaixo).
- `abaixoDaFaixa`: exercícios em que, em pelo menos metade dos treinos do período (e no mínimo 2), a média de repetições das séries de trabalho ficou abaixo do mínimo previsto.
- `dores`: treinos do período com dor de nível 1 ou mais, do mais novo para o mais antigo.

### `GET /api/aluno/estatisticas/exercicios/{exercicioId}?periodo=MESES_3`

A evolução de um exercício só, no período: o mesmo item de `exercicios` acima, com as mesmas regras. O backend calcula as estatísticas inteiras e pega o exercício pedido, pra lista e tela do exercício nunca discordarem.

```json
{
  "aluno": { "id": 1, "nome": "Gabriel" },
  "periodo": "MESES_3",
  "inicio": "2026-10-19",
  "fim": "2026-12-14",
  "exercicio": { "id": 1004, "nome": "Supino reto com barra", "situacao": "EVOLUINDO", "pontos": [], "...": "igual a um item de exercicios" }
}
```

Exercício que não foi feito no período (ou que não existe) responde `404` com `"Esse exercício não foi feito no período."`.

### `GET /api/aluno/estatisticas/pdf?periodo=MESES_3`

As mesmas estatísticas em PDF (tabelas e texto, sem gráficos), com o histórico de todas as séries de trabalho de cada exercício, as corridas e o peso. Corrida e peso usam o período escolhido inteiro, mesmo antes do primeiro treino de musculação. Responde `application/pdf` com `Content-Disposition: attachment; filename="aryfit-evolucao-AAAA-MM-DD.pdf"` e `Cache-Control: no-store`.

## Notificações

Web Push com chaves VAPID. No iPhone só funciona com o app instalado na tela de início (iOS 16.4+).

### `GET /api/notificacoes/chave`

`{ "chavePublica": "BP4z..." }`: a chave pública VAPID (Base64 URL), que o navegador usa em `pushManager.subscribe()`.

### `POST /api/notificacoes/inscricoes`

Guarda a inscrição do aparelho, no formato de `subscription.toJSON()`. Responde `204`. Se o aparelho já estava inscrito, atualiza as chaves e o dono.

```json
{ "endpoint": "https://web.push.apple.com/...", "keys": { "p256dh": "BCVx...", "auth": "BTBZ..." } }
```

Só aceita `https` dos serviços de notificação conhecidos (Apple, Google, Mozilla, Microsoft): `400` "Endereço de notificação inválido." para qualquer outro endereço. Inscrições que o serviço responder com `404` ou `410` são apagadas.

## Professora

Todas as rotas exigem o perfil `PROFESSOR` e só enxergam os alunos vinculados à professora logada: aluno, rotina ou treino de outra professora responde `404`, como se não existisse.

Formato do resumo de um treino feito (`ResumoSessao`), usado no início e na ficha:

```json
{
  "id": 503,
  "aluno": { "id": 1, "nome": "Gabriel" },
  "letra": "B",
  "treino": "Treino B: peito e tríceps",
  "data": "2026-12-10",
  "registradaEm": "2026-12-10T21:30:00Z",
  "observacao": "A polia estava ocupada.",
  "dor": { "nivel": 3, "locais": ["TORNOZELO"], "outroLocal": null },
  "cardios": [{ "tipo": "ESTEIRA", "minutos": 20, "velocidadeKmh": 6.5, "inclinacao": 3, "nivel": null, "distanciaKm": null }],
  "mudancasDeCarga": [{ "exercicio": "Supino reto com barra", "cargaPorHalter": false, "de": 40, "para": 42.5 }]
}
```

- `dor` é `null` quando o aluno não respondeu.
- `mudancasDeCarga`: exercícios em que o aluno usou uma carga diferente da prevista naquele dia (só séries de trabalho com carga). `de` é a maior carga prevista e `para` a maior carga feita: `para` maior, subiu; menor, baixou.
- O aviso de que o aluno *pode* subir a carga não aparece aqui: é só dele (`ultimaExecucao.podeSubirCarga`).

### `GET /api/professor/inicio`

```json
{ "totalAlunos": 1, "ultimosTreinos": [ /* ResumoSessao, os 10 mais recentes */ ] }
```

### `GET /api/professor/alunos`

```json
[{ "id": 1, "nome": "Gabriel", "rotina": "Rotina de dezembro", "ultimoTreino": "2026-12-10" }]
```

`rotina` é o nome da rotina ativa e `ultimoTreino` a data da última sessão; os dois podem ser `null`.

### `GET /api/professor/alunos/{id}`

A ficha do aluno.

```json
{
  "id": 1,
  "nome": "Gabriel",
  "anotacoes": "Torceu o tornozelo em outubro.",
  "rotina": {
    "id": 10, "nome": "Rotina de dezembro", "objetivo": "HIPERTROFIA", "dificuldade": "INICIANTE",
    "tipoDivisao": "SEQUENCIA", "metaSemanal": 3, "letras": ["A", "B", "C"],
    "proximoTreino": { "letra": "C", "nome": "Treino C: costas e bíceps" }
  },
  "semana": { "meta": 3, "feitos": 2, "dias": [ /* igual ao início do aluno */ ] },
  "ultimoTreino": { /* ResumoSessao */ }
}
```

Sem rotina ativa, `rotina` e `semana` vêm `null`. `proximoTreino` é `null` se a rotina ainda não tem treinos.

### `GET /api/professor/alunos/{id}/estatisticas?periodo=MESES_3`

### `GET /api/professor/alunos/{id}/estatisticas/exercicios/{exercicioId}?periodo=MESES_3`

### `GET /api/professor/alunos/{id}/estatisticas/pdf?periodo=MESES_3`

As mesmas estatísticas (a evolução de um exercício e o PDF também) de `/api/aluno/estatisticas`, de um aluno da professora. Aluno de outra professora: `404`.

### `GET /api/professor/alunos/{id}/medidas`

### `PUT /api/professor/alunos/{id}/medidas/{data}`

### `DELETE /api/professor/alunos/{id}/medidas/{data}`

O peso e as medidas de um aluno da professora: as mesmas medições, respostas e validações de `/api/aluno/medidas`. A professora registra a avaliação física e o aluno vê na tela dele; o aluno se pesa e ela vê na ficha. Continua uma por dia: quem salvar por último num dia substitui o que estava. Aluno de outra professora: `404`.

### `GET /api/professor/alunos/{id}/corridas`

A página de corrida do aluno, a mesma resposta de `GET /api/aluno/corridas`. A professora vê; quem registra corrida é o aluno. Aluno de outra professora: `404`.

### `PUT /api/professor/alunos/{id}/plano-corrida`

Cria o plano de corrida do aluno (`201`) ou edita o plano ativo (`200`). Responde o plano, no formato de `plano` acima. O aluno tem um plano ativo só, por isso o endereço não tem id do plano.

```json
{
  "nome": "Volta aos 10 km", "objetivo": "Correr 10 km sem dor", "dataInicio": "2026-12-21",
  "semanas": [
    { "corridas": [ { "id": 21, "diaSemana": "THURSDAY", "tipo": "LEVE", "duracaoMin": 30, "paceDeSeg": 375, "paceAteSeg": 420, "descricao": null } ] },
    { "corridas": [] },
    { "corridas": [ { "diaSemana": "SUNDAY", "tipo": "LONGO", "distanciaKm": 6 } ] }
  ]
}
```

- A posição na lista é o número da semana. Semana sem corrida vale (descanso).
- `dataInicio` pode ser qualquer dia: o plano começa na segunda-feira daquela semana.
- Corrida com `id` é uma que já existia e continua com o mesmo id: assim o "feita" do aluno não se perde. Sem `id`, é nova. Corrida que não veio sai do plano; a corrida feita que apontava pra ela continua no histórico, sem a ligação.
- `diaSemana` é opcional (`MONDAY` a `SUNDAY`; sem ele, o aluno escolhe o dia). Dentro da semana, as corridas são gravadas na ordem dos dias, seja qual for a ordem da lista; as sem dia vão pro fim, na ordem em que vieram. Dia que não existe responde `400`.

Validações (`400`): nome; data de início; de 1 a 52 semanas e pelo menos uma corrida no plano; até 7 corridas por semana; em cada corrida, o tipo e pelo menos um entre tempo (1 a 600 min), distância (0,1 a 100 km) e descrição; pace de 2:30 a 20:00 por km, com `paceDeSeg` (o mais rápido) menor ou igual a `paceAteSeg`.

### `DELETE /api/professor/alunos/{id}/plano-corrida`

Encerra o plano ativo: ele sai da tela do aluno, mas não é apagado (as corridas feitas continuam ligadas a ele). Depois disso, um `PUT` cria um plano novo. `204`; `404` se o aluno não tiver plano ativo.

### `PUT /api/professor/alunos/{id}/anotacoes`

`{ "anotacoes": "texto" }`, até 2000 caracteres. Responde `204`. Só a professora vê.

### `POST /api/professor/alunos/{id}/rotinas`

Cria uma rotina **ativa**. A rotina ativa anterior do aluno é desativada (o histórico continua). Responde `201` com `{ "id": 11 }`.

```json
{
  "nome": "Rotina de janeiro",
  "objetivo": "HIPERTROFIA",
  "dificuldade": "INICIANTE",
  "tipoDivisao": "SEQUENCIA",
  "treinosPorSemana": 3,
  "orientacoes": "Descanse de 60 a 90 segundos."
}
```

- `nome`, `objetivo`, `dificuldade` e `tipoDivisao` são obrigatórios.
- `treinosPorSemana` (1 a 7) é obrigatório em `SEQUENCIA`. Em `DIA_DA_SEMANA` a meta da semana é o número de dias com treino.

### `GET /api/professor/rotinas/{id}`

Funciona também para rotinas antigas (`ativa: false`), que ficam para o histórico.

```json
{
  "id": 10, "nome": "Rotina de dezembro", "objetivo": "HIPERTROFIA", "dificuldade": "INICIANTE",
  "tipoDivisao": "SEQUENCIA", "treinosPorSemana": 3, "metaSemanal": 3,
  "orientacoes": "Descanse de 60 a 90 segundos.", "ativa": true, "dataInicio": "2026-12-01",
  "aluno": { "id": 1, "nome": "Gabriel" },
  "treinos": [
    { "id": 1, "letra": "A", "nome": "Treino A: pernas", "diaSemana": null,
      "totalExercicios": 5, "totalSeries": 13, "ultimaData": "2026-12-10", "proximo": false }
  ]
}
```

`diaSemana` usa os nomes do `java.time.DayOfWeek` (`MONDAY` … `SUNDAY`) e só vem preenchido em `DIA_DA_SEMANA`. `proximo` é sempre `false` numa rotina inativa.

### `PUT /api/professor/rotinas/{id}`

Mesmo corpo da criação. Responde `204`. A divisão não muda depois de criada: mandar outro `tipoDivisao` responde `400` ("Pra trocar, crie uma rotina nova").

### `POST /api/professor/rotinas/{id}/treinos`

Adiciona um treino. A letra é a seguinte à maior que a rotina já tem (no máximo 26 treinos, até o Z). Responde `201` com `{ "id": 4 }`.

```json
{
  "nome": "Treino D: ombros",
  "diaSemana": null,
  "exercicios": [
    {
      "exercicioId": 31,
      "descansoSegundos": 60,
      "observacao": "Sobe devagar",
      "series": [
        { "tipo": "AQUECIMENTO", "repsMin": 12, "repsMax": 15, "carga": 4, "sobraAlvo": null },
        { "tipo": "TRABALHO", "repsMin": 10, "repsMax": 12, "carga": 8, "sobraAlvo": 2 }
      ]
    }
  ],
  "cardios": [
    { "momento": "ANTES", "tipo": "ESTEIRA", "minutos": 10, "velocidadeKmh": 6.5, "inclinacao": 3, "observacao": null },
    { "momento": "DEPOIS", "tipo": "ESCADA", "minutos": 15, "nivel": 8, "observacao": "Ritmo constante" }
  ]
}
```

Validações (`400` com mensagem):

- `nome` obrigatório; de 1 a 30 exercícios, cada um do catálogo e com 1 a 20 séries;
- `cardios` é opcional, até 10. Cada um com `momento`, `tipo` e `minutos` (1 a 300). Os outros campos são opcionais e dependem do aparelho: esteira usa `velocidadeKmh` (até 30) e `inclinacao` (0 a 30%); escada, bicicleta, elíptico e remo usam `nivel` (1 a 50); corrida na rua usa `distanciaKm` (até 100). `observacao` até 300 caracteres;
- `repsMin` e `repsMax` de 1 a 100, com mínimo ≤ máximo; `carga` de 0 a 1000 (ou `null`, sem carga); `sobraAlvo` de 0 a 10 (opcional); `descansoSegundos` de 0 a 600;
- em `DIA_DA_SEMANA`, `diaSemana` é obrigatório e não pode repetir o dia de outro treino da rotina. Em `SEQUENCIA` ele é ignorado.

A ordem dos exercícios e das séries é a ordem da lista.

### `GET /api/professor/treinos/{id}`

O treino para editar, com os dias já usados pelos outros treinos da rotina.

```json
{
  "id": 2, "letra": "B", "nome": "Treino B: peito e tríceps", "diaSemana": null,
  "rotina": {
    "id": 10, "nome": "Rotina de dezembro", "tipoDivisao": "SEQUENCIA",
    "aluno": { "id": 1, "nome": "Gabriel" }, "diasOcupados": []
  },
  "exercicios": [
    {
      "id": 1007,
      "exercicio": { "id": 1, "nome": "Supino reto com barra", "grupoMuscular": "Peito", "cargaPorHalter": false },
      "descansoSegundos": 90,
      "observacao": "Se bater 10 em todas, sobe 2 kg",
      "series": [{ "id": 1008, "tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 40, "sobraAlvo": 2 }]
    }
  ],
  "cardios": [{ "momento": "DEPOIS", "tipo": "ESCADA", "minutos": 15, "velocidadeKmh": null, "inclinacao": null,
                "nivel": 8, "distanciaKm": null, "observacao": "Ritmo constante" }]
}
```

### `PUT /api/professor/treinos/{id}`

Mesmo corpo do `POST`, com um campo a mais: o `id` de cada exercício e de cada série que já existem (os que o `GET` devolve). Responde `204`.

```json
{
  "nome": "Treino B: peito e tríceps",
  "exercicios": [
    {
      "id": 1007, "exercicioId": 1, "descansoSegundos": 90, "observacao": null,
      "series": [
        { "id": 1008, "tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 42, "sobraAlvo": 2 },
        { "id": null, "tipo": "TRABALHO", "repsMin": 8, "repsMax": 10, "carga": 42, "sobraAlvo": 2 }
      ]
    }
  ]
}
```

Os exercícios e as séries passam a ser exatamente os da lista, na ordem da lista:

- com `id` de um que já existe neste treino: é **atualizado no lugar e mantém o id**;
- sem `id` (ou com um `id` que não é deste treino): entra como novo;
- o que não veio na lista sai do treino. O cardio é sempre trocado pelo que veio.

Um exercício só mantém o id se continuar apontando para o mesmo `exercicioId`: trocar o exercício do catálogo cria um novo, com séries novas.

Manter os ids é o que deixa o aluno finalizar um treino que começou antes da edição: o rascunho no celular e o treino guardado sem internet apontam para o id de cada série. Só uma série que a professora tirou do treino deixa de ser aceita. O histórico do aluno não muda, porque cada série feita guarda uma cópia do que estava previsto.

### `DELETE /api/professor/treinos/{id}`

Responde `204`. Um treino que o aluno já fez faz parte do histórico e não pode ser removido (`400`): edite em vez de remover.

### `GET /api/professor/exercicios`

O catálogo, ordenado por grupo muscular e nome. Ele é compartilhado: o que a professora cria fica disponível em todos os treinos.

```json
[{ "id": 1, "nome": "Supino reto com barra", "grupoMuscular": "Peito", "cargaPorHalter": false, "porTempo": false }]
```

`cargaPorHalter`: a carga é anotada por halter (o aluno vê "Kg/halter").

`porTempo`: o exercício é medido em tempo (prancha, equilíbrio). As séries guardam **segundos** nos campos de repetições: `repsMin`/`repsMax` da série prevista e `reps` da série feita. A faixa vai até 600 s (nos outros exercícios, as repetições vão até 100) e não tem `sobraAlvo`. A evolução e o "pode subir" funcionam igual: mais segundos é evoluir. O campo aparece também na execução do treino, no histórico e nas estatísticas.

### `POST /api/professor/exercicios`

`{ "nome": "Elevação pélvica unilateral", "grupoMuscular": "Glúteos", "cargaPorHalter": false, "porTempo": false }`. Responde `201` com o exercício criado. Nome repetido (sem diferenciar maiúsculas) responde `400`. `cargaPorHalter` e `porTempo` são opcionais (ausentes, `false`).

### `PUT /api/professor/exercicios/{id}`

Corrige um exercício do catálogo, com o mesmo corpo do `POST`. Responde `200` com o exercício. A mudança vale para todos os treinos com ele, inclusive os já registrados: marcar `porTempo` faz os números já anotados aparecerem como segundos. Nome de outro exercício responde `400`; exercício que não existe, `404`.
