-- Datos iniciales referenciales para la PoC.
-- Las tablas de Axon y payment_view son creadas por Hibernate/Axon al arrancar la app.
CREATE TABLE IF NOT EXISTS demo_customer_balance (
    customer_id VARCHAR(64) PRIMARY KEY,
    available_balance NUMERIC(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL
);

INSERT INTO demo_customer_balance(customer_id, available_balance, currency)
VALUES
    ('cus-001', 5000.00, 'PEN'),
    ('cus-002', 700.00, 'PEN'),
    ('cus-003', 12000.00, 'USD')
ON CONFLICT (customer_id) DO UPDATE
SET available_balance = EXCLUDED.available_balance,
    currency = EXCLUDED.currency;
