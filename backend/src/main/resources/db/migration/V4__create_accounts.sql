CREATE TABLE accounts(
    id                    UUID                  PRIMARY KEY,
    user_id               UUID                  REFERENCES users(id),
    account_number       VARCHAR(12)            NOT NULL,
    name                 VARCHAR(40)            NOT NULL,
    type                 VARCHAR(20)            NOT NULL,
    status               VARCHAR(20)            NOT NULL,
    currency             CHAR(3)                NOT NULL DEFAULT 'EUR',
    balance_minor        BIGINT                 NOT NULL DEFAULT 0,
    version              BIGINT                 NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ            NOT NULL,
    updated_at           TIMESTAMPTZ            NOT NULL,
    CONSTRAINT accounts_account_number_uq UNIQUE (account_number),
    CONSTRAINT accounts_type_ck CHECK ( type IN ('CUSTOMER', 'SYSTEM')),
    CONSTRAINT accounts_status_ck CHECK ( status IN ('ACTIVE', 'FROZEN')),
    CONSTRAINT accounts_currency_ck CHECK ( currency = 'EUR' ),
    CONSTRAINT accounts_owner_ck CHECK ((type = 'CUSTOMER' AND user_id IS NOT NULL) OR (type = 'SYSTEM' AND user_id IS NULL)),
    CONSTRAINT accounts_balance_non_negative_ck CHECK (type = 'SYSTEM' OR balance_minor >= 0)
);

CREATE UNIQUE INDEX accounts_user_id_lower_name_uq ON accounts (user_id, lower(name));
INSERT INTO accounts (id, user_id, account_number, name, type, status, currency,
                      balance_minor, version, created_at, updated_at)
VALUES ('00000000-0000-0000-0000-000000000001', NULL, 'WA0000000000', 'Top-up funding',
        'SYSTEM', 'ACTIVE', 'EUR', 0, 0, now(), now());
