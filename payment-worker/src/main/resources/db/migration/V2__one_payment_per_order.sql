-- One payment per order (ADR 0008): the database refuses a second charge for the same order, whatever
-- caused it (a redelivered message, a duplicated event, two replicas handling copies at the same time).
-- The order id is the business key: it also catches a duplicate published with a new event id.
alter table payments
    drop index ix_payments_order_id,
    add constraint uq_payments_order_id unique (order_id);
