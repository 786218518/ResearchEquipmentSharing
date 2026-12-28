# 科研设备共享平台 API 文档

所有接口统一前缀 `/api`，本地默认监听 `http://localhost:8080`（前端 Vite 5173 代理 `/api`）。

## 通用约定

- **返回格式**：默认直接返回对象或数组 JSON，无外层包装；新增的仪器分页接口（`GET /api/instruments/page`、`GET /api/manage/instruments/page`）返回分页对象 `{items,page,size,total,totalPages}`（管理分页额外含 `pendingCount`、`approvedCount`）。数组列表无数据时返回 `[]`，分页空结果 `totalPages=0`。
- **错误格式**：返回非 `2xx` HTTP 状态码与 `{ "message": "中文错误信息" }`。
- **鉴权方式**：登录返回 `{ "token": "...", "user": { ... } }`，后续受保护请求携带请求头 `Authorization: Bearer <token>`。
- **时间与时区**：统一按北京时间（`Asia/Shanghai`），日期格式 `YYYY-MM-DD`，时间格式 `HH:mm`，时间戳 ISO 8601（如 `2026-12-27T16:40:00+08:00`）。
- **角色枚举**：`USER`（普通用户）、`UNIT`（管理单位）、`ADMIN`（主管部门）。
- **分类与配图键映射**：
  - `显微成像` -> `microscope`
  - `光谱分析` -> `spectroscopy`
  - `色谱质谱` -> `chromatography`
  - `材料表征` -> `materials`
  - `生命科学` -> `biology`
  - `其他仪器` -> `other`
- **校区**：`北辰校区` / `红桥校区`。
- **bookingCount 口径**：计入有效占用与已完成预约（`PENDING`、`APPROVED`、`COMPLETED`）。

## 公开只读助手（已集成，可选模型）

默认无需模型即可查询。已在本机通过页面验证第三方意图分类，尚未接入正式数据库或部署。以下示例使用无密钥模式。按[交接文档](handoff.md)第 2 节启动内存 H2 测试后端，另开 PowerShell，在确认隔离后试用。

```powershell
$root = 'http://127.0.0.1:18080/api'
$check = Invoke-RestMethod "$root/_test/isolation"
if (-not $check.isolated -or $check.database -ne 'h2-mem') { throw '请检查隔离环境' }
$body = @{question='PCR仪明天上午有空吗？'} | ConvertTo-Json
Invoke-RestMethod "$root/assistant/ask" -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) | ConvertTo-Json -Depth 5
```

`GET /api/assistant/status` 无需登录，不访问网关、不消耗额度。打开面板时检查一次。若配置有效且当前允许发起新请求，返回 `{"enabled":true,"model":"gpt-6.1-sol"}`，只有允许公开的型号才含 `model`。未配置、配置无效、忙碌、冷却或额度耗尽时返回 `{"enabled":false}`。状态只反映本地判定，不保证网关可达。状态异常时面板保留原有常用问题。

`POST /api/assistant/ask` 无需登录。请求 `{"question":"这台明天上午有空吗？","instrumentId":11}`。问题为去除首尾空白后 1～300 字符的字符串。可选正整数 `instrumentId` 用于详情页未指名设备的追问。客户端不能指定模型或网关。参数无效返回 `400 {"message":"..."}`。以下为 200 示例（日期和时段仅示意）：

```json
{
  "answer": "2026-12-28上午的空闲开始时间如下，请以提交时的状态为准。",
  "mode": "local",
  "instruments": [{
    "id": 11, "name": "实时荧光定量PCR仪", "model": "CFX Opus 96",
    "campus": "北辰校区", "location": "生命科学楼 B110", "status": "AVAILABLE",
    "date": "2026-12-28", "availableStarts": ["08:00", "09:00", "10:00", "11:00"]
  }],
  "links": [{"label": "仪器预约", "path": "/instruments"}]
}
```

