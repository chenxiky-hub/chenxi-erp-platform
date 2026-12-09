-- 演示种子数据：表由 JPA ddl-auto 创建，这里只插入。
-- 注意 Spring Boot 3 + Hibernate 6 下 data.sql 默认在 JPA 建表后执行（需 defer，见 yml 注释）。
INSERT INTO sc_cxky_identity (identity_id, id_type, name, mobile, org_id, dept_id, status)
VALUES ('id-demo-employee', 'EMPLOYEE', '测试员工', '13800000000', 'org-demo', 'dept-01', 'ACTIVE');

INSERT INTO sc_cxky_idp_binding (binding_id, identity_id, idp_type, external_id, external_org_id)
VALUES ('b-demo-emp', 'id-demo-employee', 'local', '13800000000', 'org-demo');

INSERT INTO sc_cxky_access_grant (grant_id, identity_id, data_scope, operations, field_policy, purpose, expire_at, source)
VALUES ('g-demo-emp', 'id-demo-employee', 'DEPT', 'read,write', 'full', 'business', NULL, 'seed');
