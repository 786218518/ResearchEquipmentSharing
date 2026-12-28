# 团队交接文档（唯一入口）

本文档是 `ResearchEquipmentSharing`（科研设备共享平台，GitHub 仓库 `vreacode/ResearchEquipmentSharing`）面向全体组员的交接入口。

- 完整 REST 接口契约：[api.md](api.md)
- 前端说明与素材来源：[../frontend/README.md](../frontend/README.md)
- 仓库总览：[../README.md](../README.md)
- 服务器部署与数据准备阶段日志：[deploy-log.md](deploy-log.md)

## 1. 环境准备

- **PowerShell 7**（`pwsh`）用于运行测试后端脚本。只有参与版本管理才需要 Git。
- **JDK 17+**（后端自带 Maven Wrapper，无需全局安装 Maven）
- **Node.js 22.12+**，建议使用 **Node.js 24**（Vite 7 最低要求 `20.19+` 或 `22.12+`）
- **Microsoft Edge 或 Google Chrome**：仅在运行无头浏览器 E2E 脚本时需要

> 本机演示使用 **内存 H2 测试后端**，无需安装或启动 MySQL。

## 2. 本机无 MySQL 演示

以下每个终端均假设从**仓库根目录** `ResearchEquipmentSharing` 开始执行（PowerShell 语法）。

### 获取源码

**第 1 步**　已有本地源码包的队友直接解压，进入同时包含 `backend/`、`frontend/` 和 `scripts/` 的根目录，无需克隆。

使用 Git 的队友仅在 `feature/member2-assistant` 分支发布后才能执行以下命令。远端 `main` 可能缺少本次助手代码。

```powershell
git clone --branch feature/member2-assistant https://github.com/vreacode/ResearchEquipmentSharing.git
cd ResearchEquipmentSharing
```

两种方式都可用以下命令确认脚本存在，预期返回 `True`。

```powershell
Test-Path .\scripts\Start-AssistantBackend.ps1
```

### 第 2 步：启动隔离 H2 测试后端（终端 1）

```powershell
pwsh -File .\scripts\Start-AssistantBackend.ps1
```

- 仅绑定 `127.0.0.1:18080`，强制只允许内存库 `jdbc:h2:mem:`。
- 默认无需密钥，不调用第三方模型。脚本通过自身路径定位后端，从其他目录运行时给 `-File` 传脚本完整路径。可加 `-Port 18086` 改测试端口，前端代理和联调地址也要同步。
- 首次启动可能下载 Maven 依赖。脚本先运行本地 `AssistantModelTest`，从 Maven Surefire 的 XML 报告取测试类路径，再单独启动 Java。请保留测试源文件和默认 XML 报告配置，等待控制台出现 `Started TestBackendApplication`。

### 第 3 步：安装依赖并启动前端（终端 2）

```powershell
cd frontend
npm ci
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

- 浏览器访问：`http://localhost:5173`。
- 若终端提示 `CORS` 拒绝，说明访问地址不在默认允许来源内；可在启动终端 1 前设置：
  `$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://127.0.0.1:5173"`。

### 第 4 步：隔离验证与退出

在任意新终端确认直连与代理指向同一个 H2 内存测试实例：

```powershell
Invoke-RestMethod "http://127.0.0.1:18080/api/_test/isolation"
Invoke-RestMethod "http://localhost:5173/api/_test/isolation"
```

两次返回的 `isolated` 均为 `true`、`database` 均为 `h2-mem` 且 `instanceId` 完全一致。

- **数据重置**：内存 H2 不落盘，在终端 1 按 `Ctrl+C` 停止并重新启动后端，即恢复初始测试夹具数据。
- **退出服务**：分别在终端 1、终端 2 按 `Ctrl+C` 即可。

### 可选的第三方分类

常规演示和 18 步自动化验收使用无密钥模式。要复现第三方分类，请先核对服务商计费规则，停止终端 1 中的测试后端，再从源码根目录运行以下命令。

```powershell
pwsh -File .\scripts\Start-AssistantBackend.ps1 -WithAI -Model gpt-6.1-sol
```

若希望按编号选择模型，省略 `-Model gpt-6.1-sol`。已有安全凭据时，可在**同一 PowerShell 7 会话**中调用 `& .\scripts\Start-AssistantBackend.ps1 -WithAI -Model gpt-6.1-sol -ApiKey $secureKey`，其中 `$secureKey` 必须是非空的 `System.Security.SecureString` 对象。不要通过 `pwsh -File` 传递该对象。省略 `-ApiKey` 则使用遮蔽输入。两个参数都仅限 `-WithAI`。

