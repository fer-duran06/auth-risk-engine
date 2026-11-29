-- V6: suscripciones push del navegador (Web Push + VAPID) para avisos reales al dispositivo.

CREATE TABLE push_subscriptions (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- Único por navegador/origen: un mismo endpoint nunca pertenece a dos suscripciones a la vez.
    endpoint   TEXT        NOT NULL UNIQUE,
    p256dh     VARCHAR(128) NOT NULL,
    auth       VARCHAR(64)  NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_push_subscriptions_user_id ON push_subscriptions (user_id);
