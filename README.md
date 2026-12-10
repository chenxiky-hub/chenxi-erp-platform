# 晨溪 ERP（erp-platform）· 面向中小跨境电商的可组合 ERP

[![License: Apache-2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
![Java](https://img.shields.io/badge/Java-17-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2-green.svg)
![MyBatis-Plus](https://img.shields.io/badge/MyBatis--Plus-3.5-blue.svg)
![MySQL](https://img.shields.io/badge/MySQL-8.0-00758F.svg)
![Redis](https://img.shields.io/badge/Redis-7.x-DC382D.svg)

> 把电商全链路按领域拆开，做成**可组合、可渐进启用、AI 原生**的 ERP 底座，服务多平台、多店铺、人少活多的中小跨境出海团队。
>
> 工程代号 `erp-platform`。
>
> **配套前端**：[chenxi-erp-platform-web](https://github.com/chenxiky-hub/chenxi-erp-platform-web)（Vue 3 + ant-design-vue 管理控制台），本地开发地址 `http://localhost:5174`。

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

## 当前实现状态（第一阶段 · 身份主数据域 + 认证入口 + 基础设施）

已完成 IAM 域的 DDD 四层闭环、生产级基础设施与四种登录方式，可运行验证：

**领域**
- `Identity` 聚合根 + 多 `idp_binding`（一人多登录方式）+ 五维 `AccessGrant`（数据范围×操作×字段×用途×时效）
- `UserCredential` 账号密码凭证、`SmsCode` 验证码值对象（有效期/尝试次数/一次性消费）
- 供应商准入、钉钉审批联动授权、离职禁用、JIT 建账号（第三方首次登录自动开户，最小权限起手）

**认证**（本轮）
- **四种登录**：账号密码（BCrypt）/ 手机验证码（60s 重发保护 + 5 次尝试上限 + 一次性消费）/ 飞书 OAuth2 / 钉钉 OAuth2
- `idp.mode=mock|real` 全局开关，与 Spring profile 解耦：mock 免企业凭证跑通全链路；real 走真实授权页（`state` 防 CSRF + 一次性消费）与真实 token/user_info 接口
- 第三方 `IdpClient` 防腐层：`union_id` 归一，同一用户跨应用/跨渠道不重复建号
- 用户模块：列表 / 详情 / 新建 / 编辑 / 改密 / 停用启用；改密与停用即时撤销旧 token
- 统一 JWT 签发，下游不感知登录方式差异

**通讯录同步**（本轮）
- `IdpDirectoryClient` 防腐层：飞书 `contact/v3/users/find_by_department`、钉钉 `contact/users`，分页拉取后归一为 `IdpProfile`
- `UserSyncApplicationService` 按 `(provider, unionId)` 幂等 upsert：新建走 JIT 最小权限，已有只对齐姓名/手机号/部门，不动状态与已有授权
- 手动端点 `POST /api/users/sync/{feishu|dingtalk}` 始终可用；定时任务由 `idp.sync.enabled` 控制，默认关闭

**基础设施**
- 持久化：**MyBatis-Plus 3.5 + MySQL 8**（dev 默认 H2 自包含），Flyway 管理 schema 迁移（V1 身份 / V2 凭证）
- 缓存：**Redis**（prod）/ 内存实现（dev）双实现——token 撤销名单 + 短信验证码（原生 TTL）
- 可靠性：**Outbox 投递器 + 离职定时对账**，落实"事件求时效、定时求可靠"
- 网关：**Spring Cloud Gateway** 统一 JWT 验签 + 路由 + CORS + QPS 限流，登录端点白名单
- 多环境 profile：`SPRING_PROFILES_ACTIVE=dev|prod` 切换，敏感配置走环境变量

其余业务域（商品 / 交易 / 履约 / 库存 / 采购 / 计划 / 财务 / 物流）按领域设计留有扩展位，尚未落地。

## 技术架构

```
erp-platform (parent pom)
├── erp-common          共享底座：DDD 基类(AggregateRoot/DomainEvent)、统一返回 R、统一异常
├── iam-service         身份主数据域（首个落地的域）
│   └── cn.chenxiky.iam
│       ├── domain         领域层：Identity 聚合根、IdpBinding、AccessGrant、UserCredential、SmsCode、领域事件、仓储接口
│       ├── application    应用服务：AuthApplicationService(四种登录+授权页)、UserApplicationService(用户CRUD)、UserSyncApplicationService(通讯录同步)、准入/审批/离职/JIT 用例编排
│       ├── infrastructure 基础设施：MyBatis-Plus 仓储、Redis/内存缓存(黑名单+验证码+OAuth state)、IdP 与 Directory 客户端(mock/http)、短信发送器、Idp 同步调度、Outbox 投递器、离职对账、JWT/Security
│       └── interfaces     用户接口层：AuthController、UserController、IdentityController、IdpSyncController
└── gateway             统一网关：Spring Cloud Gateway + JWT 验签 + 路由 + CORS + 限流
```

依赖方向：`interfaces → application → domain ← infrastructure`，领域层不依赖任何技术框架（只依赖 common 里的 DDD 抽象）。

分层结构参考 `feiniaojin/Thinking-in-DDD` 的 `ddd-archetype`（domain / application-service / infrastructure-* / user-interface-* / launcher）；本工程把基础设施子模块收进 iam-service 内部包，便于早期快速迭代。

### 领域设计的落地映射

| 领域设计 | 落地代码 |
|---|---|
| 单 Identity 多 binding | `Identity` + `IdpBinding`，`UNIQUE(idp_type, external_id)` |
| 供应商准入 / 潜在供应商注册 | `IdentityApplicationService.createPartner()` |
| 钉钉审批联动授权 | `grantByApproval()`，`source=审批单ID` 可回溯 |
| 离职自动禁用 | `disableEmployee()` → 即时写 token 黑名单 + `IdentityDisabledEvent` → outbox |
| 五维授权 | `AccessGrant`（数据范围×操作×字段×用途×时效） |
| outbox + 幂等 | `OutboxRepository` + `AggregateRoot.pullEvents()` + `OutboxDispatcher` 定时投递 |
| 定时对账兜底 | `OffboardingReconciler` 比对 HR 主源差异，统一走 `disableEmployee()` |
| PDP / PEP 分离 | `JwtTokenService`（自包含 token）+ `JwtAuthenticationFilter` + 网关 `JwtAuthGlobalFilter` |
| token 即时撤销 | `TokenBlacklist`（Redis prod / 内存 dev），按 jti 与 identity 失效时间双维度 |
| 持久化 | MyBatis-Plus `BaseMapper` + LambdaQueryWrapper，领域仓储接口不变 |

## 快速开始

### 环境

- JDK 17+
- Maven 3.8+

```bash
git clone https://github.com/chenxiky-hub/chenxi-erp-platform.git
cd chenxi-erp-platform
mvn clean install                                   # 首次构建
mvn -pl iam-service spring-boot:run                 # dev profile（H2 自包含，默认）
```

**生产模式**（MySQL + Redis，需先准备中间件与库）：
```bash
SPRING_PROFILES_ACTIVE=prod \
DB_URL='jdbc:mysql://host:3306/chenxi_erp?...' DB_USER=xxx DB_PASSWORD=xxx \
REDIS_HOST=xxx JWT_SECRET='<BASE64 密钥>' \
mvn -pl iam-service spring-boot:run
```
Flyway 会在启动时自动执行 `db/migration/V1__init.sql` 建表。

**网关**（可选，统一入口，默认 8080）：
```bash
mvn -pl gateway spring-boot:run
# 路由：/api/** → iam-service(18080)；登录接口白名单，其余需 Bearer JWT
```

### 验证接口（默认端口 18080）

**四种登录**（全部返回统一的 `{token, identityId, loginName, idType, status, expiresIn}`）：

```bash
# ① 账号密码（种子账号 13800000000 / 123456）
curl -X POST http://localhost:18080/api/auth/login/password \
  -H 'Content-Type: application/json' -d '{"username":"13800000000","password":"123456"}'

# ② 手机验证码：先下发（dev 响应里直接透出 devCode），再登录；新手机号自动注册
curl -X POST http://localhost:18080/api/auth/sms/send \
  -H 'Content-Type: application/json' -d '{"mobile":"13988887777"}'
curl -X POST http://localhost:18080/api/auth/login/sms \
  -H 'Content-Type: application/json' -d '{"mobile":"13988887777","code":"<devCode>"}'

# ③ 飞书 / ④ 钉钉（dev 授权码即模拟 unionId，如 feishu-u-001 / dingtalk-u-001）
curl -X POST http://localhost:18080/api/auth/login/feishu  -H 'Content-Type: application/json' -d '{"code":"feishu-u-001"}'
curl -X POST http://localhost:18080/api/auth/login/dingtalk -H 'Content-Type: application/json' -d '{"code":"dingtalk-u-001"}'
```

**真实 OAuth2 授权**（`idp.mode=real`）：

```bash
# 模式探测（不生成 state）
curl http://localhost:18080/api/auth/mode

# 下发授权页：返回 {mode, authorizeUrl, state, expiresIn}，前端跳转 authorizeUrl
curl "http://localhost:18080/api/auth/authorize-url/feishu?redirectUri=https://your-domain.com/auth/callback"

# 回调页把 code 与 state 一起 POST 回来；后端校验 state 并一次性消费（防 CSRF / 重放）
curl -X POST http://localhost:18080/api/auth/login/feishu \
  -H 'Content-Type: application/json' -d '{"code":"<回调code>","state":"<上一步state>"}'
```

**通讯录同步**（需 Bearer token，返回 `{provider, mode, total, created, updated, skipped}`）：

```bash
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:18080/api/users/sync/feishu
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:18080/api/users/sync/dingtalk
```

**用户模块**（需带 Bearer token）：

```bash
TOKEN=<上面登录返回的 token>
curl -H "Authorization: Bearer $TOKEN" http://localhost:18080/api/users
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:18080/api/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"张三","username":"zhangsan","password":"pass123456","mobile":"13611112222","idType":"EMPLOYEE"}'
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:18080/api/users/<identityId>/disable
```

**IAM 用例**：

```bash
# 供应商准入审批通过 → 建账号 + 最小权限
curl -X POST http://localhost:18080/api/internal/identity/partners \
  -H 'Content-Type: application/json' \
  -d '{"name":"测试供应商","mobile":"13900000001","vendorId":"vendor-1","approvalId":"APPR-001"}'

# 离职禁用（id-demo-employee）→ 改 status + 写 outbox + 旧 token 即时失效
curl -X POST http://localhost:18080/api/internal/identity/id-demo-employee/disable
```

H2 控制台：`http://localhost:18080/h2-console`，JDBC URL `jdbc:h2:mem:iamdb`，用户 `sa`，密码空。可查 `sc_cxky_identity` / `sc_cxky_idp_binding` / `sc_cxky_access_grant` / `sc_cxky_outbox` / `sc_cxky_user_credential` 五张表。

### 真实飞书 / 钉钉接入

代码链路已完整，`IDP_MODE=real` 即切换到真实 OAuth2 与通讯录 API。最后一步需要你在两家开放平台创建应用并注入配置：

| 渠道 | 需要提供的环境变量 | 开放平台侧配置 |
|---|---|---|
| 飞书 | `FEISHU_APP_ID`、`FEISHU_APP_SECRET`、`FEISHU_REDIRECT_URI` | 自建应用 → 凭据与基础信息；安全设置登记重定向 URL；开通「获取用户基本信息」与通讯录读权限 |
| 钉钉 | `DINGTALK_APP_KEY`、`DINGTALK_APP_SECRET`、`DINGTALK_REDIRECT_URI` | 应用详情 → AppKey / AppSecret；配置回调域名；开通登录用户信息与通讯录部门成员读权限 |
| 通用 | `IDP_MODE=real` | 前端 `VITE_IDP_REDIRECT_URI` 与后端 `*_REDIRECT_URI` 保持一致 |

**关键约束**：回调地址必须**公网可达**且已在开放平台登记。本地 `http://localhost:5174/auth/callback` 无法被飞书 / 钉钉直接回调，需内网穿透（cpolar / ngrok 等）或部署到公网域名；把穿透后的地址同时写进后端 `*_REDIRECT_URI` 与前端 `VITE_IDP_REDIRECT_URI`。前端回调页为 `/auth/callback`，会比对 `state` 后把 `code + state` 提交给后端。

通讯录同步额外需要应用具备组织通讯录读权限；`idp.sync.feishu-department-id`（默认 `0`）与 `idp.sync.dingtalk-dept-id`（默认 `1`）指定同步起点部门。定时同步由 `IDP_SYNC_ENABLED=true` 开启，手动端点始终可用。

**诚实的能力边界**：真实 OAuth2 与通讯录 API 按飞书开放平台 v3 / 钉钉 v1.0 官方文档实现，但由于本仓库未持有真实企业凭证，已验证的是「授权页 URL 拼接、`state` 一次性校验、凭证缺失时的可操作报错、mock 模式全链路」，**未做真实企业的端到端登录验证**。填入你的凭证后即可联调；若第三方响应字段与文档有出入，只需调整 `Http*IdpClient` / `Http*DirectoryClient` 里的字段映射，领域层与应用层无需改动（防腐层隔离）。

### 配套前端（可选）

启动前端控制台后，可直接在界面上操作身份管理、供应商准入与领域事件，无需手敲 curl：

```bash
git clone https://github.com/chenxiky-hub/chenxi-erp-platform-web.git
cd chenxi-erp-platform-web
pnpm install && pnpm dev        # 打开 http://localhost:5174
```

前端 `vite.config.ts` 的 `/api` 代理已指向本服务的 `http://localhost:18080`，两边默认端口即开即连；演示账号 `13800000000`。前端仓库与细节见 [chenxi-erp-platform-web](https://github.com/chenxiky-hub/chenxi-erp-platform-web)。

### 测试

```bash
mvn test
```

验证领域不变量、认证、真实模式防护与通讯录同步，共 23 个：
- `IdentityTest`（5）：未审批无交易权限、离职幂等发事件、绑定不重复、过期授权失效、审计只读
- `AuthModelTest`（7）：密码校验/改密/禁用、验证码一次性/过期/尝试上限、IdpProfile 校验
- `AuthIntegrationTest`（4）：账号密码登录、验证码登录 + JIT、飞书/钉钉 JIT + union_id 归一、用户 CRUD 全生命周期
- `IdpSyncIntegrationTest`（4）：mock 授权页标记、飞书同步幂等性与主数据对齐、钉钉渠道隔离、第三方登录复用同步身份
- `IdpRealModeTest`（3）：凭证缺失的可操作报错、真实授权页含 state、state 无效时拒绝登录且不触达第三方

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)：可自由用于商业用途、可修改、可闭源分发，只需保留版权与协议声明，并附带明确的专利授权。详见仓库根目录 `LICENSE`。

## 演进路线（Roadmap）

| 阶段 | 内容 | 状态 |
|---|---|---|
| 一 · 基础设施 + 身份主数据 | MyBatis-Plus/MySQL/Redis、Flyway、Outbox 投递器、离职定时对账、网关 JWT 验签 + 限流；IAM 域 DDD 骨架、多 binding、五维授权、准入 / 离职 | ✅ 已落地 |
| 二 · 认证与治理入口 | 四种登录、用户模块、JIT 建账号、token 撤销、真实 OAuth2 授权页 + state 回调、通讯录用户同步；审批回调（验签 + 幂等）、PKCE | 🟡 主体已落地 |
| 三 · 采购与供应链协同 | 采购域、供应商门户、履约与物流域首批能力，接入 Agent（采购跟单 / 异常跟踪） | 规划中 |
| 四 · 交易与库存全链路 | 商品 / 交易 / 库存 / 计划 / 财务域，读写分离、中台读网关、MCP Tool Provider | 规划中 |
| 五 · 平台化 | 多租户、开放平台、可组合装配、计费与成本计量 | 规划中 |

**当前阶段的能力边界**：

- 四种登录已可用，`idp.mode` 一键切换 mock / real：real 模式的真实授权页跳转、`state` 防 CSRF 与一次性消费、前端 `/auth/callback` 回调页均已落地；填入企业凭证 + 公网可达回调地址后即可真实联调，PKCE 待后续接入。
- 短信发送：dev 用日志发送器并在响应中透出验证码便于演示；prod 走 `sms.gateway.url` 配置的 HTTP 网关（需接真实短信厂商），验证码绝不透出。
- 用户模块的权限校验（谁能建用户/改密/停用）尚未接入，当前仅保证登录态；生产需在前置 PEP 加角色校验。
- 网关已落地 Spring Cloud Gateway 统一验签 + 路由 + CORS + 内存限流；分布式限流（Redis RateLimiter）与服务注册发现（Nacos）待后续接入。
- 钉钉审批回调规划中，当前已落地接收后的领域逻辑（事件 → outbox）。
- dev 默认 H2 + 内存黑名单/验证码自包含运行（clone 即可评估）；prod 切 MySQL + Redis，敏感配置走环境变量。
