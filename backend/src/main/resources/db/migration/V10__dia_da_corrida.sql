-- O dia da semana em que a professora quer cada corrida do plano, com os nomes do java.time.DayOfWeek
-- (MONDAY a SUNDAY). É opcional: sem dia, o aluno escolhe quando correr dentro da semana.
alter table corrida_prevista add column dia_semana varchar(10)
    constraint corrida_prevista_dia check (dia_semana in
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'));
