-- V23 keeps the CSV-derived Chinese demo fund names/data from V22, while restoring
-- enough low/medium demo risk tiers for client suitability and E2E acceptance flows.

UPDATE fund
SET risk_level = CASE fund_code
    WHEN 'DEMO_FUND_004' THEN 3
    WHEN 'DEMO_FUND_005' THEN 3
    WHEN 'DEMO_FUND_006' THEN 3
    WHEN 'DEMO_FUND_011' THEN 3
    WHEN 'DEMO_FUND_012' THEN 2
    WHEN 'DEMO_FUND_013' THEN 3
    ELSE risk_level
END
WHERE fund_code IN (
    'DEMO_FUND_004',
    'DEMO_FUND_005',
    'DEMO_FUND_006',
    'DEMO_FUND_011',
    'DEMO_FUND_012',
    'DEMO_FUND_013'
);
