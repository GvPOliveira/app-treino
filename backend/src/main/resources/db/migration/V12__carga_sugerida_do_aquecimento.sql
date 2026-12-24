-- O aquecimento não acompanhava a carga do aluno: série de aquecimento que a professora deixou em
-- branco ficava sem sugestão pra sempre, e ele não sabia com quanto tinha aquecido da última vez.
-- Agora ele acompanha, como as séries de trabalho (SeriePrevista.acompanharCarga), e esta migração
-- acerta os que ficaram pra trás, do mesmo jeito que a V11: recebem a carga do último treino com
-- eles (o mais novo pela data e, no mesmo dia, pela ordem de registro). Carga 0 é peso do corpo.
update serie_prevista sp
   set carga = ultima.carga
  from (select distinct on (sf.serie_prevista_id) sf.serie_prevista_id, sf.carga
          from serie_feita sf
          join sessao s on s.id = sf.sessao_id
         where sf.serie_prevista_id is not null
         order by sf.serie_prevista_id, s.data desc, s.id desc) ultima
 where sp.id = ultima.serie_prevista_id
   and sp.tipo = 'AQUECIMENTO'
   and sp.carga is null
   and ultima.carga > 0;
