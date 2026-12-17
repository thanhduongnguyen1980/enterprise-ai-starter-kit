-- Flyway V5: Reference Data (Currencies, Currency Pairs, Trading Books + STP Config, Counterparties, Holiday Calendars)
-- Standards: docs/standards/api-and-db-standards.md, ADR-0001, ADR-0003, ADR-0008
-- Expand-only migration: V1..V4 remain untouched; zero cross-module SQL FKs (books.desk_id is a logical UUID ref to auth.desks).

CREATE TABLE currencies (
    code                  VARCHAR(3)  PRIMARY KEY CHECK (code = UPPER(code) AND code ~ '^[A-Z]{3}$'),
    name                  VARCHAR(64) NOT NULL,
    decimal_scale         INT         NOT NULL CHECK (decimal_scale BETWEEN 0 AND 4),
    default_calendar_code VARCHAR(16) NOT NULL CHECK (default_calendar_code = UPPER(default_calendar_code)),
    status                VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version               BIGINT      NOT NULL DEFAULT 0,
    created_at_utc        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at_utc        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE currency_pairs (
    pair_id               UUID           PRIMARY KEY,
    symbol                VARCHAR(7)     NOT NULL UNIQUE CHECK (symbol = base_currency || '/' || quote_currency),
    base_currency         VARCHAR(3)     NOT NULL REFERENCES currencies (code),
    quote_currency        VARCHAR(3)     NOT NULL REFERENCES currencies (code),
    spot_lag_days         INT            NOT NULL DEFAULT 2 CHECK (spot_lag_days BETWEEN 0 AND 5),
    rate_scale            INT            NOT NULL DEFAULT 6 CHECK (rate_scale BETWEEN 0 AND 6),
    market_reference_rate NUMERIC(19, 6) NULL CHECK (market_reference_rate IS NULL OR market_reference_rate > 0),
    max_tolerance_bps     INT            NOT NULL DEFAULT 200 CHECK (max_tolerance_bps BETWEEN 1 AND 10000),
    status                VARCHAR(16)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version               BIGINT         NOT NULL DEFAULT 0,
    created_at_utc        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at_utc        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_currency_pairs_distinct_ccy CHECK (base_currency <> quote_currency)
);

CREATE INDEX idx_currency_pairs_status_symbol
    ON currency_pairs (status, symbol);

CREATE TABLE books (
    book_id            UUID           PRIMARY KEY,
    desk_id            UUID           NOT NULL,
    desk_code          VARCHAR(32)    NOT NULL CHECK (desk_code = UPPER(desk_code)),
    code               VARCHAR(32)    NOT NULL UNIQUE CHECK (code = UPPER(code)),
    name               VARCHAR(128)   NOT NULL,
    base_currency      VARCHAR(3)     NOT NULL REFERENCES currencies (code),
    stp_enabled        BOOLEAN        NOT NULL DEFAULT FALSE,
    stp_max_amount_vnd NUMERIC(19, 4) NULL CHECK (stp_max_amount_vnd IS NULL OR stp_max_amount_vnd > 0),
    status             VARCHAR(16)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version            BIGINT         NOT NULL DEFAULT 0,
    created_at_utc     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at_utc     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_books_stp_requires_threshold CHECK (NOT stp_enabled OR stp_max_amount_vnd IS NOT NULL)
);

CREATE INDEX idx_books_desk_status
    ON books (desk_id, status, code);

CREATE TABLE counterparties (
    counterparty_id UUID         PRIMARY KEY,
    code            VARCHAR(32)  NOT NULL UNIQUE CHECK (code = UPPER(code)),
    legal_name      VARCHAR(160) NOT NULL,
    bic_code        VARCHAR(11)  NULL,
    party_type      VARCHAR(32)  NOT NULL CHECK (party_type IN ('BANK', 'INTERBANK', 'CORPORATE', 'FI', 'CENTRAL_BANK')),
    risk_rating     VARCHAR(16)  NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at_utc  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at_utc  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_counterparties_status_code
    ON counterparties (status, code);

CREATE TABLE holiday_calendars (
    holiday_id     UUID         PRIMARY KEY,
    currency_code  VARCHAR(3)   NOT NULL REFERENCES currencies (code),
    calendar_code  VARCHAR(16)  NOT NULL CHECK (calendar_code = UPPER(calendar_code)),
    holiday_date   DATE         NOT NULL,
    holiday_name   VARCHAR(128) NOT NULL,
    created_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_holiday_calendars_ccy_date UNIQUE (currency_code, holiday_date)
);

CREATE INDEX idx_holiday_calendars_ccy_date
    ON holiday_calendars (currency_code, holiday_date);

-- Seed ISO 4217 Currencies (BR-FX-01..02 / OD-07 + CAD for T+1 USD/CAD spot convention)
INSERT INTO currencies (code, name, decimal_scale, default_calendar_code, status) VALUES
    ('VND', 'Vietnamese Dong', 0, 'VN',     'ACTIVE'),
    ('USD', 'US Dollar',       2, 'US',     'ACTIVE'),
    ('EUR', 'Euro',            2, 'TARGET', 'ACTIVE'),
    ('JPY', 'Japanese Yen',    0, 'JP',     'ACTIVE'),
    ('CAD', 'Canadian Dollar', 2, 'CA',     'ACTIVE');

-- Seed Currency Pairs (OD-07 MVP pairs T+2 + USD/CAD T+1 exception)
INSERT INTO currency_pairs (
    pair_id, symbol, base_currency, quote_currency, spot_lag_days, rate_scale, market_reference_rate, max_tolerance_bps, status
) VALUES
    ('50000000-0000-4000-8000-000000000001', 'USD/VND', 'USD', 'VND', 2, 6, 25400.000000, 200, 'ACTIVE'),
    ('50000000-0000-4000-8000-000000000002', 'EUR/VND', 'EUR', 'VND', 2, 6, 27500.000000, 200, 'ACTIVE'),
    ('50000000-0000-4000-8000-000000000003', 'EUR/USD', 'EUR', 'USD', 2, 6,     1.085000, 200, 'ACTIVE'),
    ('50000000-0000-4000-8000-000000000004', 'JPY/VND', 'JPY', 'VND', 2, 6,   165.000000, 200, 'ACTIVE'),
    ('50000000-0000-4000-8000-000000000005', 'USD/CAD', 'USD', 'CAD', 1, 6,     1.385000, 200, 'ACTIVE');

-- Seed Trading Books (logical desk_id references to V1 desks FX_HCM / FX_HN; stp_enabled = FALSE by default per ADR-0003)
INSERT INTO books (book_id, desk_id, desk_code, code, name, base_currency, stp_enabled, stp_max_amount_vnd, status) VALUES
    ('60000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', 'FX_HCM', 'HCM_SPOT_01', 'Ho Chi Minh Interbank FX Spot Book', 'VND', FALSE, NULL, 'ACTIVE'),
    ('60000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000001', 'FX_HCM', 'HCM_CORP_01', 'Ho Chi Minh Corporate FX Spot Book', 'VND', FALSE, NULL, 'ACTIVE'),
    ('60000000-0000-4000-8000-000000000003', '20000000-0000-4000-8000-000000000002', 'FX_HN',  'HN_SPOT_01',  'Hanoi Interbank FX Spot Book',       'VND', FALSE, NULL, 'ACTIVE');

-- Seed Synthetic Counterparties (zero real PII)
INSERT INTO counterparties (counterparty_id, code, legal_name, bic_code, party_type, risk_rating, status) VALUES
    ('70000000-0000-4000-8000-000000000001', 'CPTY_VCB',      'Vietcombank Interbank Treasury',    'BFTVVNVX', 'BANK',      'AA',  'ACTIVE'),
    ('70000000-0000-4000-8000-000000000002', 'CPTY_BIDV',     'BIDV Treasury & Markets',           'BIDVVNVX', 'BANK',      'AA',  'ACTIVE'),
    ('70000000-0000-4000-8000-000000000003', 'CPTY_JPM_SG',   'JPMorgan Chase Singapore Branch',   'CHASSGSG', 'INTERBANK', 'AAA', 'ACTIVE'),
    ('70000000-0000-4000-8000-000000000004', 'CPTY_CORP_VN1', 'Saigon Industrial Trading JSC',     NULL,       'CORPORATE', 'A',   'ACTIVE');

-- Seed Public Holidays (2026-2027) for Spot Value Date & BusinessDayCalculator
INSERT INTO holiday_calendars (holiday_id, currency_code, calendar_code, holiday_date, holiday_name) VALUES
    ('80000000-0000-4000-8000-000000000001', 'VND', 'VN',     DATE '2026-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000002', 'VND', 'VN',     DATE '2026-04-30', 'Reunification Day'),
    ('80000000-0000-4000-8000-000000000003', 'VND', 'VN',     DATE '2026-05-01', 'International Labor Day'),
    ('80000000-0000-4000-8000-000000000004', 'VND', 'VN',     DATE '2026-09-02', 'Vietnam National Day'),
    ('80000000-0000-4000-8000-000000000005', 'VND', 'VN',     DATE '2027-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000006', 'USD', 'US',     DATE '2026-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000007', 'USD', 'US',     DATE '2026-07-03', 'Independence Day Observed'),
    ('80000000-0000-4000-8000-000000000008', 'USD', 'US',     DATE '2026-11-26', 'Thanksgiving Day'),
    ('80000000-0000-4000-8000-000000000009', 'USD', 'US',     DATE '2026-12-25', 'Christmas Day'),
    ('80000000-0000-4000-8000-000000000010', 'USD', 'US',     DATE '2027-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000011', 'EUR', 'TARGET', DATE '2026-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000012', 'EUR', 'TARGET', DATE '2026-05-01', 'Labour Day'),
    ('80000000-0000-4000-8000-000000000013', 'EUR', 'TARGET', DATE '2026-12-25', 'Christmas Day'),
    ('80000000-0000-4000-8000-000000000014', 'EUR', 'TARGET', DATE '2027-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000015', 'JPY', 'JP',     DATE '2026-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000016', 'JPY', 'JP',     DATE '2026-12-31', 'Bank Holiday'),
    ('80000000-0000-4000-8000-000000000017', 'JPY', 'JP',     DATE '2027-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000018', 'CAD', 'CA',     DATE '2026-01-01', 'New Year Day'),
    ('80000000-0000-4000-8000-000000000019', 'CAD', 'CA',     DATE '2026-07-01', 'Canada Day'),
    ('80000000-0000-4000-8000-000000000020', 'CAD', 'CA',     DATE '2026-12-25', 'Christmas Day'),
    ('80000000-0000-4000-8000-000000000021', 'CAD', 'CA',     DATE '2027-01-01', 'New Year Day');

-- Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        GRANT SELECT ON TABLE currencies, currency_pairs, counterparties, holiday_calendars TO tfx_app;
        GRANT SELECT, UPDATE ON TABLE books TO tfx_app;
    END IF;
END $$;