1. 在终端的遮蔽提示中输入**新密钥**。不要把密钥写进命令行、聊天、日志、前端、配置文件或 Git。该操作会立即用 Bearer 认证请求 `GET https://apifuli.com/v1/models`，不跟随重定向。只列出格式安全的模型 ID。
2. 脚本会核对模型列表。指定名称须完全匹配，未指定时按编号选择支持 `chat/completions` 的模型。输入大写 `YES` 确认知悉可能计费后，脚本才将 `AI_BASE_URL`、`AI_MODEL`、`AI_API_KEY` 交给本次后端 Java 子进程。取消或查询失败会退出，可按第 2 步的默认无密钥命令重新启动。
3. 等待后端启动，打开仪器助手。服务端确认可分类时，点击常用问题末尾带“试用 AI”的“机器用完了去哪儿打分？”按钮。再分别输入下表其余问题，对照来源和答复。按 `Ctrl+C` 结束本次测试。

本机页面实测结果如下。模型只根据固定词表中的词组识别意图，平台按本地规则和数据生成业务答案。分类不发送问题原文、用户令牌或账号私密记录。

| 提问 | 页面来源 | 平台答复内容 |
| --- | --- | --- |
| 机器用完了去哪儿打分？ | AI 辅助回答 · gpt-6.1-sol | 在个人工作台评价已完成的预约 |
| 计划变了，还没批，能撤回申请吗？ | AI 辅助回答 · gpt-6.1-sol | 可在个人工作台取消本人待审核的预约 |
| 明天北辰校区有哪些显微镜可约？ | 本地实时查询 | 按校区和日期查询显微镜及可约时段 |

两例意图分类不能代表整体准确率。可用模型、计费与免费额度以服务商当前规则为准。

