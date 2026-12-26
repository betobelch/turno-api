create table auditoria (
    id        uuid primary key,
    ordem     bigint generated always as identity,
    instante  timestamptz  not null,
    ator_id   varchar(64)  not null,
    -- Nomes no momento da ação: o registro sobrevive a exclusões, por isso não há chave estrangeira.
    ator_nome varchar(120) not null,
    acao      varchar(30)  not null,
    setor_id  varchar(64),
    assunto   varchar(300) not null,
    detalhe   varchar(500) not null,
    data      date,
    antes     jsonb,
    depois    jsonb
);
create index auditoria_ordem_idx on auditoria (ordem desc);
create index auditoria_setor_idx on auditoria (setor_id, ordem desc);
