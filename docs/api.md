# 科研设备共享平台 API 文档

所有接口统一前缀 `/api`，本地默认监听 `http://localhost:8080`（前端 Vite 5173 代理 `/api`）。

## 通用约定

- **返回格式**：直接返回对象或数组 JSON，无外层包装、无分页。列表无数据时返回 `[]`。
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
| GET | `/api/instruments` | 公开 | 可选查询参数：`q`, `category`, `unitId`, `campus`, `date` (`YYYY-MM-DD`, 当天至少有1个可约时段), `status` (`AVAILABLE`/`MAINTENANCE`) | `200 Instrument[]`（仅 `reviewStatus=APPROVED`） |
| GET | `/api/instruments/{id}` | 公开 | 无 | `200 Instrument`（未通过审核的仪器仅本单位 `UNIT` 或 `ADMIN` 可见，否则 `404`） |
| GET | `/api/manage/instruments` | `UNIT`/`ADMIN` | 无 | `200 Instrument[]`（`UNIT` 仅本单位，`ADMIN` 全平台） |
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
