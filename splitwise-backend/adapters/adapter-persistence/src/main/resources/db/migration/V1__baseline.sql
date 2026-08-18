-- Schema iniziale.
--
-- Nota di progetto: non esiste alcuna tabella dei saldi. Il saldo e' derivato dai movimenti
-- (expenses + settlements); una colonna "balance" da mantenere allineata e' la prima causa di
-- errori contabili silenziosi in questo tipo di applicazioni.

create table users (
    id                uuid primary key,
    name              varchar(200) not null,
    email             varchar(320) not null,
    status            varchar(20)  not null,
    default_currency  char(3)      not null,
    password_hash     varchar(200),
    avatar_url        varchar(1000),
    locale            varchar(20),
    created_at        timestamptz  not null
);
-- L'unicita' e' case-insensitive perche' l'email viene normalizzata a minuscolo nel dominio.
create unique index ux_users_email on users (email);

create table groups (
    id                uuid primary key,
    name              varchar(200) not null,
    type              varchar(20)  not null,
    default_currency  char(3)      not null,
    simplify_debts    boolean      not null default true,
    created_by        uuid         not null references users (id),
    created_at        timestamptz  not null
);

create table group_members (
    id         uuid primary key,
    group_id   uuid        not null references groups (id) on delete cascade,
    user_id    uuid        not null references users (id),
    role       varchar(20) not null,
    joined_at  timestamptz not null,
    left_at    timestamptz
);
-- Invariante di dominio ("un utente non compare due volte fra i membri attivi") replicata sul
-- database: un ex membro che rientra genera una nuova riga, ma le righe attive restano uniche.
create unique index ux_group_members_active on group_members (group_id, user_id) where left_at is null;
create index ix_group_members_user on group_members (user_id) where left_at is null;

create table expenses (
    id              uuid primary key,
    group_id        uuid references groups (id),
    description     varchar(500)   not null,
    notes           text,
    total_amount    numeric(19, 4) not null,
    currency        char(3)        not null,
    expense_date    date           not null,
    category        varchar(40)    not null,
    split_strategy  varchar(20)    not null,
    created_by      uuid           not null references users (id),
    created_at      timestamptz    not null,
    updated_at      timestamptz    not null,
    version         bigint         not null,
    lock_version    bigint         not null default 0,
    deleted         boolean        not null default false,
    deleted_at      timestamptz,
    deleted_by      uuid references users (id)
);
create index ix_expenses_group_date on expenses (group_id, expense_date desc, id desc);

create table expense_payers (
    id          uuid primary key,
    expense_id  uuid           not null references expenses (id) on delete cascade,
    user_id     uuid           not null references users (id),
    amount      numeric(19, 4) not null,
    currency    char(3)        not null,
    unique (expense_id, user_id)
);
create index ix_expense_payers_user on expense_payers (user_id);

create table expense_splits (
    id           uuid primary key,
    expense_id   uuid           not null references expenses (id) on delete cascade,
    user_id      uuid           not null references users (id),
    amount       numeric(19, 4) not null,
    currency     char(3)        not null,
    input_kind   varchar(20)    not null,
    input_value  numeric(19, 6),
    unique (expense_id, user_id)
);
create index ix_expense_splits_user on expense_splits (user_id);

create table expense_revisions (
    id           uuid primary key,
    expense_id   uuid        not null references expenses (id) on delete cascade,
    revision_no  int         not null,
    type         varchar(20) not null,
    actor_id     uuid        not null references users (id),
    at           timestamptz not null,
    changes      text        not null default '[]',
    unique (expense_id, revision_no)
);

create table settlements (
    id            uuid primary key,
    group_id      uuid references groups (id),
    from_user_id  uuid           not null references users (id),
    to_user_id    uuid           not null references users (id),
    amount        numeric(19, 4) not null,
    currency      char(3)        not null,
    settled_on    date           not null,
    method        varchar(30)    not null,
    notes         text,
    created_by    uuid           not null references users (id),
    created_at    timestamptz    not null,
    version       bigint         not null,
    lock_version  bigint         not null default 0,
    deleted       boolean        not null default false,
    constraint ck_settlement_distinct_parties check (from_user_id <> to_user_id),
    constraint ck_settlement_positive check (amount > 0)
);
create index ix_settlements_group on settlements (group_id, settled_on desc, id desc);

create table activity_events (
    id            uuid primary key,
    actor_id      uuid        not null references users (id),
    group_id      uuid references groups (id),
    subject_type  varchar(30) not null,
    subject_id    varchar(64) not null,
    type          varchar(50) not null,
    summary       text        not null,
    payload       text        not null default '{}',
    at            timestamptz not null
);
create index ix_activity_group_at on activity_events (group_id, at desc, id desc);

-- Outbox: l'evento viene scritto nella stessa transazione della modifica e consegnato dopo il
-- commit. Senza, una notifica push puo' annunciare una spesa che il rollback ha cancellato.
create table outbox_events (
    id              bigserial primary key,
    aggregate_type  varchar(50) not null,
    aggregate_id    varchar(64) not null,
    type            varchar(50) not null,
    payload         text        not null,
    occurred_at     timestamptz not null,
    published_at    timestamptz
);
create index ix_outbox_unpublished on outbox_events (id) where published_at is null;

-- Deduplica delle scritture: e' cio' che rende sicuro il retry della coda offline dell'app.
create table idempotency_keys (
    idempotency_key  varchar(120) not null,
    user_id          uuid         not null references users (id),
    endpoint         varchar(200) not null,
    request_hash     varchar(64)  not null,
    status           int          not null,
    response_body    text,
    created_at       timestamptz  not null,
    primary key (idempotency_key, user_id)
);
create index ix_idempotency_created on idempotency_keys (created_at);
