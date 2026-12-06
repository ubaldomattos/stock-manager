-- Esquema inicial do Stock Manager.
-- Valores monetários são guardados em centavos (INTEGER) para evitar perda de precisão do tipo REAL.
-- Datas e horas são guardadas como texto ISO-8601.

CREATE TABLE category (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        TEXT    NOT NULL COLLATE NOCASE,
    created_at  TEXT    NOT NULL,
    CONSTRAINT uq_category_name UNIQUE (name)
);

CREATE TABLE product (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    name             TEXT    NOT NULL,
    sku              TEXT    NOT NULL COLLATE NOCASE,
    description      TEXT,
    category_id      INTEGER NOT NULL REFERENCES category (id),
    quantity         INTEGER NOT NULL DEFAULT 0,
    min_stock        INTEGER NOT NULL DEFAULT 0,
    cost_price_cents INTEGER NOT NULL,
    sale_price_cents INTEGER NOT NULL,
    active           INTEGER NOT NULL DEFAULT 1,
    version          INTEGER NOT NULL DEFAULT 0,
    created_at       TEXT    NOT NULL,
    updated_at       TEXT    NOT NULL,
    CONSTRAINT uq_product_sku UNIQUE (sku),
    -- Última barreira contra estoque negativo, mesmo que a regra de serviço falhe.
    CONSTRAINT ck_product_quantity CHECK (quantity >= 0),
    CONSTRAINT ck_product_min_stock CHECK (min_stock >= 0),
    CONSTRAINT ck_product_cost CHECK (cost_price_cents >= 0),
    CONSTRAINT ck_product_sale CHECK (sale_price_cents >= 0),
    CONSTRAINT ck_product_active CHECK (active IN (0, 1))
);

CREATE INDEX idx_product_category ON product (category_id);

-- Movimentações são imutáveis: correções geram novas movimentações compensatórias.
CREATE TABLE stock_movement (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    product_id     INTEGER NOT NULL REFERENCES product (id),
    type           TEXT    NOT NULL,
    quantity       INTEGER NOT NULL,
    balance_after  INTEGER NOT NULL,
    movement_date  TEXT    NOT NULL,
    created_at     TEXT    NOT NULL,
    note           TEXT,
    -- Preenchido quando a movimentação é um estorno de outra.
    reverses_id    INTEGER REFERENCES stock_movement (id),
    CONSTRAINT ck_movement_type CHECK (type IN ('IN', 'OUT')),
    CONSTRAINT ck_movement_quantity CHECK (quantity > 0),
    CONSTRAINT ck_movement_balance CHECK (balance_after >= 0),
    -- Uma movimentação só pode ser estornada uma vez.
    CONSTRAINT uq_movement_reverses UNIQUE (reverses_id)
);

CREATE INDEX idx_movement_product_date ON stock_movement (product_id, movement_date);
CREATE INDEX idx_movement_created_at ON stock_movement (created_at);

-- Impede alteração e exclusão de movimentações diretamente no banco.
CREATE TRIGGER trg_movement_no_update BEFORE UPDATE ON stock_movement
BEGIN
    SELECT RAISE(ABORT, 'Movimentações de estoque não podem ser alteradas');
END;

CREATE TRIGGER trg_movement_no_delete BEFORE DELETE ON stock_movement
BEGIN
    SELECT RAISE(ABORT, 'Movimentações de estoque não podem ser excluídas');
END;
