-- 晨溪 ERP · 计划域 V2：OTB 预算补 2027-01/02 账期（跨年后新账期额度）。
INSERT INTO sc_cxky_otb_budget (budget_id, period, category, budget_amount, used_amount, currency, status, created_at)
VALUES
('otb-2027-01', '2027-01', 'ALL', 5000000.00, 0, 'CNY', 'ACTIVE', NOW()),
('otb-2027-02', '2027-02', 'ALL', 5000000.00, 0, 'CNY', 'ACTIVE', NOW());
