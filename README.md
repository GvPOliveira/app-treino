# App de treino

App web de treino para professor e aluno: a professora monta rotinas e treinos, e o aluno registra cargas e repetições para ela acompanhar.

**Ver as telas:** https://gvpoliveira.github.io/app-treino/

## Status

- **Aluno:** telas funcionando com o backend real (e com o mock no GitHub Pages).
- **Professora:** protótipo estático, em conversão.
- **Backend:** Spring Boot + PostgreSQL. Prontos: login e as rotas do aluno. Falta: as rotas da professora. O contrato está em [API.md](API.md).

## Telas

**Professora**

- Entrar
- Início: resumo dos alunos e últimos treinos
- Alunos: lista com busca e data do último treino
- Ficha do aluno: rotina atual, frequência da semana, último feedback e anotações
- Nova rotina: objetivo, dificuldade e divisão dos treinos
- Rotina: treinos de cada dia da semana
- Montar treino: exercícios, séries, descanso e catálogo

**Aluno**

- Início: treino de hoje, semana e rotina
- Treino do dia: registro de carga e repetições por série

## Estrutura

```
API.md                 contrato entre front e backend
backend/               API REST (Spring Boot, JPA, PostgreSQL)
├── compose.yaml       PostgreSQL local com Docker
└── src/main/java/.../apptreino
    ├── controller/    rotas da API (só recebem e devolvem)
    ├── service/       regras do app
    ├── repository/    consultas ao banco (Spring Data JPA)
    ├── model/         entidades JPA e enums
    ├── dto/           formatos de entrada e saída da API
    ├── security/      login, sessão e CSRF
    ├── exception/     erros → { "mensagem": ... }
    └── dev/           dados de exemplo (perfil dev)
docs/                  front (publicado no GitHub Pages)
├── index.html         mapa com todas as telas
├── aluno/             telas do aluno
├── css/ e img/        estilos e ícones
└── js/
    ├── config.js      liga/desliga o modo de dados de exemplo
    ├── api.js         única porta de saída pro backend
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

# 2. App com dados de exemplo (perfil dev). No Windows: mvnw.cmd no lugar de ./mvnw
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Sem Docker, com o PostgreSQL instalado no computador, crie os bancos uma vez (no `psql` ou no pgAdmin):

```sql
create user app_treino with password 'app_treino';
create database app_treino owner app_treino;
create database app_treino_test owner app_treino;
```

Abra http://localhost:8080/login.html e entre com `gabriel` (aluno) ou `professora`, senha `treino123`. As tabelas são criadas sozinhas pelo Flyway na primeira vez que o app sobe.

Os dados de exemplo são os mesmos do mock e só entram no perfil `dev`, com o banco vazio. Em produção, não use o perfil `dev` e passe o banco por variáveis de ambiente (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`).

### Testes

```bash
./mvnw test
```

- `RegrasDaRotinaTest`: teste unitário das regras de próximo treino e da semana (sem Spring, sem banco);
- `controller/*Test`: testes de integração que sobem o app e chamam a API com MockMvc, no banco `app_treino_test`, com o relógio parado em 10/12/2026.

## Próximos passos

- Rotas da professora (alunos, rotinas, treinos e catálogo) e converter as telas dela para dados dinâmicos
- Cadastro dos usuários reais (hoje só existem os de exemplo)
- Botão de sair nas telas (a rota `POST /api/logout` já existe)
- "Lembrar de mim" no login, pra não precisar entrar de novo no celular
- Ajustar as telas com o retorno de quem vai usar