**模型调用默认受单进程固定配额限制。** 所有访客共享额度，同一时间只允许 1 个请求，滚动 60 秒最多尝试 5 次，北京时间每天最多 30 次，失败也计数。收到 HTTP 429 后暂停调用 60 秒。成功识别的意图缓存 5 分钟，仪器和时段不缓存。本地查询和缓存命中不消耗额度。重启后计数重置，多进程不共享，费用仍以服务商账单为准。详见[助手接口说明](api.md#公开只读助手已集成可选模型)。

## 3. 测试夹具账号与三角色演示路径

下表账号**仅存在于内存 H2 测试夹具中**，正式环境账号与数据由后续正式库提供。所有测试账号密码均为：`Demo@12345`。

| 角色 | 用户名 | 密码 | 演示路径 |
| --- | --- | --- | --- |
| 普通用户（`USER`） | `user` | `Demo@12345` | 浏览首页与预约服务大厅 -> 按分类/校区/状态/可约日期筛选 -> 点击“立即预约”直达“预约时间”周历（含今天共 30 天）-> 提交预约 -> 在个人工作台取消待审或评价已完成预约 -> 提交意见建议并查看回复 |
| 管理单位（`UNIT`） | `unit` | `Demo@12345` | 在单位工作台查看本单位设备（id=1）-> 填报新设备或编辑（保存后自动进入 `PENDING` 待审核）-> 切换 `AVAILABLE`/`MAINTENANCE` -> 审批本单位待审预约（驳回必填理由）-> 将已通过预约确认完成 |
| 主管部门（`ADMIN`） | `admin` | `Demo@12345` | 在主管工作台审核待审仪器（通过或填写驳回理由）-> 查看全平台统计 -> 启用/停用普通用户与管理单位账号（停用立即失效）-> 发布通知公告并回复意见建议 |

> 夹具中另有 `zhangwei`（`USER`）与 `unit2`（`UNIT`，单位 id=2），用于跨用户、跨单位越权与并发测试。

## 4. 自动化测试命令（3 终端运行真实 E2E）

### 后端与前端基础验证（独立终端，均从仓库根目录开始）

```powershell
# 后端单元/集成测试与打包（新终端从仓库根目录开始，正式 jar 不含 .sql 夹具与测试启动类）
cd backend
.\mvnw.cmd test
.\mvnw.cmd -DskipTests package
```

```powershell
# 前端契约测试、生产构建与冒烟测试（新终端从仓库根目录开始；首次需先执行 npm ci，已有 Vite 运行中时勿重复 npm ci）
cd frontend
npm ci
npm test
npm run build
node tests/e2e-smoke.mjs dist
```

### 真实联调 18 步端到端测试（`e2e-live.mjs`，需 3 个终端 + Edge/Chrome）

- **终端 1**（仓库根目录）：按第 2 节默认命令启动隔离 H2 后端 `127.0.0.1:18080`，不传 `-WithAI`。
- **终端 2**（仓库根目录）：按第 2 节启动前端 `http://localhost:5173`（`VITE_API_TARGET=http://127.0.0.1:18080`）。
- **终端 3**（仓库根目录）：

```powershell
cd frontend
node tests/e2e-live.mjs
```

`e2e-live.mjs` 先校验后端和前端代理返回同一个 `h2-mem` 隔离实例标识，再用无头浏览器执行 **18 步** 真实联调。

- **2 个助手场景**覆盖桌面 1440px 和手机 390px。以访客身份查询明天北辰校区的可约显微镜、点击时段核对日历、追问当前仪器、核对最新公告和取消说明到登录页的跳转，检查页面溢出。
- **原有 16 步基础流程**覆盖首页 ECharts 切换、单位填报、主管审核、预约时间页签与翻周、预约/驳回/重约/批准/完成/评价、公告、建议回复、账号停用拦截与恢复、390px 顶栏检查。

## 5. 常见排查

| 现象 | 原因与处理 |
| --- | --- |
| `Port 18080 was already in use` | 运行 `pwsh -File .\scripts\Start-AssistantBackend.ps1 -Port 18086`，同步调整前端 `VITE_API_TARGET` 和联调 `E2E_API_URL` |
| `Port 5173 was already in use` | 已有进程占用 `5173`。停止旧终端，或执行 `npx vite --port 5176 --strictPort`（同时在终端 1 的 `CORS_ALLOWED_ORIGINS` 加入新端口） |
| 登录报 `Invalid CORS request` | 前端访问源（如 `127.0.0.1:5176`）不在后端 `CORS_ALLOWED_ORIGINS` 中，补齐环境变量并重启后端 |
| `npm ci` 或 Vite 启动失败 | 检查 `node -v`，确认满足 Node.js `20.19+` 或 `22.12+`（建议 `24`） |
| `e2e-live.mjs` 隔离校验失败 | 确认终端 1 启动的是 `TestBackendApplication`，且终端 2 已设置 `$env:VITE_API_TARGET = "http://127.0.0.1:18080"` |
| 自定义端口运行 `e2e-live.mjs` | 若替换为 `18086`/`5176`，在终端 3 先设 `$env:E2E_API_URL = "http://127.0.0.1:18086"; $env:E2E_BASE_URL = "http://127.0.0.1:5176"` 再运行 `node tests/e2e-live.mjs` |

## 6. 验证现状区分

| 类别 | 当前状态 | 说明 |
| --- | --- | --- |
| 后端集成测试与打包 | **已通过** | 内存 H2 覆盖三角色流程、并发抢占、越权、驳回、+29/+30 边界、严格整点与 `GET /api/stats` 扩展字段 |
| 前端单测 / 构建 / 冒烟 | **已通过** | `contract.test.mjs`、`vite build`、`e2e-smoke.mjs`（含桌面与 390px 手机端） |
| 真实隔离联调 E2E | **已通过** | `e2e-live.mjs` 18 步通过（原有 16 步和 2 个助手场景，真实本地接口） |
| 外部模型分类 | **本机页面已验证两例** | 评价和取消预约均按预期分类，另核对显微镜时段仍走本地查询。详见[复现步骤](#可选的第三方分类) |
| 正式 MySQL 8.0 接入 | **临时 v1 已接入 / 正式待确认** | 已按第 8.1 节与当前后端 SQL 建立 8 表临时库并确认接口可用；正式表结构、迁移脚本仍待数据库负责人确认 |
| 正式设备资料与实拍图 | **未完成 / 待办** | 当前设备文案、校区楼室与图片均为课程演示示意 |
| 线上/校内服务器部署 | **已部署（阶段性）** | 阿里云 ECS 已上线 `http://47.93.179.106`，安全组、反代与服务已验证；详见 [deploy-log.md](deploy-log.md) |

## 7. 团队分工与交接清单

| 角色 | 可用材料 | 需交还给成员二的内容 | 验收点 |
| --- | --- | --- | --- |
| **成员一（服务器与设备数据）** | [api.md](api.md#仪器管理与检索) 的 `Instrument` 字段与分类映射；本文第 8 节图片规范 | 正式设备清单、分类/校区/开放时段、同源静态照片目录约定及服务器环境变量模板（勿入仓密钥） | 所有分类与 `imageKey` 对齐；图片路径符合同源相对路径规范 |
| **成员二（前后端与接口适配）** | 当前完整 `backend/`、`frontend/` 源码、`docs/api.md` 与 `docs/handoff.md` | 按最终数据库 schema 调整 4 个 Service 中的 `JdbcTemplate` SQL 与测试夹具；对接正式图片路径 | 后端 `mvnw test package` 与前端 `npm test / build / e2e` 全通过 |
| **数据库负责人（另定）** | 本文第 8 节临时映射依赖与约束说明 | 正式 MySQL 8.0 建表/迁移脚本、字段字典、最小权限账号申请说明（独立管理，勿混入测试夹具） | 含并发防重唯一约束、评价唯一约束、BCrypt 散列与 `Asia/Shanghai` 时区 |
| **成员三（测试、文档与 UML）** | 本文第 3/4 节账号与 3 终端脚本、[api.md](api.md) 接口与预期状态码 | 补充测试用例、实验报告、UML 图（用例/类/时序/部署）及测试缺陷单 | 覆盖三角色核心流程、异常/越权/边界条件并核对文档与接口一致 |
| **统筹（技术验收、部署与答辩）** | `backend/target/research-equipment-sharing-1.0.0.jar`、`frontend/dist/`、本文第 6 节状态表 | 最终版本冻结、环境变量下发、反代部署验收及答辩演示排期 | `/api` 反代与静态资源可达，只读接口 `units`/`instruments`/`news`/`stats` 返回 `200` |

## 8. 数据库临时映射依赖与接口字段约定

正式表名、字段名与索引以数据库负责人最终方案为准，**不要求按测试夹具设计**；测试夹具 `backend/src/test/resources/db/` **禁止用于正式建库**。

### 8.1 当前后端 `JdbcTemplate` 依赖的 8 个逻辑表

| 逻辑表（当前临时名） | 关键字段与类型 | 约束 / 说明 |
| --- | --- | --- |
| `units` | `id BIGINT PK`, `name VARCHAR(100)` | 单位名称唯一；`unit` 账号绑定单位 ID |
| `users` | `id BIGINT PK`, `username VARCHAR(64) UNIQUE`, `password_hash VARCHAR(120)`, `name VARCHAR(64)`, `role VARCHAR(16)`, `unit_id BIGINT NULL FK->units`, `enabled TINYINT(1)`, `created_at DATETIME` | `role` 取值 `USER`/`UNIT`/`ADMIN`；禁用时需同步删除或失效其令牌 |
| `auth_tokens` | `token VARCHAR(128) PK`, `user_id BIGINT FK->users`, `expires_at DATETIME`, `created_at DATETIME` | 随机 Base64URL 令牌，登出/禁用立即失效 |
| `instruments` | `id BIGINT PK`, `name`, `model`, `category`, `unit_id FK->units`, `lab`, `campus`, `location`, `description`, `specs`, `image_key`, `status`, `review_status`, `reason NULL`, `open_start VARCHAR(5)`, `open_end VARCHAR(5)`, `created_at`, `updated_at` | `status`: `AVAILABLE`/`MAINTENANCE`；`review_status`: `PENDING`/`APPROVED`/`REJECTED`（仅 `PENDING` 可审核）；`open_start`/`open_end` 为 `00:00`~`23:00` 整点 |
| `bookings` | `id BIGINT PK`, `instrument_id FK->instruments`, `user_id FK->users`, `booking_date DATE`, `start_time VARCHAR(5)`, `end_time VARCHAR(5)`, `purpose VARCHAR(500)`, `status VARCHAR(24)`, `reason VARCHAR(500) NULL`, `active_slot TINYINT NULL`, `created_at`, `updated_at` | `status`: `PENDING`/`APPROVED`/`REJECTED`/`CANCELLED`/`COMPLETED`；**并发防重**：`(instrument_id, booking_date, start_time, active_slot)` 唯一约束（占用时 `active_slot=1`，`REJECTED`/`CANCELLED` 时置 `NULL`）；状态流转使用行锁 + 原子前置状态 `WHERE status = ...` |
| `ratings` | `id BIGINT PK`, `booking_id BIGINT UNIQUE FK->bookings`, `instrument_id FK->instruments`, `user_id FK->users`, `score INT (1..5)`, `comment VARCHAR(500)`, `created_at DATETIME` | `booking_id` 唯一确保每笔已完成预约仅评价一次 |
| `news` | `id BIGINT PK`, `title VARCHAR(200)`, `content TEXT`, `created_at DATETIME` | 按时间/ID 倒序展示 |
| `feedback` | `id BIGINT PK`, `user_id FK->users`, `content TEXT`, `reply TEXT NULL`, `created_at DATETIME`, `replied_at DATETIME NULL` | 用户看本人，`ADMIN` 看全部并回复 |

- **密码散列**：Spring Security `BCryptPasswordEncoder`（`AppConfig.java`），正式库写入账号时请存 BCrypt 散列值。
- **时区与预约窗口**：JVM、Jackson、JDBC 均统一 `Asia/Shanghai`（`+08:00`）；可约窗口为今天至 `+29` 天（含今天共 30 天）。
- **持久层集中位置**：`backend/src/main/java/edu/hebut/equipment/service/` 下 `AuthService.java`、`InstrumentService.java`、`BookingService.java`、`ContentService.java`。
- **常用接口与预期状态码概览**：
  - `POST /api/auth/login`：成功 `200 {token,user}`；密码错误 `401`；账号禁用 `403`。
  - `POST /api/auth/register`：成功 `201 User`（固定 `USER`）；用户名重复 `409`；参数不合法 `400`。
  - `POST /api/auth/logout`：成功 `204`；登出后旧令牌访问 `GET /api/auth/me` 返回 `401`。
  - `GET /api/instruments/{id}`：审核通过 `200`；未审/驳回仪器对公众返回 `404`。
  - `POST /api/instruments/{id}/review`：非 `ADMIN` 返回 `403`；非 `PENDING` 状态或驳回未填理由返回 `400`。
  - `POST /api/bookings`：成功 `201`；冲突/并发失败 `409`；过期/超过 `+29` 天/非法时间（如 `24:00`、`09:30`）/非开放时段 `400`。
  - `POST /api/bookings/{id}/review`：跨单位审批 `403`；非 `PENDING` 或拒绝未填理由返回 `400`。
  - `POST /api/bookings/{id}/cancel`：仅本人 `PENDING` 可取消，否则 `403`/`400`。
  - `POST /api/bookings/{id}/rating`：未完成 `400`；重复评价 `409`；他人预约 `403`。
  - 错误响应统一格式：`{ "message": "中文说明" }`。

### 8.2 分类、图片键与预留字段

- **分类与 `imageKey`**：`显微成像` -> `microscope`，`光谱分析` -> `spectroscopy`，`色谱质谱` -> `chromatography`，`材料表征` -> `materials`，`生命科学` -> `biology`，`其他仪器` -> `other`。
- **请求/响应中 `category` 统一使用中文**，原有接口直接返回对象或数组 JSON（无外层包装）；新增 `GET /api/instruments/page` 与 `GET /api/manage/instruments/page` 提供 MySQL 8 / H2 兼容的数据库分页（详见 [api.md](api.md#仪器管理与检索)），错误统一返回 `{ "message": "中文说明" }`。
- **可选同源图片字段**：卡片支持 `imageUrl`，详情页画廊支持 `imageUrl` 与 `imageUrls: string[]`（仅接受严格同源相对路径如 `/equipment-images/xxx.jpg`，失败单次回退本地 SVG/环境示意图）。

### 8.3 统计口径与演示数据声明

- `GET /api/stats` 的 `trend`（北京时区近 30 个自然日含今天按预约使用日补零）、`unitUsage`、`topInstruments` 均仅统计 `APPROVED` 仪器，预约口径为 `PENDING` / `APPROVED` / `COMPLETED`。
- `statusCounts` 固定返回 `AVAILABLE` 与 `MAINTENANCE` 计数。
- 当前全部设备示意图、校园轮播图、校区楼室与示例公告/评价均为课程演示原创示意，**不代表真实校内资产或官方平台数据**。

### 8.4 正式部署与凭证安全

- 正式包路径：`backend/target/research-equipment-sharing-1.0.0.jar`（已排除 `.sql` 夹具与测试启动类）。
- 反向代理约定：`/api` 转发至后端 `8080`，`/equipment-images/` 指向静态照片目录，前端 SPA fallback 至 `index.html`。
- 禁止将 `.env`、数据库密码、真实个人身份信息或导出库文件提交到 Git 仓库。
