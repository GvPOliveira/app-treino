# App de treino

App web de treino para professor e aluno: a professora monta rotinas e treinos, e o aluno registra cargas e repetições para ela acompanhar.

**Ver as telas:** https://gvpoliveira.github.io/app-treino/

## Status

Protótipo do front em HTML e CSS, com telas estáticas e dados de exemplo. O backend em Spring Boot ainda vai ser desenvolvido.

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
docs/            front publicado no GitHub Pages
├── index.html   mapa com todas as telas
├── css/         estilos
└── img/         ícones
```

## Próximos passos

- Ajustar as telas com o retorno de quem vai usar
- Modelagem e API REST com Spring Boot, Spring Data JPA e MySQL
- Login com Spring Security, com perfis de professor e aluno
