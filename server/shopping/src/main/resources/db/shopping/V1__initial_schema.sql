CREATE TABLE shopping_items (
    id UUID PRIMARY KEY,
    household_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(12, 3) NOT NULL CHECK (quantity > 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('OPEN', 'PURCHASED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    purchased_at TIMESTAMPTZ
);
CREATE INDEX shopping_items_household_idx ON shopping_items(household_id, status);
