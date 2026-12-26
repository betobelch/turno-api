create table unidade (
    id           varchar(64) primary key,
    nome         varchar(120) not null,
    tipo         varchar(20)  not null,
    cidade       varchar(120) not null,
    noite_inicio time         not null,
    noite_fim    time         not null
);

create table setor (
    id         varchar(64) primary key,
    unidade_id varchar(64)  not null references unidade,
    nome       varchar(120) not null
);
create index setor_unidade_idx on setor (unidade_id);

create table habilidade (
    id   varchar(64) primary key,
    nome varchar(120) not null
);

create table posto (
    id       varchar(64) primary key,
    setor_id varchar(64)  not null references setor,
    nome     varchar(120) not null
);
create index posto_setor_idx on posto (setor_id);

create table posto_habilidade (
    posto_id      varchar(64) not null references posto on delete cascade,
    habilidade_id varchar(64) not null references habilidade,
    primary key (posto_id, habilidade_id)
);

create table modelo_turno (
    id                varchar(64) primary key,
    nome              varchar(120) not null,
    codigo            varchar(3)   not null,
    inicio            time         not null,
    -- Menor ou igual ao início: o turno termina no dia seguinte.
    fim               time         not null,
    intervalo_minutos integer      not null check (intervalo_minutos >= 0),
    cor               varchar(20)  not null
);

create table funcionario (
    id              varchar(64) primary key,
    nome            varchar(120)  not null,
    cargo           varchar(120)  not null,
    setor_id        varchar(64)   not null references setor,
    posto_padrao_id varchar(64)   not null references posto,
    carga_semanal   numeric(5, 2) not null check (carga_semanal >= 0)
);
create index funcionario_setor_idx on funcionario (setor_id);

create table funcionario_habilidade (
    funcionario_id varchar(64) not null references funcionario on delete cascade,
    habilidade_id  varchar(64) not null references habilidade,
    primary key (funcionario_id, habilidade_id)
);

create table funcionario_folga (
    funcionario_id varchar(64) not null references funcionario on delete cascade,
    -- 0 é domingo e 6 é sábado, como no contrato.
    dia            integer     not null check (dia between 0 and 6),
    primary key (funcionario_id, dia)
);

-- Período bloqueado. De propósito, não existe coluna para o motivo.
create table indisponibilidade (
    funcionario_id varchar(64) not null references funcionario on delete cascade,
    id             varchar(64) not null,
    de             date        not null,
    ate            date        not null,
    primary key (funcionario_id, id),
    check (ate >= de)
);

create table necessidade (
    id              varchar(64) primary key,
    posto_id        varchar(64) not null references posto,
    modelo_turno_id varchar(64) not null references modelo_turno,
    quantidade      integer     not null check (quantidade > 0)
);
create index necessidade_posto_idx on necessidade (posto_id);

create table necessidade_dia (
    necessidade_id varchar(64) not null references necessidade on delete cascade,
    dia            integer     not null check (dia between 0 and 6),
    primary key (necessidade_id, dia)
);

create table necessidade_habilidade (
    necessidade_id varchar(64) not null references necessidade on delete cascade,
    habilidade_id  varchar(64) not null references habilidade,
    primary key (necessidade_id, habilidade_id)
);

create table regra_unidade (
    unidade_id varchar(64)   not null references unidade on delete cascade,
    regra      varchar(30)   not null,
    ativa      boolean       not null,
    gravidade  varchar(10)   not null,
    valor      numeric(6, 2) check (valor > 0),
    primary key (unidade_id, regra)
);
