# ResearchEquipmentSharing（科研设备共享平台）

面向高校科研仪器的全栈共享预约平台（Vue 3 + Spring Boot 3 + MySQL 8）。支持公开浏览与多维检索、三角色权限隔离、仪器发布审核、分时段防并发预约、审批与完成确认、使用评价、通知公告、意见反馈与统计概览。

- 接口规范：[docs/api.md](docs/api.md)
- 跨角色交接与数据库接入说明：[docs/handoff.md](docs/handoff.md)

## 目录说明

- `backend/`：Spring Boot 3.3.5（Java 17）REST 后端源码、Maven Wrapper（`mvnw` / `mvnw.cmd`）与自动化集成测试（测试夹具位于 `backend/src/test/resources/db/`，不打入正式包）
- `frontend/`：Vue 3 + Vite 7 前端（默认监听 `http://localhost:5173`，代理 `/api` 至 `http://localhost:8080`）
- `docs/api.md`：REST API 契约
- `docs/handoff.md`：数据库同学、成员一、成员三与统筹的交接说明

## 环境要求

- **后端**：JDK 17+（自带 Maven Wrapper，无需全局安装 Maven）
- **数据库**：外部 MySQL 8.0+（正式库结构与正式数据由数据库同学维护；本后端正常启动不会建表、清库或导入示例数据）
- **前端**：Vite 7 要求 **Node.js 20.19+ 或 22.12+**，建议使用 **Node.js 24**

## 环境变量配置

后端通过环境变量连接外部 MySQL，**不内置默认 `root` 账号或密码**：

| 变量名 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端监听端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/research_equipment?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true` | 外部 MySQL JDBC 连接串 |
| `DB_USER` | 空（必填） | 数据库用户名（请使用最小权限应用账号） |
| `DB_PASSWORD` | 空（必填） | 数据库密码 |
| `TOKEN_TTL_HOURS` | `24` | 登录令牌有效期（小时） |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许跨域来源 |

> 应用默认设置 `spring.sql.init.mode=never`，启动时不会执行任何 DDL/DML 脚本。

## 启动后端

```powershell
cd backend
$env:DB_URL = "jdbc:mysql://<db-host>:3306/<db-name>?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USER = "<app-user>"
$env:DB_PASSWORD = "<app-password>"
.\mvnw.cmd spring-boot:run
```

Linux/macOS 使用 `./mvnw spring-boot:run`。

构建可执行包：

```powershell
cd backend
.\mvnw.cmd -DskipTests package
```

产物位于 `backend/target/research-equipment-sharing-1.0.0.jar`（不含任何测试夹具 SQL）。

## 启动前端

```powershell
cd frontend
npm ci
npm run dev
```

构建生产包：

```powershell
cd frontend
npm run build
```

## 运行自动化测试与隔离联调

测试使用内存 H2（MySQL 兼容模式）并加载 `backend/src/test/resources/db/` 下的隔离测试夹具，**不连接或修改任何外部数据库**：

```powershell
cd backend
.\mvnw.cmd test
```

如需在不连接外部 MySQL 的情况下启动后端供前端隔离联调（仅绑定 `127.0.0.1:18080`，启动类仅在 `test` classpath，不进入正式 jar）：

```powershell
# 后端（终端 1）
cd backend
.\mvnw.cmd spring-boot:test-run -D"spring-boot.run.main-class=edu.hebut.equipment.TestBackendApplication"

# 前端（终端 2）
cd frontend
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

演示/测试夹具账号（仅存在于内存测试夹具中，正式账号与数据由数据库同学提供）：

- `user`（`USER`） / `unit`（`UNIT`，所属单位 id=1） / `admin`（`ADMIN`），测试夹具密码均为 `Demo@12345`

## 三角色业务演示路径

1. **普通用户（`USER`）**：浏览公开仪器、按分类/校区/状态/可约日期筛选、查看详情与评价 -> 登录后在未来 30 天内预约未开始的整点时段 -> 取消待审预约 -> 对已完成预约提交 1~5 星评价 -> 提交意见反馈并查看回复。
2. **管理单位（`UNIT`）**：查看本单位全部仪器（含待审/驳回原因）-> 新增或编辑仪器（提交后自动进入 `PENDING`）-> 切换 `AVAILABLE`/`MAINTENANCE` -> 审批本单位待审预约（拒绝必填理由）-> 将已通过预约确认完成。
3. **主管部门（`ADMIN`）**：审核待审仪器（通过或填写驳回原因）-> 查看全平台预约与仪器 -> 管理普通用户与管理单位账号启用/禁用（禁用立即生效）-> 发布通知公告并回复意见反馈。
