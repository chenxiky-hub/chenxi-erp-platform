-- 晨溪 ERP · 菜单结构重组（生产口径）：
-- 一级「系统管理」：用户 / 角色 / 菜单 / 登录日志
-- 一级「系统设置」：字典 / 参数
-- 同步补充：用户列表/日志列表权限节点、登录日志页面菜单

-- ① 新增「系统设置」一级目录
INSERT INTO sc_cxky_menu (menu_id, parent_id, menu_name, menu_type, order_num, path, component, perms, icon, visible, status, created_at) VALUES
('menu-settings', '0', '系统设置', 'M', 2, 'settings', NULL, NULL, 'tool', TRUE, 'ACTIVE', NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name);

-- ② 字典/参数挪到「系统设置」下
UPDATE sc_cxky_menu SET parent_id = 'menu-settings', order_num = 1 WHERE menu_id = 'menu-system-dict';
UPDATE sc_cxky_menu SET parent_id = 'menu-settings', order_num = 2 WHERE menu_id = 'menu-system-config';

-- ③ 登录日志页面（挂在系统管理下）
INSERT INTO sc_cxky_menu (menu_id, parent_id, menu_name, menu_type, order_num, path, component, perms, icon, visible, status, created_at) VALUES
('menu-system-log', 'menu-system', '登录日志', 'C', 6, 'login-logs', 'system/LoginLogs', NULL, 'file-text', TRUE, 'ACTIVE', NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name);

-- ④ 权限节点补齐：用户列表查询 + 日志列表
INSERT INTO sc_cxky_menu (menu_id, parent_id, menu_name, menu_type, order_num, path, component, perms, icon, visible, status, created_at) VALUES
('menu-user-list', 'menu-system-user', '用户列表', 'F', 0, NULL, NULL, 'system:user:list', NULL, TRUE, 'ACTIVE', NOW()),
('menu-log-list', 'menu-system-log', '日志查询', 'F', 1, NULL, NULL, 'system:log:list', NULL, TRUE, 'ACTIVE', NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name);

-- ⑤ admin 角色补挂新节点
INSERT IGNORE INTO sc_cxky_role_menu (role_id, menu_id, granted_at)
SELECT 'role-admin', menu_id, NOW() FROM sc_cxky_menu
WHERE menu_id IN ('menu-settings', 'menu-system-log', 'menu-user-list', 'menu-log-list');

-- ⑥ 系统管理目录排序（一级位置 1）
UPDATE sc_cxky_menu SET order_num = 1 WHERE menu_id = 'menu-system';
