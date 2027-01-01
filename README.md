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

## 总体架构

```mermaid
flowchart LR
    subgraph client["客户端"]
        WEB["前端控制台<br/>Vue3 · :5174"]
        AGENT["外部 Agent / LLM<br/>function calling"]
    end

    GW["统一网关 gateway :8080<br/>JWT 验签 · 路由 · CORS · 限流"]

    subgraph core["业务域（独立服务 · 独立 Flyway）"]
        IAM["身份 iam :18080<br/>Identity·RBAC·四种登录"]
        PROC["采购 procurement :18081<br/>备货需求→PR→PO→收货"]
        PRD["商品 product :18082<br/>店铺·商品·平台映射·币种"]
        APPR["审批 approval :18083<br/>页面配置化·金额分档"]
        INV["库存 inventory :18084<br/>四口径台账·占用/锁定"]
        PLAN["计划 planning :18085<br/>预测·z 补货·OTB 预算"]
        ORD["订单 order :18086<br/>平台订单·清洗·支付"]
        FUL["履约 fulfillment :18087<br/>出库单·拣货·发运"]
        LOG["物流 logistics :18088<br/>运单·轨迹·运费"]
        FIN["财务 finance :18089<br/>三单核对·毛利·付款"]
        AUD["审计 audit :18090<br/>只读通道·留痕"]
        REV["逆向 reverse :18092<br/>退货/换货/补发/索赔"]
    end

    AI["AI 能力层 ai-gateway :18091<br/>MCP 工具网关 · 9 工具 · 写 HITL"]
    BUS["跨域事件总线<br/>erp-common · Outbox→HTTP"]

    WEB --> GW
    AGENT -->|"tools/list · tools/call"| AI
    GW --> core
    GW --> AI
    AI -->|"读工具直执行"| INV
    AI -->|"写工具=AGENT_ACTION"| APPR
    BUS -.->|"order.paid / fulfillment.shipped /<br/>planning.replenish.approved"| core
```

**工程结构**（DDD 四层，依赖方向：`interfaces → application → domain ← infrastructure`）：

```
erp-platform (parent pom)
├── erp-common           共享底座：DDD 基类、统一返回 R、统一异常、跨域事件总线（投递器 + 消费基类）
├── iam-service          身份主数据域（Identity / RBAC / 四种登录 / 登录日志）
├── procurement-service  采购域（备货需求 Requisition → 请购 PR → 采购单 PO → 收货质检）
├── product-service      商品域（店铺 / 商品 / 平台映射 / 币种主数据，PDM）
├── approval-service     公共审批流（bizType 流程配置化 + 金额分档 + HITL/AGENT_ACTION 共用）
├── inventory-service    库存域（四口径台账：可用/在途/占用/锁定；入库/占用/锁定/释放）
├── planning-service     计划域（销售预测、z 值补货公式、OTB 预算账期）
├── order-service        订单域（平台订单接入、清洗、支付，scOrderNo 统一主键）
├── fulfillment-service  履约域（出库单状态机 ALLOCATED→PICKING→PICKED→SHIPPED）
├── logistics-service    物流域（运单、轨迹、运费三段、异常）
├── finance-service      财务域（多平台账单、scOrderNo 三单核对、差异归类、实际毛利、付款）
├── audit-service        审计域（跨域只读通道、append-only 留痕、受控导出）
├── reverse-service      逆向域（退货退款/换货/补发/索赔，REVERSE 审批链）
├── ai-gateway           AI 能力层（MCP 工具网关：工具契约下发、读直执行、写 HITL、留痕计量）
└── gateway              统一网关（Spring Cloud Gateway：JWT 验签 + 路由 + CORS + 限流）
```

## 服务端口与职责

| 服务 | 端口 | 职责 | 关键模型 |
|---|---|---|---|
| gateway | 8080 | 统一入口：JWT 验签、路由、CORS、限流；前端与 MCP 的唯一流量入口 | — |
| iam-service | 18080 | 身份归一、RBAC（角色/菜单/字典/参数）、四种登录、登录日志、token 撤销 | Identity / Role / Menu |
| procurement-service | 18081 | 备货需求源头 → 审批 → PR → 跟单确认下推 PO → 交期逾期扫描 → 收货质检 | Requisition / PurchaseOrder |
| product-service | 18082 | 商品主数据：店铺、SKU、平台 mapping、币种 | Product / Shop / Currency |
| approval-service | 18083 | 公共审批流：bizType + 前缀 + 金额分档链，**页面配置化即时生效**；采购/计划/财务/Agent HITL 共用 | ApprovalTicket / FlowConfig |
| inventory-service | 18084 | 四口径库存台账，入库 / 占用 / 锁定 / 释放 / 出库；低水位预警 | StockItem |
| planning-service | 18085 | 销售预测 → z 值补货（`ceil(预测×z)−可用+再订货点`）→ OTB 预算账期审批 | ReplenishPlan / OtbBudget |
| order-service | 18086 | 平台订单接入与清洗，支付事件发布（order.paid），scOrderNo 对账主键 | PlatformOrder |
| fulfillment-service | 18087 | 出库单状态机，消费 order.paid 自动建出库单 + 占用库存 | OutboundOrder |
| logistics-service | 18088 | 运单创建（消费 fulfillment.shipped）、轨迹、运费三段、异常件 | Shipment |
| finance-service | 18089 | 平台账单接入，订单/账单/物流费三单核对（容差 0.01）、实际毛利、付款 | Reconciliation / Payment |
| audit-service | 18090 | 跨域只读通道 + append-only 审计留痕 + 受控导出 | AuditRecord |
| ai-gateway | 18091 | **AI 能力层**：MCP 工具网关（详见下文） | ToolCall（append-only 留痕） |
| reverse-service | 18092 | 逆向域：退货退款 / 换货 / 补发 / 索赔，REVERSE 审批链 | ReturnOrder |

