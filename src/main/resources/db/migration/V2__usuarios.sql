create table usuario (
    id             varchar(64) primary key,
    nome           varchar(120) not null,
    email          varchar(254) not null unique check (email = lower(email)),
    senha_hash     varchar(100) not null,
    perfil         varchar(20)  not null,
    funcionario_id varchar(64) unique references funcionario on delete cascade,
    check ((perfil = 'FUNCIONARIO') = (funcionario_id is not null))
);

create table usuario_setor (
    usuario_id varchar(64) not null references usuario on delete cascade,
    setor_id   varchar(64) not null references setor,
    primary key (usuario_id, setor_id)
);

-- Só o resumo do token fica no banco: quem ler a tabela não consegue usá-lo.
create table token_renovacao (
    id         uuid primary key,
    usuario_id varchar(64) not null references usuario on delete cascade,
    familia    uuid        not null,
    resumo     char(64)    not null unique,
    expira_em  timestamptz not null,
    usado_em   timestamptz
);
create index token_renovacao_familia_idx on token_renovacao (familia);
