# 科研设备共享平台前端（frontend）

基于 Vue 3 + Vite + Vue Router 开发的高校大型科研设备共享门户前端，为 `ResearchEquipmentSharing` 课程项目提供独立原创的中文演示界面。

## 环境要求与快速运行

- Node.js：建议 **Node.js 20.19+** 或 **22.12+**（已在 `v24.20.0` 验证）。

```bash
cd frontend
npm ci
npm run dev
```

开发服务器运行在 `http://localhost:5173`，通过 `vite.config.js` 将 `/api` 代理至后端：
- 默认代理目标：`http://localhost:8080`
- 自定义代理目标：可通过环境变量 `VITE_API_TARGET` 指定（页面请求路径仍保持相对 `/api`）：
  ```powershell
  $env:VITE_API_TARGET="http://127.0.0.1:8080"; npm run dev
  ```

验证与构建：

```bash
npm test                                    # 契约单测（中文分类、配图键映射、热门搜索命中、imageUrl 同源校验）
npm run build                               # 生产构建
node tests/e2e-smoke.mjs dist               # 无头浏览器端到端冒烟（含中文分类筛选、日期传递与竞态、编辑回显、移动端）
node tests/e2e-live.mjs                     # 真实联调端到端（需先启动隔离 H2 后端与指向它的 Vite，见下）
```

运行真实隔离联调（双终端）：

```powershell
# 终端 1：启动仅绑定 127.0.0.1:18080 的 H2 内存测试后端（test classpath）
cd ..\backend
.\mvnw.cmd spring-boot:test-run -D"spring-boot.run.main-class=edu.hebut.equipment.TestBackendApplication"

# 终端 2：启动前端代理到隔离测试后端并运行 14 步端到端测试
cd ..\frontend
$env:VITE_API_TARGET = "http://127.0.0.1:18080"
npm run dev
# 另开终端执行：node tests/e2e-live.mjs
```

`e2e-live.mjs` 会强制校验 `API_URL` 与 `BASE_URL` 均为本机回环地址，并在登录或任何写入前通过无重定向请求比对直连与代理的 `/api/_test/isolation` 随机实例标识，防止误写到其他服务或正式数据库。两个 E2E 脚本均使用独立临时浏览器 Profile 与动态调试端口，不干扰桌面已有浏览器实例。

## 示例账号说明

下表账号**仅适用于隔离的演示/测试种子库**；正式环境账号、数据库与设备资料由负责数据与服务器的队友另行提供，前端不硬编码任何账号凭证：

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 普通用户（USER） | `user` | `Demo@12345` | 预约仪器、查看进度、取消待审、完成后评价、提交建议 |
| 管理单位（UNIT） | `unit` | `Demo@12345` | 维护单位 id=1 的设备、填报/编辑重审、切换维护状态、审批预约、确认完成 |
| 主管部门（ADMIN） | `admin` | `Demo@12345` | 仪器审核、用户/单位启停、运行统计、发布公告、回复建议 |

## 页面清单

- `/`：门户首页（80px 亮蓝通栏顶栏与全站搜索弹层、500px/200px 全幅校园与实验室轮播、白色通知条、仪器预约排行榜、设备状态与运行概览、ECharts 预约数据统计、预约流程、预约入口及右侧快捷服务）
- `/instruments`：预约服务大厅（中文分类筛选、关键词、所属单位、校区、状态、指定可约日期、热门/最新/评分排序）
- `/instruments/:id`：仪器详情与在线预约（顶部水平概览卡含多图缩略图切换与大图放大预览、四分栏：基本信息 / 地图位置 / 服务评价 / 预约时间周历视图、右侧热门与公告栏）
- `/overview`：平台概况（运行指标、校区范围、管理单位与学科分类）
- `/downloads`：文档下载（根据真实系统规则实时生成 `.md` / `.txt` / `.csv` 演示文件下载）
- `/news`：通知公告（支持列表展开与详情深链接 `?id=`）
- `/guide`：帮助指南（预约规则、角色分工、常见问题）
- `/login` / `/register`：登录与普通用户注册（支持 `redirect` 回跳及 401 失效提示）
- `/workspace/user`：普通用户工作台（我的预约、取消、评分、意见建议）
- `/workspace/unit`：管理单位工作台（设备填报/编辑重审、状态切换、预约审批/驳回/确认完成、意见建议）
- `/workspace/admin`：主管部门工作台（数据统计、仪器审核、账号启停、发布公告、回复建议）

## 本地视觉素材来源

全部本地视觉素材均打包在构建产物中，运行时零外网依赖，无参考站素材：

- **门户宽幅轮播图**（`src/assets/portal/`）：
  - `campus-hero.jpg`：AI 生成原创北方高校阳光校园全景示意（无文字/水印/校徽）
  - `lab-hero.jpg`：AI 生成原创现代高校分析测试实验室宽幅示意
  - `optics-hero.jpg`：AI 生成原创光学与工程科研中心中庭宽幅示意
- **类别环境示意图**（`src/assets/images/`）：`microscope.jpg`、`spectroscopy.jpg`、`chromatography.jpg`、`materials.jpg`、`biology.jpg`、`other.jpg`（均为课程演示 AI 生成原创环境示意，明确标注“非实拍”）
- **设备结构示意图**（`src/assets/images/devices/*.svg`）：12 张原创设备矢量示意图（按名称/型号关键词精准匹配）

图标使用 `lucide-vue-next`，顶栏品牌标志为原创内联 SVG 盾形几何标志（`src/components/PortalLogo.vue`）。

## 联调与预留字段说明

- **分类与配图键约定**：`category` 在所有查询、返回及新增/编辑请求体中统一使用**中文**（`显微成像`、`光谱分析`、`色谱质谱`、`材料表征`、`生命科学`、`其他仪器`）；`imageKey` 使用英文键（`microscope` 等）。
- **预留字段 `imageUrl` 与 `imageUrls`（同源静态图片接入口）**：现阶段后端仅返回 `imageKey`；前端仪器卡片支持可选 `imageUrl`，详情页多图画廊支持 `imageUrl` 与可选 `imageUrls: string[]`。前端会执行去重并通过 `getSafeSameOriginImageUrl`（`new URL` 解析比对 `origin`，拒绝协议相对 `//`、反斜线、控制字符与非 `http/https` 协议）校验；缺失或加载失败时单次回退至本地设备示意图 / 类别环境示意图（明确标注非实拍），不产生无限重试。后续正式照片由队友部署至同源静态目录（如反向代理 `/equipment-images/`）后通过上述字段返回即可。
- **统计扩展字段**：`GET /api/stats` 支持 `trend`（近30日预约趋势）、`unitUsage`（院级单位预约）、`statusCounts`（设备状态分布）；缺失时首页展示真实空状态，不伪造数字。
- **通用协议**：所有接口使用相对路径 `/api`，直接接收对象或数组 JSON（无外层包装、无分页）；认证头 `Authorization: Bearer <token>`（令牌键 `res_portal_token`）；错误响应读取 `{ message }` 中文提示，401 自动清理会话并提示重新登录。
- **日期传递**：列表页选定可约日期后，点击卡片/按钮会携带 `?date=YYYY-MM-DD` 进入详情页并贯穿登录回跳。
- **生产部署**：配置反向代理将 `/api` 转发至后端、`/equipment-images/` 指向静态设备照片目录，并将前端 SPA 路由 fallback 到 `index.html`。正式数据库与设备资料由队友负责维护。