> 每个域独立 Flyway history 表（`flyway_<domain>_history`），dev = H2 内存库自包含，prod = MySQL `chenxi_erp` 共库分表（`sc_cxky_*`）。

## 快速开始

### 环境

- JDK 17、Maven 3.8+；前端需 Node.js 20+
- dev 模式零外部依赖（H2 内存库 + 内存缓存）；prod 模式需 MySQL 8 + Redis 7

### 一键启动（推荐）

```bat
:: 仓库根目录（Windows）
start-all.bat            :: dev 模式：14 个后端服务 + 前端，全部拉起
start-all.bat prod       :: prod 模式：MySQL chenxi_erp + Redis
start-all.bat --skip-build   :: 跳过 Maven 构建
stop-all.bat             :: 一键停止（含前端 5174 与全部端口）
```

启动完成后：

- 前端控制台：`http://localhost:5174`（演示账号 `13800000000 / 123456`）
- 统一网关：`http://localhost:8080`

> **代理环境注意**：本机开着系统代理（Clash 等）时，JVM 出站请求可能被劫持导致服务间调用 401。`start-all.bat` 已对 approval / ai-gateway / reverse 固化 `-Djava.net.useSystemProxies=false`；手动启动服务时建议同样加上。

### 手动启动单个服务

```bash
mvn clean install -DskipTests          # 首次构建
mvn -pl iam-service spring-boot:run    # dev profile（H2 自包含，默认）
```

**prod 模式**（MySQL + Redis）：

```bash
SPRING_PROFILES_ACTIVE=prod \
DB_URL='jdbc:mysql://host:3306/chenxi_erp?...' DB_USER=xxx DB_PASSWORD=xxx \
REDIS_HOST=xxx JWT_SECRET='<BASE64 密钥>' \
mvn -pl <service> spring-boot:run
```

Flyway 启动时自动执行各域 `db/migration/V*.sql`。

### 验证接口（统一走网关 8080）

```bash
# 登录（种子账号）
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login/password \
  -H 'Content-Type: application/json' \
  -d '{"username":"13800000000","password":"123456"}' | python -c "import sys,json;print(json.load(sys.stdin)['data']['token'])")

# 库存建账
curl -X POST http://localhost:8080/api/inventory/stock \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"skuCode":"SKU-001","warehouseId":"WH-DEFAULT","reorderPoint":10}'

# 逆向单（建单 → REVERSE 审批 → 收货 → 退款 → 关单）
curl -X POST http://localhost:8080/api/reverse/returns \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"type":"RETURN_REFUND","scOrderNo":"SCO-001","platform":"AMAZON","skuCode":"SKU-001","qty":2,"amount":5000,"reason":"质量问题"}'

# MCP 工具清单（AI 能力层）
curl -X POST http://localhost:8080/api/mcp/tools/list -H "Authorization: Bearer $TOKEN"
```

H2 控制台：各服务 `http://localhost:<port>/h2-console`，JDBC URL `jdbc:h2:mem:<domain>db`，用户 `sa`，密码空。

### 配套前端

```bash
git clone https://github.com/chenxiky-hub/chenxi-erp-platform-web.git
cd chenxi-erp-platform-web
pnpm install && pnpm dev        # http://localhost:5174
```

前端 `/api` 代理指向网关 `http://localhost:8080`，覆盖 24+ 管理页面：登录、用户/角色/菜单/字典、审批中心（含流程配置 tab）、备货需求、采购单、商品/店铺/币种、库存、补货计划、订单、出库、运单、财务对账、审计、逆向单等。

## 端到端业务链路

### ① 正向主链：订单 → 履约 → 物流 → 财务（事件驱动）

