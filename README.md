# AnchorOS（锚点）· 个人管理平台 V1

> 把飘散的念头收拢到停车场，把每天的主线定住，把微小的推进变成可见的积累。

## 项目定位

AnchorOS 是一个按领域演进的全维度个人管理平台（思维 / 主线工作 / 生活 / 复盘）。
**V1 版本**严格聚焦最先解决痛点的 3 个核心模块，前后端分离、本地零配置运行：

1. **主线锁定区（`mainline`）**：置顶当前阶段唯一核心主线 + 今日 1~3 件可执行小动作（带超额温和提醒与进度条）。
2. **思维倾倒箱 / 想法停车场（`inbox`）**：1 秒记录模糊想法、工作待办、生活琐事与情绪，支持一键将有效想法提拔为今日主线任务。
3. **每日极简复盘（`review`）**：1~5 档精力/心态打点 + 「今日推进」与「岔路觉察」双栏记录 + 最近 14 天时间轴。

---

## 技术栈

* **后端**：Java 21 + Spring Boot 3.3.5 + Spring Data JPA + H2 本地文件数据库（数据持久化在 `backend/data/anchoros.mv.db`，后续切换 MySQL 仅需在 `application.yml` 替换数据源配置）
* **前端**：Vue 3 + Vite + 原生 CSS

---

## 目录结构

```text
anchor-os/
├── backend/                     # Spring Boot 3 后端
│   ├── pom.xml
│   └── src/main/java/com/anchoros/
│       ├── common/              # 统一响应 ApiResponse、全局异常处理、CORS、概览统计、引导数据
│       ├── mainline/            # 主线目标 & 今日聚焦任务
│       ├── inbox/               # 思维倾倒箱 & 提拔为主线任务
│       └── review/              # 每日极简复盘
└── frontend/                    # Vue 3 + Vite 前端
    ├── vite.config.js           # /api 代理至 localhost:8080
    └── src/
        ├── api/client.js        # REST API 封装
        ├── components/          # MainlinePanel / InboxPanel / ReviewPanel / BlueprintPanel
        └── styles/main.css      # 纸墨风设计系统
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

| 方法 | 路径 | 说明 |
| :--- | :--- | :--- |
| `GET` | `/api/summary` | 获取主线天数、今日完成数、停车场数量等概览 |
| `GET / PUT` | `/api/mainline/goal` | 获取 / 更新当前唯一核心主线 |
| `GET / POST` | `/api/mainline/tasks` | 查询指定日期 / 新增今日聚焦任务 |
| `PATCH` | `/api/mainline/tasks/{id}/toggle` | 切换任务完成状态 |
| `DELETE` | `/api/mainline/tasks/{id}` | 删除任务 |
| `GET / POST` | `/api/inbox/thoughts` | 查询 / 录入思维倾倒箱想法 |
| `POST` | `/api/inbox/thoughts/{id}/promote` | 一键将想法提拔为今日主线聚焦任务 |
| `PATCH` | `/api/inbox/thoughts/{id}/status` | 修改想法状态（`PARKED` / `DONE` / `DROPPED`） |
| `GET / PUT` | `/api/reviews` | 查询近期复盘 / 保存当日复盘 |
