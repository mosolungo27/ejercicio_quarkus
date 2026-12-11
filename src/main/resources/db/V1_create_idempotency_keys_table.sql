create table idempotency_keys (
                                  idempotency_key varchar2(128)  not null,
                                  request_hash    varchar2(64)   not null,
                                  status          varchar2(20)   not null,
                                  http_status     number(3),
                                  response_body   clob,
                                  created_at      timestamp with time zone default systimestamp not null,
                                  expires_at      timestamp with time zone,
                                  constraint pk_idempotency_keys primary key (idempotency_key),
                                  constraint chk_idempotency_status check (status in ('in_progress', 'completed', 'failed'))
);

create index idx_idempotency_expires_at on idempotency_keys (expires_at);