- 仅当 `mode` 为 `ai` 且配置的模型在公开名单内时，响应才含顶层 `aiModel`（当前仅允许 `gpt-6.1-sol`）。来源标签以本次回答为准。模型只可返回单个大写英文意图标签，附加解释或其他文本将触发本地回退。
- `answer` 按纯文本展示，两数组始终存在。链接由后端固定为 `/instruments`、`/guide`、`/news`、`/workspace/user`，工作台仍需登录。前端仅导航至受信本地路由。
- 按已审核公开目录匹配名称、常用别名、型号、分类、校区和地点，最多返回 5 台。支持“扫描电镜在哪儿？”“明天北辰校区有哪些显微镜可约？”以及今天、后天、大后天、YYYY-MM-DD、上午（12 点前）、下午（12 点起）。未指定日期的空闲查询默认今天。一次查询一天，范围为北京时间今天至 +29 天。维护中（`MAINTENANCE`）无空闲时段。`AVAILABLE` 仅指设备状态。日期为 null 表示未查时段，有日期且开始时间为空表示所查范围无可用时段。
- “最近有哪些公告？”显示最新三条标题。预约、取消、评价流程可问答。仅支持有限关键词和单一意图，不查询私人记录，不代办操作。目录和时段沿用本地服务，在内存中过滤候选设备，正式库、真实设备资料和图片仍待对接。
- `local` 为本地结果。缺少任一配置时完全本地运行。可选服务端环境变量 `AI_BASE_URL`（受信 HTTPS 基址，含服务商要求的版本前缀，自动追加 `/chat/completions`）、`AI_MODEL`、`AI_API_KEY` 必须全部配置。密钥仅放服务端环境，禁止写入前端、仓库或日志。
- 明确问题如“怎么取消我的预约？”直接由本地规则回答。仅对同时命中领域对象与流程线索的模糊问法尝试模型分类。例如“机器用完了去哪儿打分？”只提取“机器、用完、打分”，“计划变了，还没批，能撤回申请吗？”只提取“申请、计划变了、没批、撤回”。只传固定词表中的词组，不发送原文、登录令牌、设备详情或个人记录。
- 通过 `https://apifuli.com/v1` 调用 `gpt-6.1-sol` 的本机页面验证中，“机器用完了去哪儿打分？”和“计划变了，还没批，能撤回申请吗？”分别命中评价和取消预约意图，来源为 `ai`。查询“明天北辰校区有哪些显微镜可约？”仍为 `local`。两例分类结果不足以估计整体准确率，未核实费用或免费额度。
- `ai` 表示采用模型的预约（BOOK）、取消（CANCEL）、评价（RATE）或公告（NEWS）标签，含缓存命中。答复、公告、卡片和链接仍全部取自本地。缺少配置时模糊问题在本地提示澄清。UNKNOWN、非法输出、超时、429、服务异常、忙碌或限额时返回 `fallback` 并提示澄清。无重定向，连接限 2 秒，总等待限 4 秒，输出限 8 token，响应体上限 16 KiB。
- 单个后端进程的所有访客共用保护额度。只允许一个模型请求在途，其余模型请求立即回退。滚动 60 秒最多尝试 5 次，北京时间每天最多 30 次，失败也计数。收到 429 后暂停新调用 60 秒。只按白名单词组缓存成功意图 5 分钟，最多 32 条，不缓存问题原文、仪器、时段或公告。本地查询和缓存命中不消耗调用额度。
- 保护状态仅驻留内存，重启即重置，多进程不共享。它只限制该助手的调用尝试，无法保证供应商免费，也不能替代供应商账户限额或多实例统一计费控制。
- 在 `backend` 执行 `.\mvnw.cmd -o clean test package`（需已缓存依赖）。测试仅用 H2 和本机环回 HTTP 模拟服务，Maven 测试进程排除上述三个环境变量。

## 认证、用户与单位

