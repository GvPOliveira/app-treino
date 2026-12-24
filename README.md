# AryFit

App web de treino para professor e aluno: a professora monta rotinas e treinos, e o aluno registra cargas e repetições para ela acompanhar.

**Ver as telas:** https://gvpoliveira.github.io/app-treino/ (modo demonstração, com dados de exemplo: entre com o usuário `professora` pra ver as telas dela; qualquer outro usuário entra como aluno)

## Status

- **Aluno e professora:** todas as telas funcionando com o backend real (e com o mock no GitHub Pages).
- **Backend:** Spring Boot + PostgreSQL, com login, contas por configuração e as rotas dos dois perfis. O contrato está em [API.md](API.md).
- **Em uso desde 14/12/2026:** publicado no Render, com o banco no Neon, usado de verdade pela professora e pelo aluno.
- **Qualidade:** os testes rodam no GitHub Actions a cada pull request, e o banco de produção tem backup semanal criptografado (veja [Backup](#backup)).

## Telas

Cada perfil só vê as próprias telas: sem login, qualquer tela manda para o login; com o perfil errado, para o início de quem está logado. Isso só organiza as telas. Quem protege os dados é o backend, que confere o perfil em toda rota da API.

- Entrar (`login.html`) e o endereço principal (`index.html`), que leva ao início do perfil

**Professora** (`docs/professora/`)

- Início: total de alunos e os últimos treinos feitos, com dor relatada e os exercícios em que o aluno subiu ou baixou a carga
- Alunos: lista com busca e data do último treino
- Ficha do aluno: rotina atual, último treino, frequência da semana e anotações (só a professora vê)
- Evolução do aluno: as mesmas telas de "Sua evolução" e da evolução de um exercício, do aluno
- Peso e medidas do aluno: a professora registra a avaliação física e vê o que o aluno registrou, com o mesmo gráfico da tela dele
- Corrida do aluno: a professora monta o plano por semanas (dia, tipo, tempo ou distância, pace e descrição de cada corrida), do zero ou a partir do modelo "volta aos 10 km em 8 semanas" (com os dias sugeridos: quinta leve, sexta a mais puxada, domingo a mais longa), e vê a mesma página de corrida do aluno
- Nova rotina / editar rotina: objetivo, dificuldade, divisão (em sequência ou por dia da semana) e orientações
- Rotina: os treinos, com o próximo do aluno e quando cada um foi feito
- Montar treino: exercícios do catálogo, séries (aquecimento ou trabalho, faixa de repetições, carga e sobra), descanso e observação; dá pra criar exercício novo no catálogo e corrigir um que já existe (nome, grupo, carga por halter, por tempo)
- Exercício por tempo (prancha, equilíbrio): a faixa e o registro são em segundos, e a evolução mostra o tempo

**Aluno** (`docs/aluno/`)

- Início: treino de hoje, a corrida marcada pra hoje ("Hoje tem corrida", com o atalho pra registrar), semana e rotina
- Treino do dia: registro de carga e repetições por série. A carga prevista acompanha a do último treino, no aquecimento também (a professora sugere a de partida, ou deixa em branco se não souber; o aluno decide quando subir; aquecimento sem carga sugere metade da de trabalho); uma carga muito longe da prevista pede confirmação antes de enviar, pra um erro de digitação não mudar o treino. Finalizar com séries ou cardio sem marcar também pede confirmação
- Sua evolução: o resumo (treinos, média por semana, exercícios evoluindo, peso) com os pontos de atenção, o calendário dos dias treinados com a meta da semana, a lista dos exercícios com a situação de cada um (evoluindo, mantendo ou sem progresso) e o relatório em PDF
- Evolução de um exercício: aberta pela lista ou por um ponto de atenção, com o recorde, o gráfico de carga e repetições (com a faixa prevista) e todos os treinos
- Seus treinos: o histórico, com a correção de um treino (carga, repetições, séries, cardio, dor) ou a exclusão. Dá pra completar um treino finalizado antes da hora: as séries que ficaram sem marcar aparecem pra acrescentar, e o cardio previsto já vem preenchido. Corrigir ou excluir o último treino corrige também a carga prevista
- Peso e medidas: peso, gordura e circunferências, com gráfico da evolução de cada uma. A professora vê e registra as mesmas medidas
- Corrida: o plano da semana, com o que já foi feito; o registro de cada corrida com o resumo do relógio ou do Strava (distância e tempo, o pace sai da conta), esforço e dor, inclusive a do dia seguinte; os km por semana, o pace das corridas leves e os alertas da regra da dor

## Estrutura

```
API.md                 contrato entre front e backend
backend/               API REST (Spring Boot, JPA, PostgreSQL)
├── compose.yaml       PostgreSQL local com Docker
├── segredos.exemplo.properties   modelo do arquivo com logins e senhas
└── src/main/java/.../apptreino
    ├── controller/    rotas da API (só recebem e devolvem)
    ├── service/       regras do app
    ├── repository/    consultas ao banco (Spring Data JPA)
    ├── model/         entidades JPA e enums
    ├── dto/           formatos de entrada e saída da API
    ├── security/      login, sessão e CSRF
    ├── usuarios/      cria as contas a partir da configuração
    ├── exception/     erros → { "mensagem": ... }
    └── dev/           dados de exemplo (perfil dev)
docs/                  front (publicado no GitHub Pages)
├── index.html         manda pro início do perfil ou pro login
├── telas.html         mapa com todas as telas (desenvolvimento)
├── login.html
├── aluno/             telas do aluno
├── professora/        telas da professora
├── css/ e img/        estilos e ícones
└── js/
    ├── config.js      liga/desliga o modo de dados de exemplo
    ├── api.js         única porta de saída pro backend
    ├── sessao.js      confere o perfil de cada tela e liga o "Sair"
    ├── ui.js          funções de tela compartilhadas
    ├── pages/         um script por tela
    └── mock/          "backend de mentira" usado no GitHub Pages
```

No GitHub Pages o front usa o mock. Com o backend rodando, o Spring Boot serve as mesmas páginas e a API no mesmo endereço (o build copia `docs/` para dentro do `.jar`).

## Rodar o backend

Precisa de Java 21 e de um PostgreSQL com dois bancos: `app_treino` (o app) e `app_treino_test` (os testes), com usuário e senha `app_treino`.

```bash
cd backend

# 1. Banco: com Docker, o compose.yaml já cria os dois bancos
docker compose up -d

# 2. Contas: copie o modelo e preencha logins e senhas
cp segredos.exemplo.properties segredos.properties

# 3. App com dados de exemplo (perfil dev). No Windows: mvnw.cmd no lugar de ./mvnw
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

No PowerShell, o passo 2 é `copy segredos.exemplo.properties segredos.properties`, e o 3 precisa de aspas: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`.

Sem Docker, com o PostgreSQL instalado no computador, crie os bancos uma vez (no `psql` ou no pgAdmin):

```sql
create user app_treino with password 'app_treino';
create database app_treino owner app_treino;
create database app_treino_test owner app_treino;
```

Abra http://localhost:8080 e entre com uma das contas do `segredos.properties`. As tabelas são criadas sozinhas pelo Flyway na primeira vez que o app sobe.

### Contas

Não existe tela de cadastro: só entram as duas contas configuradas, uma professora e um aluno. Ao subir, o app cria as contas que faltam e atualiza o nome e a senha das que mudaram. A senha é guardada só como hash (BCrypt).

- **No computador:** arquivo `backend/segredos.properties`, copiado do `segredos.exemplo.properties`. Ele está no `.gitignore` e nunca vai para o GitHub.
- **Na nuvem:** variáveis de ambiente com os mesmos nomes em maiúsculas: `APP_USUARIOS_PROFESSORA_LOGIN`, `APP_USUARIOS_PROFESSORA_SENHA`, `APP_USUARIOS_PROFESSORA_NOME` e o mesmo com `ALUNO`. Um segundo aluno, opcional, usa `ALUNO2`; os dois ficam vinculados à professora.

Se faltar a senha de uma conta, ou as duas tiverem o mesmo login, o app não sobe e diz o motivo no log.

### Dados de exemplo

No perfil `dev`, se ainda não existe nenhuma rotina, o app cria para o aluno configurado a mesma rotina e o mesmo histórico do mock. Em produção, não use o perfil `dev` e passe o banco por variáveis de ambiente (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`).

Para começar do zero, apague as tabelas e suba o app de novo: com Docker, `docker compose down -v` e `docker compose up -d`; sem Docker, rode `drop schema public cascade; create schema public;` no banco `app_treino`.

### Testes

```bash
./mvnw test
```

- `RegrasDaRotinaTest` e `SugestaoDeCargaTest`: testes unitários das regras de próximo treino, da semana e de quando subir a carga (sem Spring, sem banco);
- `controller/*Test`: testes de integração que sobem o app e chamam a API com MockMvc, no banco `app_treino_test`, com o relógio parado em 10/12/2026. Cobrem as rotas do aluno e da professora, a separação de perfis e o acesso só aos próprios alunos;
- `CadastroDeUsuariosTest`: criação e atualização das contas a partir da configuração;
- `model/*Test`: regras das entidades sem banco (ex.: a carga prevista que acompanha o último treino).

No GitHub, o workflow `.github/workflows/testes.yml` roda a mesma suíte a cada pull request e a cada push na `main`, com um PostgreSQL de serviço. Como a `main` publica direto em produção no Render, só faça merge com os testes passando.

## Funcionar sem internet

O app instalado no celular abre na hora e funciona sem sinal:

- **Telas:** o service worker (`docs/sw.js`) guarda no celular todos os arquivos das telas. O backend entrega o `sw.js` com a lista de arquivos e uma versão (hash do conteúdo), em `ServiceWorkerController`: quando um deploy muda qualquer arquivo, o celular baixa a versão nova sozinho.
- **Dados:** as respostas da API (GET) ficam guardadas. Sem internet, ou se a rede demorar mais de 4 segundos, a tela mostra a última resposta salva, com o aviso "Sem internet". Os dados salvos são apagados ao entrar e ao sair.
- **Treino finalizado sem internet:** fica numa fila no celular (`docs/js/fila.js`) e é enviado quando a conexão volta. Cada treino leva um `idCliente` (UUID): se o mesmo treino chegar duas vezes, o backend não grava a cópia.

No modo demonstração (GitHub Pages) nada disso liga: lá não existe backend.

## Publicar na nuvem

O `Dockerfile` na raiz gera a imagem: compila o backend (sem os testes, que precisam de banco) e roda o `.jar` com o perfil `prod`. Sugestão de hospedagem grátis: o app no **Render** (Web Service com Docker) e o banco no **Neon** (PostgreSQL).

Variáveis de ambiente do app:

| Variável | Exemplo |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/neondb?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | usuário e senha do banco |
| `APP_USUARIOS_PROFESSORA_NOME` / `_LOGIN` / `_SENHA` | conta da professora |
| `APP_USUARIOS_ALUNO_NOME` / `_LOGIN` / `_SENHA` | conta do aluno |
| `APP_USUARIOS_ALUNO2_NOME` / `_LOGIN` / `_SENHA` | segundo aluno (opcional) |
| `APP_PUSH_CHAVE_PUBLICA` / `APP_PUSH_CHAVE_PRIVADA` | opcional: chaves VAPID das notificações. Sem elas, o app gera um par na primeira vez que sobe e guarda no banco (tabela `chave_vapid`) |

O perfil `prod` usa a porta da variável `PORT`, entende o HTTPS do proxy da plataforma (`X-Forwarded-*`), marca o cookie de sessão como seguro e usa poucas conexões com o banco. Depois de 5 senhas erradas seguidas, o login fica bloqueado por 15 minutos.

As sessões de login ficam no PostgreSQL (Spring Session JDBC, tabelas da migração V3), e não na memória do app: no plano grátis o Render põe o app para dormir depois de 15 minutos parado, e assim ninguém é deslogado quando ele acorda. A sessão dura 30 dias sem uso. Na tela de montar treino, o que a professora monta fica guardado como rascunho no navegador até ser salvo.

No plano grátis do Render o app dorme depois de 15 minutos sem uso, e o primeiro acesso depois disso demora cerca de 1 minuto.

## Backup

O workflow `.github/workflows/backup.yml` roda todo domingo (e quando você quiser, pelo botão **Run workflow** em Actions > Backup do banco):

1. copia o banco do Neon com `pg_dump`;
2. criptografa a cópia (AES-256, com `gpg`). O repositório é público: sem a criptografia, qualquer pessoa com conta no GitHub conseguiria baixar o arquivo;
3. guarda o arquivo `backup.dump.gpg` como artifact da execução por 90 dias;
4. testa a cópia restaurando num PostgreSQL vazio e conferindo as tabelas.

**Configurar (uma vez):** em Settings > Secrets and variables > Actions, crie dois segredos:

| Segredo | O que é |
| --- | --- |
| `NEON_DATABASE_URL` | No painel do Neon, botão **Connect**, com **Connection pooling desligado** (conexão direta), no formato `postgresql://usuario:senha@HOST/neondb?sslmode=require`. Não é a URL `jdbc:` do Render |
| `BACKUP_PASSPHRASE` | Uma senha longa, só pro backup. Guarde num gerenciador de senhas: sem ela, nenhum backup abre |

Depois rode o workflow uma vez pelo botão, pra conferir. O agendamento só funciona com o arquivo na `main`, e o GitHub pausa agendamentos de repositórios públicos sem nenhum commit há 60 dias (ele avisa por e-mail; é só reativar na aba Actions).

**Restaurar:** baixe o artifact na página da execução (vem um `.zip` com o `backup.dump.gpg`) e, com Docker:

```bash
# 1. Abrir a criptografia (pede a BACKUP_PASSPHRASE)
gpg --output backup.dump --decrypt backup.dump.gpg

# 2. Restaurar num banco vazio. De preferência num branch novo do Neon, pra conferir antes de trocar o de produção
docker run --rm -v "$PWD:/b" postgres:18 pg_restore --no-owner --no-privileges -d "URL_DO_BANCO_VAZIO" /b/backup.dump
```

No Windows, o `gpg` vem com o [Gpg4win](https://gpg4win.org); o `docker run` é igual.

**Antes de publicar uma migração nova** (arquivo `V8__...sql` em diante): crie no Neon um branch do banco de produção (Branches > Create branch: é uma cópia instantânea), rode o app no seu computador apontando pra ele e confira se a migração passa. Depois apague o branch. Migração com erro em produção é difícil de desfazer, e no branch não custa nada.

## Próximos passos

- Uma conta só pra quem é professora e aluna ao mesmo tempo, com um botão pra trocar de área
- "Lembrar de mim" no login, pra não precisar entrar de novo no celular
- Ajustar as telas com o retorno de quem usa
