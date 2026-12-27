# 跨角色交接文档（Handoff）

完整 REST 接口定义见 [api.md](api.md)。

## 交付边界说明

- **成员二负责范围**：前后端功能实现与完整源码、REST API 契约、后端自动化集成测试与隔离联调启动类（内存 H2 隔离夹具）。
- **不在本交付范围内**：正式数据库设计与建库/建表/迁移/正式数据脚本、线上部署运维、实验报告与 UML 图。
- **测试夹具与测试启动类隔离**：`backend/src/test/resources/db/` 下的 `schema.sql`、`seed.sql` 以及 `TestBackendApplication`、`TestDatabaseInitializer` 均位于 `test` classpath，**不会打入正式包**（`backend/target/research-equipment-sharing-1.0.0.jar`），正式后端启动默认 `spring.sql.init.mode=never`。

---

## 隔离联调启动（仅限本地 H2 内存库，不影响外部数据库）

后端提供仅在 `test` classpath 下生效的 `TestBackendApplication`，强制只允许 `jdbc:h2:mem:` 内存数据源、只绑定 `127.0.0.1`（默认端口 `18080`）：

```powershell
# 终端 1：启动隔离 H2 测试后端（127.0.0.1:18080）
cd backend
.\mvnw.cmd spring-boot:test-run -D"spring-boot.run.main-class=edu.hebut.equipment.TestBackendApplication"
```

```powershell
# 终端 2：启动前端并指向隔离测试后端（与正式 8080 配置区分）
cd frontend
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

> 正式联调与部署时请**不要**使用 `TestBackendApplication`，应使用正式包 `research-equipment-sharing-1.0.0.jar` 或 `spring-boot:run`（默认监听 `8080`），并通过 `DB_URL` / `DB_USER` / `DB_PASSWORD` 连接数据库同学提供的外部 MySQL 8.0（MySQL 默认端口 `3306`）。

---

## 致数据库同学：当前临时 JDBC 映射依赖

正式表名、字段名与索引设计均以数据库同学方案为准，**不要求按测试夹具设计**。以下仅列出现有后端代码所依赖的逻辑实体、约束与接入位置，供对接或改造持久化 SQL 时核对：

### 1. 关键字段、类型与约束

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

### 2. 散列、时区与持久层替换位置

- **密码散列**：Spring Security `BCryptPasswordEncoder`（`AppConfig.java`），正式库写入账号时请存 BCrypt 散列值。
- **时区约定**：JVM 与 Jackson 均固定 `Asia/Shanghai`（`+08:00`），JDBC URL 需带 `serverTimezone=Asia/Shanghai`。预约与时段开放窗口统一为今天至 `+29` 天（含今天共 30 天）。
- **持久层集中位置（均使用 `JdbcTemplate` + 参数绑定）**：
  - `backend/src/main/java/edu/hebut/equipment/service/AuthService.java`
  - `backend/src/main/java/edu/hebut/equipment/service/InstrumentService.java`
  - `backend/src/main/java/edu/hebut/equipment/service/BookingService.java`
  - `backend/src/main/java/edu/hebut/equipment/service/ContentService.java`
- **替换步骤**：确认正式 schema 后，仅需在上述 4 个 Service 中调整 SQL 表名/列名，并同步更新 `backend/src/test/resources/db/schema.sql` 夹具以验证测试通过。

---

## 致成员一（服务器与设备数据）

- **设备字段与 DTO**：详见 [api.md](api.md#仪器管理与检索) 的 `Instrument` 对象，返回直接为 JSON 对象/数组，无包装层。
- **可选同源图片字段（预留）**：前端卡片支持可选 `imageUrl`，详情页多图画廊支持 `imageUrl` 与可选 `imageUrls: string[]`（仅接受严格同源相对路径如 `/equipment-images/123.jpg`，经 `URL` 解析校验 `origin` 并拒绝 `//`/反斜线/控制字符）；缺失或加载失败自动回退本地设备 SVG 示意图与类别环境 `.jpg` 示意图（标注非实拍），不会无限重试。正式设备照片与数据库仍由队友维护。
- **分类与 `imageKey` 对应关系**：
  - `显微成像` -> `microscope`
  - `光谱分析` -> `spectroscopy`
  - `色谱质谱` -> `chromatography`
  - `材料表征` -> `materials`
  - `生命科学` -> `biology`
  - `其他仪器` -> `other`
- **Vite 代理与环境示例（`vite.config.js`）**：
  ```js
  server: {
    port: 5173,
    proxy: {
      '/api': { target: process.env.VITE_API_TARGET || 'http://localhost:8080', changeOrigin: true }
    }
  }
  ```
- **环境要求**：Vite 7 需 Node.js `20.19+` 或 `22.12+`，建议 `24`。

---

## 致成员三（测试与文档）

- **角色枚举**：`USER`（普通用户）、`UNIT`（管理单位）、`ADMIN`（主管部门）。
- **隔离联调后端**：使用上文 `mvnw.cmd spring-boot:test-run` 命令启动在 `http://127.0.0.1:18080`（内存 H2 夹具）。
- **常用接口与预期状态码**：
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

---

## 致统筹（验收和部署）

- **构建产物**：`backend/target/research-equipment-sharing-1.0.0.jar`（通过 `cd backend && .\mvnw.cmd -B clean package` 生成；已排除测试 SQL 夹具及测试启动类）。
- **端口与反代**：Spring Boot 正式后端默认 `8080`，MySQL 8.0 数据库默认 `3306`，前端 `5173`，反代前缀 `/api -> http://localhost:8080`（隔离联调 H2 测试后端为 `127.0.0.1:18080`）。
- **无敏感信息只读验证请求**：
  - `GET http://127.0.0.1:18080/api/units`（隔离联调）或 `http://localhost:8080/api/units`（正式，预期 `200` 数组）
  - `GET /api/instruments`（预期 `200` 数组，仅含 `APPROVED`）
  - `GET /api/news`（预期 `200` 数组）
  - `GET /api/stats`（预期 `200` 统计对象）
