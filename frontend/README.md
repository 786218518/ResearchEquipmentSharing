# 科研设备共享平台前端（frontend）

基于 Vue 3 + Vite 7 + Vue Router 开发的高校大型科研设备共享门户前端，为 `ResearchEquipmentSharing` 课程项目提供独立原创的中文演示界面。

> **团队总交接入口**：[../docs/handoff.md](../docs/handoff.md) ｜ **接口契约**：[../docs/api.md](../docs/api.md)

## 仪器助手（可选第三方分类）

桌面从右侧快捷栏打开「仪器助手」，宽度不超过 960px 时从页头「助手」打开。可点常用问题或直接输入。详情页会附带当前仪器编号。点击卡片名称查看详情，点击时段重新打开当日预约页签，按最新日历自行选择和提交。助手不创建或取消预约。

默认无密钥，只查本地公开数据，不读取账号私密记录。按[交接说明](../docs/handoff.md#可选的第三方分类)启用第三方分类后，本机页面实测评价与取消预约两例均显示“AI 辅助回答 · gpt-6.1-sol”，北辰校区显微镜可约时段仍显示“本地实时查询”。模型只识别意图，平台根据本地规则和数据生成答复。调用受[单进程固定配额](../docs/api.md#公开只读助手已集成可选模型)限制，费用及免费额度以服务商为准。

- 打开时匿名读取 `GET /api/assistant/status`。仅当 `enabled` 为布尔值 `true`，才在常用问题末尾显示“机器用完了去哪儿打分？”入口。只有本次回答的 `mode` 为 `ai` 且 `aiModel` 为允许公开的标识，才在“AI 辅助回答”旁标出模型名。
- 向同源 `POST /api/assistant/ask` 仅发送当前 `question`（去首尾空格后 1 至 300 字）和可选 `instrumentId`。不带 Cookie、令牌、来源页或历史记录。面板关闭时取消请求并清空内容，15 秒超时后可手动重试。
- 回答按纯文本展示，`local`、`ai`、`fallback` 分别标记本地查询、AI 辅助和「AI 未能判断 · 本地提示」。未识别意图或 AI 服务异常都可能返回 `fallback`。服务端须仅返回已审核公开数据，并负责限制外部模型输入。前端不配置密钥，请勿输入个人信息。
- 最多展示 5 台仪器。仅当设备可用、日期在现有 30 天预约窗口内且有开始时间时显示时段入口。返回链接仅允许首页、指南、公告、下载、概况、仪器列表、数字编号详情和个人工作台的无参数路径。个人工作台只接受精确的 `/workspace/user`，仍由原路由守卫检查登录和角色，访客先跳登录页。其他工作台、带参数或片段的路径及站外链接均被过滤。

在 `frontend/` 下运行 `npm ci`、`npm test`、`npm run build`、`node tests/e2e-smoke.mjs`。冒烟脚本使用本地模拟接口和临时浏览器配置，在 1440 与 390 宽度检查助手入口、问题、卡片、日期跳转、详情上下文、超时或 503 后重试和关闭。终端输出系统临时目录中的截图路径。模拟验证不需要后端。下方真实隔离联调使用本地 H2 和实际问答接口。

## 环境要求与快速运行

- **Node.js**：Vite 7 要求 **Node.js 20.19+** 或 **22.12+**，建议使用 **Node.js 24**。
- **Edge 或 Chrome**：仅运行无头浏览器 E2E 脚本时需要。

解压本地源码包，或在分支发布后按[交接说明](../docs/handoff.md#获取源码)克隆。然后从源码根目录打开两个 PowerShell 7 终端。先启动默认无密钥的 H2 后端。

```powershell
pwsh -File .\scripts\Start-AssistantBackend.ps1
```

再在第二个终端启动前端。

```powershell
cd frontend
npm ci
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

开发服务器运行在 `http://localhost:5173`，通过 `vite.config.js` 将 `/api` 代理至后端：
- 默认代理目标：`http://localhost:8080`
- 自定义代理目标（例如指向本机隔离 H2 后端 `18080`）：
  ```powershell
  cd frontend
  $env:VITE_API_TARGET = "http://127.0.0.1:18080"
  npm run dev
  ```

## 验证与构建

首次安装依赖请先在 `frontend/` 下执行 `npm ci`（若已有 Vite 开发服务器运行中，请勿重复执行 `npm ci`）。以下每个命令块均假设从**仓库根目录**开始：

```powershell
cd frontend
npm ci                                      # 首次执行即可；已安装可跳过
npm test                                    # 契约单测（中文分类、配图键映射、热门搜索命中、imageUrl 同源校验）
npm run build                               # 生产构建
node tests/e2e-smoke.mjs dist               # 无头浏览器端到端冒烟（模拟接口，含分类筛选、日期传递、竞态与移动端）
```

### 运行 18 步真实隔离联调（需 3 个终端 + Edge/Chrome）

每个新终端均从**仓库根目录**开始（若尚未安装依赖，先在终端 2 执行 `npm ci` 后再启动 Vite）：

```powershell
# 终端 1：启动仅绑定 127.0.0.1:18080 的 H2 内存测试后端（test classpath）
pwsh -File .\scripts\Start-AssistantBackend.ps1
```

```powershell
# 终端 2：启动前端并代理到隔离测试后端
cd frontend
npm ci                                      # 首次执行即可；已有 Vite 运行中时勿重复执行
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

```powershell
# 终端 3：运行 2 个助手场景及原有 16 步真实端到端测试（需本机已安装 Edge 或 Chrome）
cd frontend
$env:E2E_SHOT_DIR = Join-Path $env:TEMP ("res-live-" + [guid]::NewGuid())
node tests/e2e-live.mjs
```

> 若替换了默认端口（例如后端 `18086`、前端 `5176`），终端 3 需同步传入：
> `$env:E2E_API_URL = "http://127.0.0.1:18086"; $env:E2E_BASE_URL = "http://127.0.0.1:5176"; node tests/e2e-live.mjs`

`e2e-live.mjs` 会强制校验 `API_URL` 与 `BASE_URL` 均为本机回环地址，并在登录或任何写入前通过无重定向请求比对直连与代理的 `/api/_test/isolation` 随机实例标识，防止误写到其他服务或正式数据库。两个 E2E 脚本均使用独立临时浏览器 Profile 与动态调试端口，不干扰桌面已有浏览器实例。

通过隔离校验后，脚本先在 1440 和 390 宽度以访客身份检查本地助手。它会查明天北辰校区的可约显微镜，核对首台设备的卡片时段与实际日历，检查详情页上下文、最新公告、取消预约说明到登录页的跳转与横向溢出，再执行原有 16 步。可选的 `E2E_SHOT_DIR` 用于保存截图，其中 `assistant-1440-result.png` 和 `assistant-390-result.png` 为查询结果。

### 三工作台与管理员专项验收（`e2e-admin.mjs`，仅限隔离 H2 环境）

在已启动隔离 H2 后端和前端代理的前提下（与上方端口同步）：

```powershell
cd frontend
$env:E2E_API_URL = "http://127.0.0.1:18080"; $env:E2E_BASE_URL = "http://127.0.0.1:5173"; node tests/e2e-admin.mjs
```

- 仅限本机回环地址使用，同样校验直连与代理的 `/api/_test/isolation` 返回同一 `h2-mem` 实例标识，切勿连接正式服务或数据库。
- 覆盖范围：三角色与未登录路由守卫、三工作台主要按钮与筛选/空状态、单位驳回预约与主管驳回仪器的空理由拦截、主管统计页与 `/api/stats` 和 `/api/bookings` 一致性、公告列表、反馈回复空内容拦截，以及普通账号（`zhangwei`）与单位账号（`unit2`）停用后的旧令牌 `401` 失效、重新登录 `403` 拦截与恢复启用。

## 当前验证现状

- **已通过**：`npm ci`、`npm test`、`npm run build`、`tests/e2e-smoke.mjs`，以及隔离 H2 环境下的 `tests/e2e-live.mjs`（18 步，含 2 个助手场景和原有 16 步）。
- **尚未验证**：连接正式 MySQL 8.0 后端、真实设备实拍图目录及正式反向代理部署环境。

## 示例账号说明

下表账号**仅适用于隔离的 H2 内存测试夹具**；正式环境账号、数据库与设备资料由相关负责人另行提供，前端不硬编码任何凭证：

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 普通用户（USER） | `user` | `Demo@12345` | 预约仪器、查看进度、取消待审、完成后评价、提交建议 |
| 管理单位（UNIT） | `unit` | `Demo@12345` | 维护单位 id=1 的设备、填报/编辑重审、切换维护状态、审批预约、确认完成 |
| 主管部门（ADMIN） | `admin` | `Demo@12345` | 仪器审核、用户/单位启停、运行统计、发布公告、回复建议 |

## 页面清单

- `/`：门户首页（80px 亮蓝通栏顶栏与全站搜索弹层、全幅校园与实验室轮播、通知公告条、仪器预约排行榜、设备状态与运行概览、ECharts 预约数据统计、预约流程、预约入口及右侧快捷服务）
- `/instruments`：预约服务大厅（中文分类筛选、关键词、所属单位、校区、状态、指定可约日期、热门/最新/评分排序）
- `/instruments/:id`：仪器详情与在线预约（顶部水平概览卡含多图缩略图切换与大图放大预览、四分栏：基本信息 / 地图位置 / 服务评价 / 预约时间 7 天周历、右侧热门与公告栏）
- `/overview`：平台概况（运行指标、校区范围、管理单位与学科分类）
- `/downloads`：文档下载（根据系统规则实时生成 `.md` / `.txt` / `.csv` 演示文件下载）
- `/news`：通知公告（支持列表展开与详情深链接 `?id=`）
- `/guide`：帮助指南（预约规则、角色分工、常见问题）
- `/login` / `/register`：登录与普通用户注册（支持 `redirect` 回跳及 401 失效提示）
- `/workspace/user`：普通用户工作台（我的预约、取消、评分、意见建议）
- `/workspace/unit`：管理单位工作台（设备填报/编辑重审、状态切换、预约审批/驳回/确认完成、意见建议）
- `/workspace/admin`：主管部门工作台（数据统计、仪器审核、账号启停、发布公告、回复建议）

## 本地视觉素材来源

全部本地视觉素材均打包在构建产物中，运行时零外网依赖，无参考站素材，且均为**课程演示示意（非实拍）**：

- **门户宽幅轮播图**（`src/assets/portal/`）：`campus-hero.jpg`、`lab-hero.jpg`、`optics-hero.jpg`（原创校园与实验室示意，无文字/水印/校徽）
- **类别环境示意图**（`src/assets/images/`）：`microscope.jpg`、`spectroscopy.jpg`、`chromatography.jpg`、`materials.jpg`、`biology.jpg`、`other.jpg`
- **设备结构示意图**（`src/assets/images/devices/*.svg`）：12 张原创设备矢量示意图（按名称/型号关键词精准匹配）

图标使用 `lucide-vue-next`，顶栏品牌标志为原创内联 SVG 几何标志（`src/components/PortalLogo.vue`）。

## 联调与预留字段说明

- **分类与配图键约定**：`category` 统一使用中文（`显微成像`、`光谱分析`、`色谱质谱`、`材料表征`、`生命科学`、`其他仪器`）；`imageKey` 使用英文键（`microscope` 等）。
- **预留字段 `imageUrl` 与 `imageUrls`**：卡片支持可选 `imageUrl`，详情页多图画廊支持 `imageUrl` 与可选 `imageUrls: string[]`（经 `getSafeSameOriginImageUrl` 严格校验同源相对路径），缺失或加载失败单次回退至本地示意图。
- **统计扩展字段**：`GET /api/stats` 支持 `trend`（近 30 日预约趋势，按预约使用日补零）、`unitUsage`（院级单位预约）、`statusCounts`（`AVAILABLE`/`MAINTENANCE`）；缺失时展示真实空状态，不暴露字段名或伪造数字。
- **通用协议**：接口统一使用相对路径 `/api`，无外层包装；原列表接口返回数组保持兼容，新增分页接口返回 `{ items, page, size, total, totalPages }`；认证头 `Authorization: Bearer <token>`（令牌键 `res_portal_token`）；错误返回 `{ message }` 中文提示。
- **日期传递与页签直达**：列表页“立即预约”会携带 `tab=booking`（及可选 `date=YYYY-MM-DD`）直达详情页“预约时间”页签并贯穿登录回跳。
- **仪器分页接口**：预约大厅、详情页高分推荐、单位设备管理与主管仪器审核均已切换为服务端分页（`GET /api/instruments/page`、`GET /api/manage/instruments/page`），共用组件 `PaginationBar.vue`（默认每页 10 条，可选 20/50，支持页码省略号、总数、键盘与移动端适配）。筛选、排序与每页条数变化会重置回第 1 页；预约大厅 URL 同步 `page`/`size`/`sort` 与筛选条件以支持刷新和浏览器前进/后退。管理分页额外返回当前角色可见范围内不受筛选/分页影响的 `pendingCount` 与 `approvedCount`。**上线顺序：请先部署支持分页接口的后端，再更新前端。** 原全量数组接口保持兼容，运行 `npm test` 会同时执行 `contract.test.mjs` 与 `pagination.test.mjs`。
