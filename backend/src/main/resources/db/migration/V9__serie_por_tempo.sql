-- Exercício medido em tempo (prancha, equilíbrio): as séries guardam segundos nos campos de
-- repetições (reps_min, reps_max e reps). As contas da evolução continuam as mesmas: mais segundos
-- é evoluir, como mais repetições.
alter table exercicio add column por_tempo boolean not null default false;

-- Os que já existem no catálogo e são feitos por tempo. O que já foi registrado neles era o tempo
-- (ex.: "50" na prancha eram 50 segundos), então o histórico passa a aparecer certo.
update exercicio
   set por_tempo = true
 where lower(nome) like 'prancha%'
    or lower(nome) like 'equilíbrio%'
    or lower(nome) like 'equilibrio%';
