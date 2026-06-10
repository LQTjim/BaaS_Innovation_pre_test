CREATE TABLE product_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL,
    actor_username VARCHAR(100) NOT NULL,
    action VARCHAR(40) NOT NULL,
    changes JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_product_audit_logs_action CHECK (
        action IN (
            'PRODUCT_CREATED',
            'PRODUCT_UPDATED',
            'PRODUCT_STOCK_ADJUSTED',
            'PRODUCT_DELETED'
        )
    )
);

CREATE INDEX idx_product_audit_logs_created_at_id
ON product_audit_logs (created_at DESC, id DESC);

CREATE INDEX idx_product_audit_logs_product_id_created_at_id
ON product_audit_logs (product_id, created_at DESC, id DESC);

CREATE INDEX idx_product_audit_logs_action_created_at_id
ON product_audit_logs (action, created_at DESC, id DESC);

CREATE INDEX idx_product_audit_logs_product_id_action_created_at_id
ON product_audit_logs (product_id, action, created_at DESC, id DESC);
