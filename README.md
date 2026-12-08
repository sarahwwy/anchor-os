# AnchorOS（锚点）· 全维度个人管理平台 V2

> 把飘散的念头收拢到停车场，把每天的主线定住，把微小的推进变成可见的积累。

## 项目定位

AnchorOS 是一个按领域演进的全维度个人管理控制台（**今日中枢 / 主线拆解 / 想法与知识 / 生活节律 / 每日复盘 / 求职投递看板**），前后端分离、H2 本地文件库零配置持久化，采用纯净白现代极简效率风，并支持 **清朗蓝 / 暖煦橙** 双主色切换与 **浅色 / 深色** 外观切换：

1. **今日中枢（Hub）**：置顶唯一核心主线锚点与里程碑总进度、今日 1~3 件可执行聚焦任务、内嵌 25 分钟番茄专注计时器、今日生活基本盘微行、极速想法停车场与今日精力快速打点，支持 `⌘K` / `Ctrl+K` 全局速记与跳转。
2. **主线拆解（`mainline`）**：阶段里程碑（M1–M4）步骤拆解、进度跟踪，以及一键将拆解步骤推入「今日聚焦」。
3. **想法与知识（`inbox`）**：1 秒记录模糊想法、工作待办、生活琐事与情绪，支持筛选搜索、一键提拔为今日任务、或一键沉淀为结构化知识卡片。
4. **求职投递看板（`pipeline`）**：阶段主线插件，支持「看板视图 / 表格视图」双视图切换、四阶段漏斗流转（已投递 / 约面中 / 面试推进 / Offer）、岗位面试复盘与一键推送下一步至今日聚焦。
5. **生活节律（`life`）**：7 天轻量习惯打卡矩阵与完成率统计，与今日中枢实时联动。
6. **每日复盘（`review`）**：14 天精力评分 × 主线产出 SVG 组合趋势图 + 今日已完成任务参考 + 「今日推进 / 岔路觉察」双栏记录 + 按精力筛选的足迹时间轴。

---

## 技术栈

* **后端**：Java 21 + Spring Boot 3.3.5 + **MyBatis-Plus 3.5.9** + H2 本地文件数据库（开启 `MODE=MySQL` + 显式 `schema.sql` 建表，数据持久化在 `backend/data/anchoros.mv.db`，后续切换 MySQL 仅需在 `application.yml` 替换数据源配置）
* **前端**：Vue 3 + Vite + **Naive UI**（纯净白极简效率设计系统，支持清朗蓝 / 暖煦橙双主色与浅色 / 深色模式）

---

## 目录结构

```text
anchor-os/
├── backend/                     # Spring Boot 3 后端
│   ├── pom.xml
│   └── src/main/java/com/anchoros/
│       ├── common/              # 统一响应 ApiResponse、全局异常、CORS、概览统计、引导数据
│       ├── mainline/            # 唯一主线、今日聚焦任务、番茄计数、阶段里程碑
│       ├── inbox/               # 思维倾倒箱（想法停车场）& 知识沉淀卡片
│       ├── pipeline/            # 阶段主线插件：求职投递与面试复盘看板
│       ├── life/                # 生活节律：轻量习惯与 7 天打卡矩阵
│       └── review/              # 每日极简复盘 & 14 天趋势聚合
└── frontend/                    # Vue 3 + Vite 前端
    ├── vite.config.js           # /api 代理至 localhost:8080
    └── src/
        ├── api/client.js        # REST API 封装
        ├── components/          # HubView / WorkView / MindView / PipelineView / LifeView / ReviewView
        └── styles/main.css      # 纯净白极简效率设计系统（清朗蓝 / 暖煦橙 + 浅/深色）
```

---

## 本地启动方式

### 1. 启动后端（需要 JDK 21 & Maven 3.9+）

```bash
cd backend
mvn spring-boot:run
```

* 后端默认监听 `http://localhost:8080`
* H2 控制台地址：`http://localhost:8080/h2-console`（JDBC URL：`jdbc:h2:file:./data/anchoros`，用户名 `sa`，密码留空）

### 2. 启动前端（需要 Node.js 20+）

```bash
cd frontend
npm install
npm run dev
```

* 前端默认监听 `http://localhost:5173`，打开浏览器访问即可。

### 3. 运行后端集成测试

```bash
cd backend
mvn test
```

---

## 核心 API 列表

| 模块 | 方法 | 路径 | 说明 |
| :--- | :--- | :--- | :--- |
| 概览 | `GET` | `/api/summary` | 获取主线天数、今日聚焦、里程碑、停车场、习惯与求职漏斗概览 |
| 主线 | `GET / PUT` | `/api/mainline/goal` | 获取 / 更新当前唯一核心主线与阶段检查点 |
| 聚焦 | `GET / POST` | `/api/mainline/tasks` | 查询指定日期 / 新增今日聚焦任务 |
| 聚焦 | `PATCH` | `/api/mainline/tasks/{id}/toggle` | 切换任务完成状态 |
| 聚焦 | `PATCH` | `/api/mainline/tasks/{id}/pomodoro` | 完成 1 个番茄专注并累加计数 |
| 聚焦 | `DELETE` | `/api/mainline/tasks/{id}` | 删除聚焦任务 |
| 里程碑 | `GET` | `/api/mainline/milestones` | 查询阶段里程碑及拆解步骤 |
| 里程碑 | `POST` | `/api/mainline/milestones/{id}/steps` | 追加拆解步骤 |
| 里程碑 | `PATCH` | `/api/mainline/milestones/steps/{stepId}/toggle` | 切换步骤完成状态 |
| 里程碑 | `POST` | `/api/mainline/milestones/steps/{stepId}/push-today` | 一键将步骤推入今日聚焦 |
| 思维 | `GET / POST` | `/api/inbox/thoughts` | 查询 / 录入想法停车场条目 |
| 思维 | `POST` | `/api/inbox/thoughts/{id}/promote` | 一键提拔想法为今日主线聚焦任务 |
| 思维 | `POST` | `/api/inbox/thoughts/{id}/to-note` | 一键将想法沉淀为知识卡片 |
| 思维 | `PATCH` | `/api/inbox/thoughts/{id}/status` | 修改想法状态（`PARKED` / `NOTED` / `DONE` / `DROPPED`） |
| 知识 | `GET / POST / PUT / DELETE` | `/api/inbox/notes` | 知识沉淀卡片增删改查 |
| 求职 | `GET / POST / PUT / DELETE` | `/api/pipeline/jobs` | 求职投递记录增删改查 |
| 求职 | `PATCH` | `/api/pipeline/jobs/{id}/stage` | 推进岗位阶段（`APPLIED` / `SCHEDULED` / `INTERVIEW` / `OFFER`） |
| 求职 | `POST` | `/api/pipeline/jobs/{id}/push-today` | 将岗位下一步行动推入今日聚焦 |
| 生活 | `GET / POST / DELETE` | `/api/life/habits` | 查询 7 天习惯打卡矩阵 / 新增与删除习惯 |
| 生活 | `POST` | `/api/life/habits/{id}/toggle` | 切换指定日期的习惯打卡状态 |
| 复盘 | `GET / PUT` | `/api/reviews` | 查询近期复盘 / 保存当日复盘 |
| 复盘 | `GET` | `/api/reviews/trend?days=14` | 获取最近 14 天精力与主线完成趋势数据 |
