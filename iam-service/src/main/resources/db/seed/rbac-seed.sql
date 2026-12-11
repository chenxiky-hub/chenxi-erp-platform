-- ① 内置角色
INSERT INTO sc_cxky_role (role_id, role_code, role_name, role_sort, status, remark, built_in, created_at)
VALUES ('role-admin', 'admin', '超级管理员', 1, 'ACTIVE', '内置角色，拥有全部权限', TRUE, NOW())
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

-- ② 菜单树：系统管理（目录）→ 五个管理页 + 按钮权限
INSERT INTO sc_cxky_menu (menu_id, parent_id, menu_name, menu_type, order_num, path, component, perms, icon, visible, status, created_at) VALUES
('menu-system',    '0',               '系统管理', 'M', 1, 'system',  NULL,                      NULL,                 'setting', TRUE, 'ACTIVE', NOW()),
('menu-system-user',   'menu-system', '用户管理', 'C', 1, 'user',    'system/UserManagement',   NULL,                 'user',     TRUE, 'ACTIVE', NOW()),
('menu-system-role',   'menu-system', '角色管理', 'C', 2, 'role',    'system/RoleManagement',   NULL,                 'peoples',  TRUE, 'ACTIVE', NOW()),
('menu-system-menu',   'menu-system', '菜单管理', 'C', 3, 'menu',    'system/MenuManagement',   NULL,                 'tree',     TRUE, 'ACTIVE', NOW()),
('menu-system-dict',   'menu-system', '字典管理', 'C', 4, 'dict',    'system/DictManagement',   NULL,                 'dict',     TRUE, 'ACTIVE', NOW()),
('menu-system-config', 'menu-system', '参数设置', 'C', 5, 'config',  'system/ConfigManagement', NULL,                 'edit',     TRUE, 'ACTIVE', NOW()),
('menu-user-add',    'menu-system-user',   '用户新增', 'F', 1, NULL, NULL, 'system:user:add',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-user-edit',   'menu-system-user',   '用户编辑', 'F', 2, NULL, NULL, 'system:user:edit',   NULL, TRUE, 'ACTIVE', NOW()),
('menu-user-del',    'menu-system-user',   '用户删除', 'F', 3, NULL, NULL, 'system:user:remove', NULL, TRUE, 'ACTIVE', NOW()),
('menu-role-add',    'menu-system-role',   '角色新增', 'F', 1, NULL, NULL, 'system:role:add',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-role-edit',   'menu-system-role',   '角色编辑', 'F', 2, NULL, NULL, 'system:role:edit',   NULL, TRUE, 'ACTIVE', NOW()),
('menu-role-grant',  'menu-system-role',   '角色授权', 'F', 3, NULL, NULL, 'system:role:grant',  NULL, TRUE, 'ACTIVE', NOW()),
('menu-menu-add',    'menu-system-menu',   '菜单新增', 'F', 1, NULL, NULL, 'system:menu:add',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-menu-edit',   'menu-system-menu',   '菜单编辑', 'F', 2, NULL, NULL, 'system:menu:edit',   NULL, TRUE, 'ACTIVE', NOW()),
('menu-dict-add',    'menu-system-dict',   '字典新增', 'F', 1, NULL, NULL, 'system:dict:add',    NULL, TRUE, 'ACTIVE', NOW()),
('menu-dict-edit',   'menu-system-dict',   '字典编辑', 'F', 2, NULL, NULL, 'system:dict:edit',   NULL, TRUE, 'ACTIVE', NOW()),
('menu-config-edit', 'menu-system-config', '参数编辑', 'F', 1, NULL, NULL, 'system:config:edit', NULL, TRUE, 'ACTIVE', NOW())
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name);

-- ③ admin 角色挂全部菜单
INSERT IGNORE INTO sc_cxky_role_menu (role_id, menu_id, granted_at)
SELECT 'role-admin', menu_id, NOW() FROM sc_cxky_menu;

-- ④ 演示账号挂 admin 角色
INSERT IGNORE INTO sc_cxky_user_role (identity_id, role_id, granted_at)
VALUES ('id-demo-employee', 'role-admin', NOW());

-- ⑤ 示例字典
INSERT INTO sc_cxky_dict_type (dict_type, dict_name, status, remark, updated_at) VALUES
('order_status', '订单状态', 'ACTIVE', '采购/销售订单通用状态', NOW()),
('currency',     '币种',     'ACTIVE', '跨境多币种口径', NOW())
ON DUPLICATE KEY UPDATE dict_name = VALUES(dict_name);

INSERT INTO sc_cxky_dict_data (dict_code, dict_type, dict_label, dict_value, order_num, is_default, status, remark) VALUES
('dict-os-10', 'order_status', '待付款', 'PENDING_PAYMENT', 10, FALSE, 'ACTIVE', NULL),
('dict-os-20', 'order_status', '已付款', 'PAID',             20, TRUE,  'ACTIVE', NULL),
('dict-os-30', 'order_status', '已发货', 'SHIPPED',          30, FALSE, 'ACTIVE', NULL),
('dict-os-40', 'order_status', '已完成', 'COMPLETED',        40, FALSE, 'ACTIVE', NULL),
('dict-os-90', 'order_status', '已取消', 'CANCELLED',        90, FALSE, 'ACTIVE', NULL),
('dict-cur-1', 'currency', '人民币', 'CNY', 1, TRUE,  'ACTIVE', NULL),
('dict-cur-2', 'currency', '美元',   'USD', 2, FALSE, 'ACTIVE', NULL),
('dict-cur-3', 'currency', '欧元',   'EUR', 3, FALSE, 'ACTIVE', NULL),
('dict-cur-4', 'currency', '日元',   'JPY', 4, FALSE, 'ACTIVE', NULL)
ON DUPLICATE KEY UPDATE dict_label = VALUES(dict_label);

-- ⑥ 内置参数
INSERT INTO sc_cxky_config (config_key, config_name, config_value, built_in, remark, updated_at) VALUES
('sys.title',              '系统名称',   '晨溪 ERP',   TRUE,  '页面标题与品牌展示', NOW()),
('sys.password.min-length','密码最小长度', '6',        TRUE,  '创建用户/改密时的校验下限', NOW()),
('sys.user.init-password', '初始密码模板', 'cx@123456', FALSE, '新建用户未指定密码时的默认值', NOW())
ON DUPLICATE KEY UPDATE config_value = VALUES(config_value);
