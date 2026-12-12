-- 晨溪 ERP · 采购域菜单与权限节点（挂到 iam 菜单树）。
-- 采购管理一级目录 + PO 管理页 + 六个操作权限节点；admin 挂全部。

INSERT INTO sc_cxky_menu (menu_id, parent_id, menu_name, menu_type, order_num, path, component, perms, icon, visible, status, created_at) VALUES
('menu-procurement', '0', '采购管理', 'M', 3, 'procurement', NULL, NULL, 'shopping-cart', TRUE, 'ACTIVE', NOW()),
('menu-po', 'menu-procurement', '采购单管理', 'C', 1, 'po', 'procurement/PoList', NULL, 'file-text', TRUE, 'ACTIVE', NOW()),
('menu-po-list',    'menu-po', 'PO 列表',   'F', 1, NULL, NULL, 'procurement:po:list',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-add',     'menu-po', 'PO 新建',   'F', 2, NULL, NULL, 'procurement:po:add',     NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-edit',    'menu-po', 'PO 编辑',   'F', 3, NULL, NULL, 'procurement:po:edit',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-approve', 'menu-po', 'PO 审批',   'F', 4, NULL, NULL, 'procurement:po:approve', NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-issue',   'menu-po', 'PO 下推',   'F', 5, NULL, NULL, 'procurement:po:issue',   NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-receive', 'menu-po', 'PO 收货',   'F', 6, NULL, NULL, 'procurement:po:receive', NULL, TRUE, 'ACTIVE', NOW()),
('menu-po-settle',  'menu-po', 'PO 结算',   'F', 7, NULL, NULL, 'procurement:po:settle',  NULL, TRUE, 'ACTIVE', NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name);

-- admin 角色挂采购域全部节点
INSERT IGNORE INTO sc_cxky_role_menu (role_id, menu_id, granted_at)
SELECT 'role-admin', menu_id, NOW() FROM sc_cxky_menu
WHERE menu_id LIKE 'menu-po%' OR menu_id = 'menu-procurement';
