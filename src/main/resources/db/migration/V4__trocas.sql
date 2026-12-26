-- Os turnos são guardados como estavam no pedido. Se mudarem depois, a troca não vale mais.
create table troca (
    id                      varchar(64) primary key,
    tipo                    varchar(10) not null,
    estado                  varchar(25) not null,
    solicitante_id          varchar(64) not null references funcionario,
    colega_id               varchar(64) references funcionario,
    turno_id                varchar(64) not null,
    turno_funcionario_id    varchar(64) not null,
    turno_data              date        not null,
    turno_modelo_id         varchar(64) not null,
    turno_posto_id          varchar(64) not null,
    turno_colega_id             varchar(64),
    turno_colega_funcionario_id varchar(64),
    turno_colega_data           date,
    turno_colega_modelo_id      varchar(64),
    turno_colega_posto_id       varchar(64),
    criada_em               timestamptz not null,
    versao                  bigint      not null
);
create index troca_solicitante_idx on troca (solicitante_id);
create index troca_colega_idx on troca (colega_id);
