create table escala (
    id           uuid primary key,
    setor_id     varchar(64)  not null references setor,
    semana       date         not null check (extract(isodow from semana) = 1),
    estado       varchar(20)  not null,
    alterada_por varchar(120) not null,
    alterada_em  timestamptz  not null,
    versao       bigint       not null,
    unique (setor_id, semana)
);

create table atribuicao (
    -- Criado por quem chama: repetir a gravação não duplica o turno.
    id              varchar(64) primary key,
    escala_id       uuid        not null references escala,
    funcionario_id  varchar(64) not null references funcionario,
    data            date        not null,
    modelo_turno_id varchar(64) not null references modelo_turno,
    posto_id        varchar(64) not null references posto
);
create index atribuicao_funcionario_idx on atribuicao (funcionario_id, data);
create index atribuicao_escala_idx on atribuicao (escala_id);
create index atribuicao_modelo_idx on atribuicao (modelo_turno_id);
create index atribuicao_posto_idx on atribuicao (posto_id);
