-- 演示种子数据：表由 Flyway 建好后执行（sql.init 在 Flyway 之后）。
-- dev（H2）自包含演示环境：身份 + 凭据绑定 + 访问授权 + RBAC 全套。

-- ① 演示身份
INSERT INTO sc_cxky_identity (identity_id, id_type, name, mobile, org_id, dept_id, status)
VALUES ('id-demo-employee', 'EMPLOYEE', '测试员工', '13800000000', 'org-demo', 'dept-01', 'ACTIVE');

INSERT INTO sc_cxky_idp_binding (binding_id, identity_id, idp_type, external_id, external_org_id)
VALUES ('b-demo-emp', 'id-demo-employee', 'local', '13800000000', 'org-demo');

INSERT INTO sc_cxky_access_grant (grant_id, identity_id, data_scope, operations, field_policy, purpose, expire_at, source)
VALUES ('g-demo-emp', 'id-demo-employee', 'DEPT', 'read,write', 'full', 'business', NULL, 'seed');

-- ② 内置角色（admin 超级管理员）
INSERT INTO sc_cxky_role (role_id, role_code, role_name, role_sort, status, remark, built_in, created_at)
VALUES ('role-admin', 'admin', '超级管理员', 1, 'ACTIVE', '内置角色，拥有全部权限', TRUE, NOW());

-- ③ admin 挂全部菜单（含按钮节点，登录后 permissions 进 JWT）
-- V5 迁移已给 role-admin 挂过 4 个节点，这里 MERGE 幂等补齐其余
MERGE INTO sc_cxky_role_menu (role_id, menu_id, granted_at)
KEY (role_id, menu_id)
SELECT 'role-admin', menu_id, NOW() FROM sc_cxky_menu;

-- ④ 演示账号挂 admin 角色
INSERT INTO sc_cxky_user_role (identity_id, role_id, granted_at)
VALUES ('id-demo-employee', 'role-admin', NOW());

-- ⑤ 示例字典
INSERT INTO sc_cxky_dict_type (dict_type, dict_name, status, remark, updated_at) VALUES
('order_status', '订单状态', 'ACTIVE', '采购/销售订单通用状态', NOW()),
('currency',     '币种',     'ACTIVE', '跨境多币种口径', NOW());

INSERT INTO sc_cxky_dict_data (dict_code, dict_type, dict_label, dict_value, order_num, is_default, status, remark) VALUES
('dict-os-10', 'order_status', '待付款', 'PENDING_PAYMENT', 10, FALSE, 'ACTIVE', NULL),
('dict-os-20', 'order_status', '已付款', 'PAID',             20, TRUE,  'ACTIVE', NULL),
('dict-os-30', 'order_status', '已发货', 'SHIPPED',          30, FALSE, 'ACTIVE', NULL),
('dict-os-40', 'order_status', '已完成', 'COMPLETED',        40, FALSE, 'ACTIVE', NULL),
('dict-os-90', 'order_status', '已取消', 'CANCELLED',        90, FALSE, 'ACTIVE', NULL),
('dict-cur-1', 'currency', '人民币', 'CNY', 1, TRUE,  'ACTIVE', NULL),
('dict-cur-2', 'currency', '美元',   'USD', 2, FALSE, 'ACTIVE', NULL),
('dict-cur-3', 'currency', '欧元',   'EUR', 3, FALSE, 'ACTIVE', NULL),
('dict-cur-4', 'currency', '日元',   'JPY', 4, FALSE, 'ACTIVE', NULL);

-- ⑥ 内置参数
INSERT INTO sc_cxky_config (config_key, config_name, config_value, built_in, remark, updated_at) VALUES
('sys.title',              '系统名称',   '晨溪 ERP',   TRUE,  '页面标题与品牌展示', NOW()),
('sys.password.min-length','密码最小长度', '6',        TRUE,  '创建用户/改密时的校验下限', NOW()),
('sys.user.init-password', '初始密码模板', 'cx@123456', FALSE, '新建用户未指定密码时的默认值', NOW());