```mermaid
sequenceDiagram
    participant O as order-service
    participant B as 事件总线(Outbox)
    participant F as fulfillment-service
    participant L as logistics-service
    participant FIN as finance-service

    O->>O: 订单支付 PAID
    O->>B: outbox: order.paid
    B->>F: POST /api/events/consume
    F->>F: 自动建出库单 + 占用库存
    F->>B: outbox: fulfillment.shipped
    B->>L: POST /api/events/consume
    L->>L: 自动建运单（默认 UPS/STANDARD）
    FIN->>FIN: scOrderNo 三单核对（订单/账单/物流费，容差 0.01）
```

**跨域事件总线**（erp-common）：各域 Outbox 表 → `CrossDomainEventDispatcher` 定时扫描按 topic HTTP 投递（at-least-once + 失败重投）→ 消费端 `EventConsumerSupport` 以 eventId 进程内幂等。topic 路由在各自 `application.yml` 的 `events.routes` 配置。当前链路：

- `order.paid` → 履约自动建出库单 + 占用库存
- `fulfillment.shipped` → 物流自动建运单
- `planning.replenish.approved` → 采购自动生成请购单（source=`PLAN:<reqNo>` 可追溯）

### ② 采购链：备货需求 → PR → PO → 收货（审批驱动）

备货需求（Requisition）提交 → 审批域 `REQUISITION` 链 → 通过后拆单转请购单（PR）→ 跟单确认下推生成采购单（PO）→ PO 提交走 `PO` 链金额分档（2k 免审 / 3w 主管 / 以上双级）→ 收货质检（良品入库 + 不良品退换记录）→ 交期逾期定时扫描催交。

### ③ 计划链：预测 → 补货 → OTB（预算约束）

销售预测 → z 值补货公式 `ceil(预测×z) − 可用 + 再订货点` → OTB 账期预算校验 → 提交 `REQUISITION` 链审批 → 通过后事件驱动采购域生成请购单。

### ④ 逆向链：退货 / 换货 / 补发 / 索赔（REVERSE 审批链）

```mermaid
stateDiagram-v2
    [*] --> OPEN: 建单（四类逆向）
    OPEN --> APPROVED: 审批通过（免审档直接 AUTO）
    OPEN --> REJECTED: 审批驳回
    APPROVED --> RECEIVED: 收货（RETURN_REFUND / REPLACE）
    APPROVED --> REFUNDED: 退款（CLAIM 直退）
    APPROVED --> RESHIPPED: 补发（REISSUE 直发）
    RECEIVED --> REFUNDED: 退款（RETURN_REFUND）
    RECEIVED --> RESHIPPED: 换货补发（REPLACE）
    REFUNDED --> CLOSED
    RESHIPPED --> CLOSED
```

REVERSE 流程配置（V12 种子）：1k 以下免审，以上 manager 主管审——与其他 bizType 一样可在审批中心页面调档，即时生效。`scOrderNo` 贯穿逆向单与正向链路，可追溯原始订单。

## AI 能力层（MCP 工具网关）

`ai-gateway` 是 Agent 进业务闭环的一等入口，按 MCP 风格提供四组端点：

| 端点 | 说明 |
|---|---|
| `POST /api/mcp/tools/list` | 工具契约下发：name / description / inputSchema / isWrite（对齐 LLM function calling） |
| `POST /api/mcp/tools/call` | 工具调用：**读工具直接执行（EXECUTED）**；**写工具强制 HITL**（PENDING + AGENT_ACTION 审批单） |
| `POST /api/mcp/tools/{callId}/approval-result` | 审批域终态回写（X-Internal-Token 服务间认证）：通过则自动执行写工具，驳回标 REJECTED |
| `GET /api/mcp/calls` | 调用留痕查询（append-only + 成本计量） |

**内置 9 个工具**（6 读 + 3 写）：

| 工具 | 类型 | 说明 |
|---|---|---|
| inventory_query_stock | 读 | 四口径库存台账 + 低水位状态 |
| order_query | 读 | 平台订单（scOrderNo 主键） |
| fulfillment_query_outbound | 读 | 出库单状态机 + trackingNo |
| logistics_query_shipment | 读 | 运单轨迹 / 运费三段 / 异常 |
| finance_query_recon | 读 | 三单核对结果与差异 |
| planning_query_replenish | 读 | 补货计划与 OTB 预算 |
| inventory_occupy | **写** | 库存占用（HITL） |
| order_cancel | **写** | 订单取消（HITL） |
| finance_reconcile | **写** | 触发三单核对（HITL） |

**安全模型**：读 = 领域只读通道 + JWT 权限；写 = 强制 AGENT_ACTION 人工审批链（与业务审批共用审批域，留痕可审计）。每次调用落 `sc_cxky_tool_call`（工具 / caller / 参数 / 结果 / 状态 / 关联审批单 / 成本 / 延迟），是成本计量与审计的基础表。

## 身份与认证（iam-service）

