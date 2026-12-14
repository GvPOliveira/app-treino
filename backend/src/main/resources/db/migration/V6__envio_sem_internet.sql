-- Treino feito sem internet fica guardado no celular e é enviado depois.
-- O celular gera um identificador (UUID) por treino: se o envio for repetido
-- (a resposta se perdeu no caminho e o app tentou de novo), o banco recusa a cópia.
alter table sessao add column id_cliente uuid;

-- No PostgreSQL, valores nulos não contam como repetidos: treinos antigos, sem id_cliente, continuam valendo
create unique index sessao_aluno_id_cliente on sessao (aluno_id, id_cliente);
