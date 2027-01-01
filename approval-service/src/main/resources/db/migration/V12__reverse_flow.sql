-- 逆向域审批流配置（REVERSE 链）：页面可改、即时生效。
-- 退款/赔偿涉资，一律 manager 主管审；大额可在页面调档。
INSERT INTO sc_cxky_approval_flow_config (config_id, biz_type, biz_name, ticket_prefix, tiers_json, enabled, remark, created_at) VALUES
('afc-reverse', 'REVERSE', '逆向单', 'APPR-REV',
 '[{"maxAmount":1000,"chain":[]},{"maxAmount":999999999,"chain":["manager"]}]',
 1, '逆向（退货/换货/补发/索赔）：1k 免审，以上主管审；页面可调档', NOW())
ON DUPLICATE KEY UPDATE biz_name = VALUES(biz_name), ticket_prefix = VALUES(ticket_prefix),
 tiers_json = VALUES(tiers_json), enabled = VALUES(enabled), remark = VALUES(remark);