| 方法 | 路径 | 权限 | 请求体 | 返回 |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/login` | 公开 | `{username,password}` | `200 {token,user}` |
| POST | `/api/auth/register` | 公开 | `{username,password,name}` | `201 User`（固定角色 `USER`） |
| GET | `/api/auth/me` | 登录 | 无 | `200 User` |
| POST | `/api/auth/logout` | 登录 | 无 | `204`（立即失效当前令牌） |
| GET | `/api/users` | `ADMIN` | 无 | `200 User[]` |
| PATCH | `/api/users/{id}/enabled` | `ADMIN` | `{enabled:boolean}` | `200 User`（禁用时立即吊销该用户所有令牌；不可修改 `ADMIN`） |
| GET | `/api/units` | 公开 | 无 | `200 [{id,name}]` |

`User` 结构：
```json
{
  "id": 1,
  "username": "user",
  "name": "林知行",
  "role": "USER",
  "unitId": null,
  "unitName": null,
  "enabled": true
}
```

## 仪器管理与检索

| 方法 | 路径 | 权限 | 参数 / 请求体 | 返回 |
| --- | --- | --- | --- | --- |
| GET | `/api/instruments` | 公开 | 可选查询参数：`q`, `category`, `unitId`, `campus`, `date` (`YYYY-MM-DD`, 当天至少有1个可约时段), `status` (`AVAILABLE`/`MAINTENANCE`) | `200 Instrument[]`（仅 `reviewStatus=APPROVED`，按 `id` 升序） |
| GET | `/api/instruments/page` | 公开 | 可选查询参数：`q`, `category`, `unitId`, `campus`, `date`, `status`, `sort`（`popular` 默认：预约数降序再 `id` 升序；`latest`：`id` 降序；`rating`：一位小数评分降序再评价数降序再 `id` 升序）, `page`（默认 `1`，`>=1`）, `size`（默认 `10`，`1..100`） | `200 {items:Instrument[],page,size,total,totalPages}`（数据库端计数与分页，日期条件在计数前生效；空结果 `totalPages=0`，合法超末页返回请求页与空 `items`；非法分页/枚举返回 `400`） |
| GET | `/api/instruments/{id}` | 公开 | 无 | `200 Instrument`（未通过审核的仪器仅本单位 `UNIT` 或 `ADMIN` 可见，否则 `404`） |
| GET | `/api/manage/instruments` | `UNIT`/`ADMIN` | 无 | `200 Instrument[]`（`UNIT` 仅本单位，`ADMIN` 全平台） |
| GET | `/api/manage/instruments/page` | `UNIT`/`ADMIN` | 可选查询参数：`reviewStatus`（`PENDING`/`APPROVED`/`REJECTED`）, `page`（默认 `1`，`>=1`）, `size`（默认 `10`，`1..100`） | `200 {items:Instrument[],page,size,total,totalPages,pendingCount,approvedCount}`（按 `id` 降序；`pendingCount`/`approvedCount` 为当前角色可见范围内不受筛选或分页影响的总量；`UNIT` 仅本单位） |
| POST | `/api/instruments` | `UNIT` | `{name,model,category,lab,campus,location,description,specs,imageKey,status,openStart,openEnd}` | `201 Instrument`（单位从登录推断，`reviewStatus=PENDING`） |
| PUT | `/api/instruments/{id}` | `UNIT`（本单位） | 同上 | `200 Instrument`（修改后重置为 `PENDING` 待审核） |
| POST | `/api/instruments/{id}/review` | `ADMIN` | `{approved:boolean,reason}` | `200 Instrument`（仅 `PENDING` 状态可审核；驳回必须填写 `reason`） |
| PATCH | `/api/instruments/{id}/status` | `UNIT`（本单位） | `{status}` | `200 Instrument`（`AVAILABLE`/`MAINTENANCE`） |
| GET | `/api/instruments/{id}/slots` | 公开 | `date=YYYY-MM-DD` | `200 [{start,end,available:boolean}]` |
| GET | `/api/instruments/{id}/ratings` | 公开 | 无 | `200 [{id,userName,score,comment,createdAt}]` |

`Instrument` 结构：
```json
{
  "id": 1,
  "name": "场发射扫描电子显微镜",
  "model": "GeminiSEM 500",
  "category": "显微成像",
  "unitId": 1,
  "unitName": "分析测试中心",
  "lab": "微纳表征实验室",
  "campus": "北辰校区",
  "location": "实验楼 A302",
  "description": "...",
  "specs": "...",
  "imageKey": "microscope",
  "status": "AVAILABLE",
  "reviewStatus": "APPROVED",
  "reason": null,
  "openStart": "09:00",
  "openEnd": "17:00",
  "rating": 4.8,
  "reviewCount": 2,
  "bookingCount": 3
}
```

## 预约与评价

| 方法 | 路径 | 权限 | 请求体 | 返回 |
| --- | --- | --- | --- | --- |
| POST | `/api/bookings` | `USER` | `{instrumentId,date,start,purpose}` | `201 Booking`（限今天至 `+29` 天含今天共 30 天内、未过去、严格 `00:00`~`23:00` 整点、开放时段内、已审核且可用） |
| GET | `/api/bookings` | 登录 | 无 | `200 Booking[]`（按角色限定本人 / 本单位 / 全平台） |
| POST | `/api/bookings/{id}/review` | `UNIT`（本单位） | `{approved:boolean,reason}` | `200 Booking`（仅 `PENDING` 可审批；拒绝必填 `reason` 并释放时段） |
| POST | `/api/bookings/{id}/cancel` | `USER`（本人） | 无 | `200 Booking`（仅 `PENDING` 可取消并释放时段） |
| POST | `/api/bookings/{id}/complete` | `UNIT`（本单位） | 无 | `200 Booking`（仅 `APPROVED` 可确认完成） |
| POST | `/api/bookings/{id}/rating` | `USER`（本人） | `{score,comment}` | `201 Rating`（仅 `COMPLETED` 且每笔预约仅一次，`score` 1~5） |

并发防重：预约创建在事务中对 `instruments` 行加 `FOR UPDATE` 悲观锁，并由 `bookings` 表 `(instrument_id, booking_date, start_time, active_slot)` 唯一索引兜底。拒绝/取消后将 `active_slot` 置为 `NULL`，自动释放时段。

## 公告、反馈与统计

| 方法 | 路径 | 权限 | 请求体 | 返回 |
| --- | --- | --- | --- | --- |
| GET | `/api/news` | 公开 | 无 | `200 [{id,title,content,createdAt}]` |
| POST | `/api/news` | `ADMIN` | `{title,content}` | `201 News` |
| POST | `/api/feedback` | `USER`/`UNIT` | `{content}` | `201 Feedback` |
| GET | `/api/feedback` | 登录 | 无 | `200 [{id,userName,content,reply,createdAt}]`（本人或 `ADMIN` 全部） |
| POST | `/api/feedback/{id}/reply` | `ADMIN` | `{reply}` | `200 Feedback` |
| GET | `/api/stats` | 公开 | 无 | `200 {instrumentCount,unitCount,bookingCount,completedCount,categories:[{name,count}],topInstruments:[{id,name,count}],trend:[{date,count}],unitUsage:[{name,count}],statusCounts:[{name,count}]}`（`trend` 为北京时区近30个自然日含今天按预约使用日补零；`unitUsage`/`trend`/`topInstruments` 仅统计 `APPROVED` 仪器且口径为 `PENDING`/`APPROVED`/`COMPLETED`；`statusCounts` 固定含 `AVAILABLE` 与 `MAINTENANCE`） |
