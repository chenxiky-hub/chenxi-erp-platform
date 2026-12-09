# 晨溪 ERP（erp-platform）· 面向中小跨境电商的可组合 ERP

[![License: Apache-2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
![Java](https://img.shields.io/badge/Java-17-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2-green.svg)

> 一个从零起步的独立项目：把电商全链路按领域拆开，做成**可组合、可渐进启用、AI 原生**的 ERP 底座，服务多平台、多店铺、人少活多的中小跨境出海团队。
>
> 工程代号 `erp-platform` · 包前缀 `cn.chenxiky` · 表名前缀 `sc_cxky_` · 无任何桑椹 / suncent 遗留命名。

## 为什么做这件事

中小跨境团队和成熟大卖家的处境完全不同：

- **系统重、人却少**：传统 ERP 按大企业流程设计，模块全但实施重，十几个人的团队用不起来。
- **工具散、口径乱**：平台店铺、订单、库存、采购、物流分散在多个 SaaS，同一件事多处维护，数据对不上。
- **变化快、改不动**：平台规则和业务流程频繁变，单体系统牵一发动全身。
- **有 AI 需求、没 AI 入口**：催交、对账、异常跟踪这些高频重复劳动，缺一个能接住业务系统的 Agent。

**我们的答案不是"再做一个大而全的 ERP"，而是可组合 ERP**：按限界上下文把能力拆开，客户按需启用、按阶段演进；统一领域口径，让数据天然打通；预留 MCP / Agent 接口，让 AI 从第一天就能进业务闭环。

## 产品定位

| 维度 | 定位 |
|---|---|
| 目标客户 | 中小跨境电商卖家 / 品牌出海团队（多平台、多店铺、十到几十人） |
| 核心价值 | 轻量起步、按域启用、口径统一、AI 原生 |
| 产品边界 | 不做"一次上线全模块"的重型实施；先解决身份、主数据、采购协同，再逐步扩展到交易履约全链路 |
| 差异化 | 可组合（域可独立演进）+ 领域驱动（口径一致）+ AI 原生（Agent 复用同一套领域模型） |

## 核心设计原则

1. **按限界上下文拆分，不按功能模块拆分**：商品 / 交易 / 履约 / 库存 / 采购 / 计划 / 财务 / 物流 / 身份主数据各自成域，边界即契约。
2. **绞杀者式演进，不一次性重写**：新域以独立服务接管，旧系统逐步切流，随时可回滚。
3. **领域模型即 AI 的可复用底座**：聚合根定边界、值对象定口径、领域事件定触发点、不变量定护栏——Agent 的工具就是"读聚合 + 发事件 + 校验不变量"。
4. **读写非对称**：内部域读走中台读网关、写回 ERP 域并带 HITL；对外（MCP / 开放平台）同样按读写分层授权。
5. **身份归一 + 单一组织主源**：一个自然人一条 Identity，钉钉 / 飞书 / 本地账号只是 binding；组织架构只认一个主源，其余系统读镜像。

## 当前实现状态（第一阶段 · 身份主数据域）

已完成 IAM 域的 DDD 四层闭环，可运行验证：

- `Identity` 聚合根 + 多 `idp_binding`（一人多登录方式）+ 五维 `AccessGrant`（数据范围×操作×字段×用途×时效）
- 供应商准入与潜在供应商注册、钉钉审批联动授权、离职自动禁用与 outbox 留痕
- 本地 JWT 签发与验签（PDP / PEP 分离骨架）
- H2 内存库自包含运行，不依赖 MySQL / Redis / Nacos

其余域（商品 / 交易 / 履约 / 库存 / 采购 / 计划 / 财务 / 物流）按领域设计留有扩展位，尚未落地。

## 技术架构

```
erp-platform (parent pom)
├── erp-common          共享底座：DDD 基类(AggregateRoot/DomainEvent)、统一返回 R、统一异常
├── iam-service         身份主数据域（首个落地的域）
│   └── cn.chenxiky.iam
│       ├── domain         领域层：Identity 聚合根、IdpBinding、AccessGrant、领域事件、仓储接口
│       ├── application    应用服务：准入/钉钉审批/离职 三个用例编排
│       ├── infrastructure 基础设施：JPA 仓储实现、Outbox、JWT、Security 配置
│       └── interfaces     用户接口层：AuthController、IdentityController
└── gateway             网关骨架占位（目标：Spring Cloud Gateway + Nacos + Sentinel）
```

依赖方向：`interfaces → application → domain ← infrastructure`，领域层不依赖任何技术框架（只依赖 common 里的 DDD 抽象）。

分层结构参考 `feiniaojin/Thinking-in-DDD` 的 `ddd-archetype`（domain / application-service / infrastructure-* / user-interface-* / launcher）；本工程把基础设施子模块收进 iam-service 内部包，便于早期快速迭代。

### 领域设计的落地映射

| 领域设计 | 落地代码 |
|---|---|
| 单 Identity 多 binding | `Identity` + `IdpBinding`，`UNIQUE(idp_type, external_id)` |
| 供应商准入 / 潜在供应商注册 | `IdentityApplicationService.createPartner()` |
| 钉钉审批联动授权 | `grantByApproval()`，`source=审批单ID` 可回溯 |
| 离职自动禁用 | `disableEmployee()` → `IdentityDisabledEvent` → outbox |
| 五维授权 | `AccessGrant`（数据范围×操作×字段×用途×时效） |
| outbox + 幂等 | `OutboxRepository` + `AggregateRoot.pullEvents()` |
| PDP / PEP 分离 | `JwtTokenService`（自包含 token）+ `JwtAuthenticationFilter`（本地验签） |

> 完整目标态设计见《服务拆分与领域设计方案》，本工程是其第一步实现，但作为独立产品持续演进，不与设计文档绑定。

## 快速开始

### 环境

- JDK 17（Temurin 17.0.21.1，`D:/work-tools/jdk-17.0.21.1+2` 便携版，不动系统 JAVA_HOME）
- Maven 3.8.4（父 POM 显式声明 compiler 3.11.0 / surefire 3.2.5，因未继承 spring-boot-starter-parent）

```bash
export JAVA_HOME="/d/work-tools/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"

cd D:/work-document/person-JL/erp-platform
mvn clean install          # 首次构建
mvn -pl iam-service spring-boot:run
```

### 验证接口（默认端口 8081）

```bash
# 1) 本地登录（种子数据：13800000000）→ 拿到 JWT
curl -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"mobile":"13800000000"}'

# 2) 供应商准入审批通过 → 建账号 + 最小权限
curl -X POST http://localhost:8081/api/internal/identity/partners \
  -H 'Content-Type: application/json' \
  -d '{"name":"测试供应商","mobile":"13900000001","vendorId":"vendor-1","approvalId":"APPR-001"}'

# 3) 离职禁用（id-demo-employee）→ 改 status + 写 outbox
curl -X POST http://localhost:8081/api/internal/identity/id-demo-employee/disable
```

H2 控制台：`http://localhost:8081/h2-console`，JDBC URL `jdbc:h2:mem:iamdb`，用户 `sa`，密码空。可查 `sc_cxky_identity` / `sc_cxky_idp_binding` / `sc_cxky_access_grant` / `sc_cxky_outbox` 四张表。

### 测试

```bash
mvn test
```

验证领域不变量：未审批无交易权限、离职幂等发事件、绑定不重复、过期授权失效、审计只读（IdentityTest 5 个用例）。

### 构建验证结果（2026-12-09 实测）

- `mvn clean package -DskipTests` → BUILD SUCCESS，iam-service / gateway 均产出可执行 fat jar（含 BOOT-INF）。
- `mvn test` → Tests run: 5, Failures: 0, Errors: 0。
- 启动 `java -jar iam-service-0.0.1-SNAPSHOT.jar --server.port=18080` → `Started IamApplication in ~8.7s`，H2 种子数据落库正常。

> 构建过程修复的工程问题：compiler 插件默认 3.1 不支持 record → 显式 3.11.0；surefire 默认 2.12.4 不跑 JUnit5 → 显式 3.2.5；Spring Boot 未继承 starter-parent 时 repackage goal 不会自动绑定 → 子模块显式声明 execution；JPA 枚举默认映射 TINYINT 与 data.sql 字符串值冲突 → 加 `@Enumerated(EnumType.STRING)`；Outbox 派生查询方法参数不匹配 → 改 `@Query`。

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)：可自由用于商业用途、可修改、可闭源分发，只需保留版权与协议声明，并附带明确的专利授权。详见仓库根目录 `LICENSE`。

## 演进路线（Roadmap）

| 阶段 | 内容 | 状态 |
|---|---|---|
| 一 · 身份与主数据 | IAM 域 DDD 骨架、多 binding、五维授权、准入 / 离职、outbox、本地 JWT | ✅ 已落地 |
| 二 · 认证与治理入口 | 钉钉 / 飞书 OIDC + PKCE、审批回调（验签 + 幂等）、离职定时对账、网关 JWT 验签 | 规划中 |
| 三 · 采购与供应链协同 | 采购域、供应商门户、履约与物流域首批能力，接入 Agent（采购跟单 / 异常跟踪） | 规划中 |
| 四 · 交易与库存全链路 | 商品 / 交易 / 库存 / 计划 / 财务域，读写分离、中台读网关、MCP Tool Provider | 规划中 |
| 五 · 平台化 | 多租户、开放平台、可组合装配、计费与成本计量 | 规划中 |

**当前阶段的真实边界**（不要当成已交付）：

- 登录是本地签发 JWT，尚未接钉钉 / 飞书 OIDC 授权码 + PKCE（配置位在 `application.yml` 注释里留出）。
- 网关是骨架占位，尚未接入 Spring Cloud Gateway + Nacos + Sentinel。
- 钉钉审批回调、离职定时对账尚未实现，只落地了接收后的领域逻辑（事件 → outbox）。
- 基础设施用 H2 + 本地 JWT 自包含，尚未接生产中间件；这是可运行的早期版本，不是生产系统。
