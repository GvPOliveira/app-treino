-- Cardio passa a ser montado pela professora dentro do treino (antes o aluno
-- adicionava por conta própria). Cada tipo usa só alguns campos:
--   esteira: velocidade e inclinação; escada, bicicleta, elíptico e remo: nível;
--   corrida na rua: distância. O tempo vale pra todos.
create table treino_cardio (
    treino_id      bigint       not null references treino (id) on delete cascade,
    ordem          integer      not null,
    momento        varchar(10)  not null, -- ANTES ou DEPOIS da musculação
    tipo           varchar(20)  not null,
    minutos        integer      not null,
    velocidade_kmh double precision,
    inclinacao     double precision,
    nivel          integer,
    distancia_km   double precision,
    observacao     varchar(300),
    primary key (treino_id, ordem)
);

-- O que o aluno registra ganha os mesmos campos
alter table sessao_cardio
    add column inclinacao double precision,
    add column nivel      integer;
