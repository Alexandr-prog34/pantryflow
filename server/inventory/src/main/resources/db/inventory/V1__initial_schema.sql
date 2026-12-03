CREATE TABLE products (
    id UUID PRIMARY KEY,
    household_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(80),
    unit VARCHAR(20) NOT NULL CHECK (unit IN ('PIECE', 'GRAM', 'MILLILITER')),
    minimum_quantity NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (minimum_quantity >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (id, household_id)
);
CREATE INDEX products_household_idx ON products(household_id);

CREATE TABLE product_batches (
    id UUID PRIMARY KEY,
    household_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(12, 3) NOT NULL CHECK (quantity >= 0),
    storage VARCHAR(20) NOT NULL CHECK (storage IN ('FRIDGE', 'FREEZER', 'CABINET', 'PANTRY')),
    purchased_on DATE,
    expires_on DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (product_id, household_id) REFERENCES products(id, household_id) ON DELETE CASCADE
);
CREATE INDEX product_batches_product_idx ON product_batches(product_id);
CREATE INDEX product_batches_expiry_idx ON product_batches(household_id, expires_on);