- **Identity 聚合**：一个自然人一条 Identity，多 `idp_binding`（一人多登录方式）+ 五维 `AccessGrant`（数据范围×操作×字段×用途×时效）
- **四种登录**：账号密码（BCrypt）/ 手机验证码（60s 重发 + 5 次上限 + 一次性消费）/ 飞书 OAuth2 / 钉钉 OAuth2；`idp.mode=mock|real` 全局切换
- **RBAC**：角色 / 菜单 / 字典 / 参数四组管理，claims 携带 roles/permissions，下游域同密钥本地验签（`PERM_*` / `ROLE_*`）
- **token 治理**：改密与停用即时撤销（黑名单按 jti + identity 双维度）；登录日志全量留痕

### 真实飞书 / 钉钉接入

`IDP_MODE=real` 切换真实 OAuth2。需在开放平台创建应用并注入环境变量：

| 渠道 | 环境变量 | 开放平台侧配置 |
|---|---|---|
| 飞书 | `FEISHU_APP_ID`、`FEISHU_APP_SECRET`、`FEISHU_REDIRECT_URI` | 自建应用凭据；安全设置登记重定向 URL；开通用户信息与通讯录读权限 |
| 钉钉 | `DINGTALK_APP_KEY`、`DINGTALK_APP_SECRET`、`DINGTALK_REDIRECT_URI` | AppKey/Secret；回调域名；登录与通讯录权限 |
| 通用 | `IDP_MODE=real` | 前端 `VITE_IDP_REDIRECT_URI` 与后端保持一致 |

回调地址须**公网可达**（内网穿透或公网部署）。通讯录同步按 `(provider, unionId)` 幂等 upsert，JIT 建号最小权限起手。

**诚实的能力边界**：真实 OAuth2 按官方文档实现，已验证授权页 URL、state 防 CSRF、mock 全链路；未做真实企业端到端登录验证。填入凭证后即可联调，第三方字段出入只需调整防腐层 `Http*IdpClient` 映射。

## 测试

```bash
mvn test
```

- `IdentityTest`（5）：未审批无交易权限、离职幂等发事件、绑定不重复、过期授权失效、审计只读
- `AuthModelTest`（7）：密码校验/改密/禁用、验证码一次性/过期/尝试上限、IdpProfile 校验
- `AuthIntegrationTest`（4）：账号密码登录、验证码登录 + JIT、飞书/钉钉 JIT + union_id 归一、用户 CRUD
- `IdpSyncIntegrationTest`（4）：mock 授权页、飞书同步幂等、钉钉渠道隔离、第三方登录复用身份
- `IdpRealModeTest`（3）：凭证缺失报错、真实授权页含 state、state 无效拒绝

## 开源协议

本项目采用 [Apache License 2.0](LICENSE)：可自由用于商业用途、可修改、可闭源分发，只需保留版权与协议声明，并附带明确的专利授权。详见仓库根目录 `LICENSE`。

## 演进路线（Roadmap）

| 阶段 | 内容 | 状态 |
|---|---|---|
| 一 · 基础设施 + 身份主数据 | 网关 JWT 验签 + 限流；IAM DDD 骨架、多 binding、五维授权、四种登录、RBAC | ✅ 已落地 |
| 二 · 采购与商品域 | 采购域（需求→PR→PO→收货质检）、商品主数据 PDM、公共审批流（页面配置化 + 金额分档）、网关统一入口 | ✅ 已落地 |
| 三 · 交易履约全链路 | 库存 / 计划 / 订单 / 履约 / 物流 / 财务 / 审计七域，事件总线解耦，scOrderNo 贯穿 | ✅ 已落地 |
| 四 · AI 能力层 + 逆向域 | MCP 工具网关（9 工具 + 写 HITL + 留痕计量）、逆向域（退货/换货/补发/索赔 + REVERSE 链） | ✅ 已落地 |
| 五 · 平台化 | 多租户、开放平台、可组合装配、计费与成本计量深化、Agent 自主编排（多步任务） | 规划中 |

**当前能力边界（诚实声明）**：

- 全链路已在 dev（H2）端到端验证：三条事件链、采购审批闭环、逆向真实审批闭环、MCP HITL 闭环；prod（MySQL+Redis）模式结构就绪，需按环境注入密钥后联调。
- 前端 24+ 页面已覆盖全部域的管理操作；逆向域页面待补（API 已全部就绪）。
- MCP 网关当前为单机版（内存幂等 + H2 留痕），分布式部署时需将幂等缓存与 outbox 轮询切 Redis/DB 锁。
- 事件总线为简化版 HTTP at-least-once，未引入 MQ；消息顺序性、死信队列留待平台化阶段。
- 服务间认证：写回写端点用 X-Internal-Token；服务账号密码当前有 dev 默认值，prod 必须通过环境变量注入。
