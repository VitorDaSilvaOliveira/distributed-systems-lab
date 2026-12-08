-- Payments of payment-worker (MySQL). Flyway applies it at startup; Hibernate only validates.
create table payments (
    id       bigint auto_increment primary key,
    order_id bigint         not null,
    customer varchar(200)   not null,
    amount   decimal(19, 2) not null,
    paid_at  datetime(6)    not null,
    index ix_payments_order_id (order_id)
);
