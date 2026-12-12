# App de treino

App web de treino para professor e aluno: a professora monta rotinas e treinos, e o aluno registra cargas e repetições para ela acompanhar.

**Ver as telas:** https://gvpoliveira.github.io/app-treino/

## Status

- **Aluno:** telas funcionando com dados de exemplo (mock salvo no navegador), já no formato da API.
- **Professora:** protótipo estático, em conversão.
- **Backend:** Spring Boot + PostgreSQL, em desenvolvimento. O contrato está em [API.md](API.md).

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

No GitHub Pages o front usa o mock. Com o backend rodando, o Spring Boot serve as mesmas páginas e a API no mesmo endereço.

## Próximos passos

- Ajustar as telas com o retorno de quem vai usar
- Converter as telas da professora para dados dinâmicos
- API REST com Spring Boot, Spring Data JPA e PostgreSQL
- Login com Spring Security, com perfis de professor e aluno
