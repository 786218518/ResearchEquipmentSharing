# ResearchEquipmentSharing（科研设备共享平台）

面向高校科研仪器的全栈共享预约课程项目（Vue 3 + Spring Boot 3 + MySQL 8）。支持公开浏览与多维检索、三角色权限隔离、仪器发布审核、7 天周历分时段防并发预约、审批与完成确认、使用评价、通知公告、意见反馈与统计概览。

> **队友交接唯一入口**：请优先阅读 **[docs/handoff.md](docs/handoff.md)**（含从克隆到无 MySQL 本机演示、角色分工、交还清单、验收点与排查指南）。
>
> **接口契约**：[docs/api.md](docs/api.md) ｜ **前端说明**：[frontend/README.md](frontend/README.md)

## 当前状态与说明

- **已验证**：基于内存 H2 隔离测试夹具的后端自动化集成测试、前端契约测试、生产构建、无头浏览器冒烟测试及 16 步真实联调端到端测试。
- **尚未完成**：正式 MySQL 8.0 数据库设计与真实数据、正式设备实拍图、生产服务器部署及正式表结构映射适配。
- **重要边界**：本项目为河北工业大学课程设计演示系统，非学校官方门户；当前设备配图、校区楼室与示例数据均为示意/虚构；`backend/src/test/resources/db/` 下的 SQL 仅作自动测试内存夹具，**禁止用于正式建库**；请勿向仓库提交任何真实凭证。

## 目录结构

- `backend/`：Spring Boot 3.3.5（Java 17）REST 后端、Maven Wrapper（`mvnw` / `mvnw.cmd`）与内存 H2 集成测试
- `frontend/`：Vue 3 + Vite 7 前端（默认 `http://localhost:5173`，通过 `/api` 代理后端）
- `docs/handoff.md`：团队交接总入口
- `docs/api.md`：完整 REST API 规范

## 快速本机无 MySQL 演示（从仓库根目录开始）

环境要求：**JDK 17+**、**Node.js 22.12+**（建议 **24**；Vite 7 最低 20.19+ 或 22.12+）。无需安装 Maven 或 MySQL。

```powershell
# 克隆仓库
git clone https://github.com/vreacode/ResearchEquipmentSharing.git
cd ResearchEquipmentSharing
```

```powershell
# 终端 1（仓库根目录）：启动隔离 H2 内存测试后端（127.0.0.1:18080）
cd backend
.\mvnw.cmd spring-boot:test-run -D"spring-boot.run.main-class=edu.hebut.equipment.TestBackendApplication"
```

```powershell
# 终端 2（仓库根目录）：安装依赖并启动前端（5173 -> 18080）
cd frontend
npm ci
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
```

浏览器打开 `http://localhost:5173`。演示账号（密码均为 `Demo@12345`，仅限内存 H2 测试夹具）：`user`（普通用户）、`unit`（管理单位）、`admin`（主管部门）。重启终端 1 即可重置数据。

## 连接正式外部 MySQL（后续对接用）

后端默认 `spring.sql.init.mode=never`，启动不会建表、清库或导入示例数据，且不内置默认 `root` 账号：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 正式后端监听端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/research_equipment?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` | 外部 MySQL JDBC 连接串（按正式环境策略配置 TLS/SSL） |
| `DB_USER` | 空（必填） | 最小权限数据库账号 |
| `DB_PASSWORD` | 空（必填） | 数据库密码 |
| `TOKEN_TTL_HOURS` | `24` | 登录令牌有效期（小时） |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许跨域来源 |

```powershell
# 正式后端启动示例（仓库根目录）
cd backend
$env:DB_URL = "jdbc:mysql://<db-host>:3306/<db-name>?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
$env:DB_USER = "<app-user>"
$env:DB_PASSWORD = "<app-password>"
.\mvnw.cmd spring-boot:run
```

## 常用构建与测试命令

```powershell
# 后端测试与打包（新终端从仓库根目录开始，产物不含测试 SQL 夹具与测试启动类）
cd backend
.\mvnw.cmd test
.\mvnw.cmd -DskipTests package
```

```powershell
# 前端测试与构建（新终端从仓库根目录开始；首次需先执行 npm ci，已有 Vite 运行中时勿重复 npm ci）
cd frontend
npm ci
npm test
npm run build
```

完整 16 步真实端到端测试、端口排查与各成员交接清单见 [docs/handoff.md](docs/handoff.md)。
