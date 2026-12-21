-- Até aqui, a carga prevista só acompanhava o aluno quando a professora tinha posto uma carga na
-- série. Série de trabalho que ela deixou em branco (às vezes ela não sabe quanto o aluno usa)
-- nunca ganhava sugestão, mesmo com o aluno registrando a carga. Agora ela acompanha
-- (SeriePrevista.acompanharCarga), e esta migração acerta as que ficaram pra trás: recebem a carga
-- do último treino com elas (o mais novo pela data e, no mesmo dia, pela ordem de registro).
-- Carga 0 é peso do corpo (prancha, barra fixa): a série continua sem carga.
update serie_prevista sp
   set carga = ultima.carga
  from (select distinct on (sf.serie_prevista_id) sf.serie_prevista_id, sf.carga
          from serie_feita sf
          join sessao s on s.id = sf.sessao_id
         where sf.serie_prevista_id is not null
         order by sf.serie_prevista_id, s.data desc, s.id desc) ultima
 where sp.id = ultima.serie_prevista_id
   and sp.tipo = 'TRABALHO'
   and sp.carga is null
   and ultima.carga > 0;
