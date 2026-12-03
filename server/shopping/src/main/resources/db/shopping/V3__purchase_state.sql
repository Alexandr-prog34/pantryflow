ALTER TABLE shopping_items DROP CONSTRAINT shopping_items_status_check;
ALTER TABLE shopping_items
    ADD COLUMN purchase_id UUID UNIQUE,
    ADD COLUMN batch_id UUID,
    ADD COLUMN failure_code VARCHAR(32),
    ADD CONSTRAINT shopping_items_status_check CHECK (status IN ('OPEN', 'PENDING', 'PURCHASED', 'FAILED')),
    ADD CONSTRAINT shopping_items_pending_check CHECK (status <> 'PENDING' OR purchase_id IS NOT NULL),
    ADD CONSTRAINT shopping_items_result_check CHECK (
        (batch_id IS NULL OR status = 'PURCHASED')
        AND (failure_code IS NOT NULL) = (status = 'FAILED')
    );
