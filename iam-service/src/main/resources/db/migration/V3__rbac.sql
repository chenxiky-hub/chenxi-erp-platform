-- 晨溪 ERP · RBAC 基建：角色 / 菜单 / 授权关联 / 字典 / 参数。
-- 参考 suncent-client（若依风格）领域口径，按本项目 sc_cxky_ 前缀落地。
-- 兼容 H2(MODE=MySQL) 与 MySQL 8。

-- ① 角色
CREATE TABLE sc_cxky_role (
    role_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    role_code   VARCHAR(64) NOT NULL,
    role_name   VARCHAR(64) NOT NULL,
    role_sort   INT NOT NULL DEFAULT 0,
    status      VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    remark      VARCHAR(255),
    built_in    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP,
    CONSTRAINT uk_cxky_role_code UNIQUE (role_code)
);

-- ② 菜单（含按钮权限节点）
CREATE TABLE sc_cxky_menu (
    menu_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    parent_id   VARCHAR(64) NOT NULL DEFAULT '0',
    menu_name   VARCHAR(64) NOT NULL,
    menu_type   CHAR(1) NOT NULL,          -- M目录 C菜单 F按钮
    order_num   INT NOT NULL DEFAULT 0,
    path        VARCHAR(255),              -- 路由地址
    component   VARCHAR(255),              -- 组件路径（前端）
    perms       VARCHAR(128),              -- 权限标识，如 system:user:add
    icon        VARCHAR(64),
    visible     BOOLEAN NOT NULL DEFAULT TRUE,
    status      VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP
);
CREATE INDEX idx_cxky_menu_parent ON sc_cxky_menu(parent_id);

-- ③ 角色-菜单授权
CREATE TABLE sc_cxky_role_menu (
    role_id     VARCHAR(64) NOT NULL,
    menu_id     VARCHAR(64) NOT NULL,
    granted_at  TIMESTAMP,
    PRIMARY KEY (role_id, menu_id)
);

-- ④ 用户-角色分配
CREATE TABLE sc_cxky_user_role (
    identity_id VARCHAR(64) NOT NULL,
    role_id     VARCHAR(64) NOT NULL,
    granted_at  TIMESTAMP,
    PRIMARY KEY (identity_id, role_id)
);
CREATE INDEX idx_cxky_user_role_role ON sc_cxky_user_role(role_id);

-- ⑤ 字典类型
CREATE TABLE sc_cxky_dict_type (
    dict_type   VARCHAR(64) NOT NULL PRIMARY KEY,
    dict_name   VARCHAR(64) NOT NULL,
    status      VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    remark      VARCHAR(255),
    updated_at  TIMESTAMP
);

-- ⑥ 字典数据
CREATE TABLE sc_cxky_dict_data (
    dict_code   VARCHAR(64) NOT NULL PRIMARY KEY,
    dict_type   VARCHAR(64) NOT NULL,
    dict_label  VARCHAR(64) NOT NULL,
    dict_value  VARCHAR(64) NOT NULL,
    order_num   INT NOT NULL DEFAULT 0,
    is_default  BOOLEAN NOT NULL DEFAULT FALSE,
    status      VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    remark      VARCHAR(255)
);
CREATE INDEX idx_cxky_dict_data_type ON sc_cxky_dict_data(dict_type);
-- 同一类型下 value 唯一（H2 与 MySQL 8 均支持的写法）
CREATE UNIQUE INDEX uk_cxky_dict_type_value ON sc_cxky_dict_data(dict_type, dict_value);

-- ⑦ 系统参数
CREATE TABLE sc_cxky_config (
    config_key  VARCHAR(64) NOT NULL PRIMARY KEY,
    config_name VARCHAR(64) NOT NULL,
    config_value VARCHAR(255) NOT NULL,
    built_in    BOOLEAN NOT NULL DEFAULT FALSE,
    remark      VARCHAR(255),
    updated_at  TIMESTAMP
);
