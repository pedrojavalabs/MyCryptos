-- One row per user and crypto asset; quantity is the amount owned (e.g. 0.25 BTC)
CREATE TABLE holding (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    asset      VARCHAR(20)    NOT NULL,
    quantity   NUMERIC(38, 18) NOT NULL CHECK (quantity > 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT holding_user_asset_uk UNIQUE (user_id, asset)
);
