# AnchorOS 阶段 3 需求开发文档（V3.6 / V3.7）· 确认版

> 状态：已确认，可进入开发。
> 范围：统一日历与全局搜索、日常收支记账（多账户 + 转账 + 微信账单导入）、药品库存与补药提醒、体检指标结构化与趋势。

## 0. 已确认的决策

| 项 | 决策 |
|---|---|
| 使用场景 | 个人测试使用，本阶段**不做登录鉴权和用户权限**，也不给新表加 `user_id`。后续新增用户权限模块时再统一改造。 |
| 记账账户 | 需要多账户和转账。 |
| 账单导入 | 本阶段只做**微信**。目前**没有样例文件**，解析按微信官方导出格式做成可配置列映射，拿到真实样例后校准（见 2.7）。支付宝不做。 |
| 日历订阅 | 不做 ICS 手机订阅。 |
| 体检指标 | 没有指定常用指标，使用内置字典（见 3.2），用户可自行新增。 |
| 技术栈 | 沿用 Spring Boot 3.3 + MyBatis-Plus + H2（MySQL 模式）+ Vue 3 + Naive UI。接口统一返回 `ApiResponse`。 |
| 建表方式 | 新表写入 `backend/src/main/resources/schema.sql`（`CREATE TABLE IF NOT EXISTS`）；已有表加字段用 `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`，保证旧库升级不丢数据。 |
| 图表 | SVG 自绘，不引入外部 CDN。 |
| 金额类型 | 新表统一 `DECIMAL(14,2)` + Java `BigDecimal`。现有表的 `DOUBLE` 本阶段不改。 |
| 备份 | 所有新表纳入 `GET /api/export/backup`。导入恢复属于阶段 1，本阶段不做。 |

## 1. 现状依据

| 现有结构 | 与本阶段关系 |
|---|---|
| `personal_reminders`（`remind_date`、`remind_time`、`repeat_rule`、`status`） | 日历事件来源 |
| `medical_records.follow_up_date` | 复诊事件来源 |
| `personal_documents.expiry_date`、`remind_days_before` | 证件到期事件来源 |
| `recurring_subscriptions.next_billing_date`、`billing_cycle`、`active` | 续费事件来源；记账联动 |
| `important_people.birthday`（`VARCHAR(16)`）、`last_contact_date`、`contact_interval_days` | 生日、联系事件来源。开发第一步先核对 `birthday` 实际格式（`MM-dd` 或 `yyyy-MM-dd`），两种都要兼容。 |
| `medication_plans`（无库存字段）、`medication_logs`（`plan_id + log_date + time_slot` 唯一） | 库存扩展点 |
| `medical_records.key_indicators`（`VARCHAR(500)`） | 指标结构化后保留，仅作兼容 |
| `medical_records.cost_amount`（`DOUBLE`） | 同步到记账 |
| `asset_snapshots.monthly_expense` | 与记账联动 |

---

## 2. 功能一：统一日历视图

### 2.1 目标
在一个页面查看所有带日期的事项。入口：“今日中枢”下新增标签页“日历”，不新增一级导航。

### 2.2 事件来源

| 类型码 | 来源 | 标题 | 日期规则 | 颜色 |
|---|---|---|---|---|
| `REMINDER` | `personal_reminders` | 提醒标题 | `remind_date` + `remind_time`；有 `repeat_rule` 的在查询范围内展开 | 蓝 |
| `FOLLOW_UP` | `medical_records.follow_up_date` | 复诊：疾病名/医院 | 该日期 | 红 |
| `DOC_EXPIRY` | `personal_documents` | 到期：标题 | `expiry_date` | 橙 |
| `SUBSCRIPTION` | `recurring_subscriptions`（`active=true`） | 续费：名称 ¥金额 | `next_billing_date`，按 `billing_cycle` 展开 | 紫 |
| `BIRTHDAY` | `important_people.birthday` | 生日：姓名 | 每年重复，公历 | 粉 |
| `CONTACT_DUE` | `important_people` | 该联系：姓名 | `last_contact_date + contact_interval_days` | 灰 |
| `TRAVEL` | `travel_trips` | 旅行：目的地 | 起止日期区间（字段名开发时核对） | 青 |
| `MED_RUNOUT` | `medication_plans`（功能三） | 药将用完：药名 | 预计耗尽日 | 绿 |
| `REVIEW` | `daily_reviews` | 已复盘 | 复盘日期，仅显示小圆点 | 点 |

### 2.3 功能点
1. 月视图、周视图、议程列表视图，可切换，默认月视图。
2. 类型筛选（多选），选择保存在 `localStorage`。
3. 点击日期，右侧抽屉列出当天所有事项；点击事项跳转到对应模块并定位记录。
4. 在日历上直接快速新增提醒（选日期，填标题和可选时间）。
5. 已完成提醒显示删除线；已过期且未完成的显示红色。
6. 周期事件在后端展开；单次查询范围最大 366 天。
7. 日历不新增存储，实时聚合已有表。

### 2.4 接口
`GET /api/calendar/events?from=YYYY-MM-DD&to=YYYY-MM-DD&types=REMINDER,FOLLOW_UP`
返回：`[{ sourceType, sourceId, title, date, endDate, time, allDay, status, link }]`
`link` 形如 `health/medical/123`，前端据此跳转。`types` 省略则返回全部。

### 2.5 验收标准
- 同一天有提醒、复诊、证件到期时，3 个事件都显示，颜色正确。
- 每周重复的提醒，在一个月范围内显示 4~5 次。
- 取消勾选某类型后，该类型不再显示。
- 范围超过 366 天，返回 400 和明确提示。
- 删除来源记录后，对应事件消失。
- 生日为 `MM-dd` 与 `yyyy-MM-dd` 两种格式都能正确显示。

---

## 3. 功能二：全局搜索

### 3.1 目标
一个搜索框找到任意模块的记录。

### 3.2 搜索范围

| 模块 | 搜索字段 |
|---|---|
| 想法 `thoughts` | 标题、内容 |
| 知识卡 `knowledge_notes` | 标题、内容 |
| 学习主题 `learning_topics` | 名称、备注 |
| 求职 `job_applications` | 公司、职位、备注 |
| 就诊 `medical_records` | 疾病、医院、科室、医生、症状、诊断、备注 |
| 病程 `medical_cases` | 名称、备注 |
| 用药 `medication_plans` | 药名、备注 |
| 提醒 `personal_reminders` | 标题、内容 |
| 书影音 `media_items` | 标题、备注 |
| 旅行 `travel_trips` | 目的地、备注 |
| 人脉 `important_people` | 姓名、喜好、礼物、备注 |
| 证件 `personal_documents` | 标题、签发机构、备注。**不搜索证件号。** |
| 记账流水 `ledger_entries` | 商户、备注、标签 |
| 复盘 `daily_reviews` | 文本字段 |

具体列名以实体类为准，开发时核对。

### 3.3 功能点
1. 顶部搜索入口，快捷键 `Ctrl/⌘ + K` 打开。现有 `⌘K` 是“全局速记”，因此弹窗内分两个标签：“速记”“搜索”，默认停在上次使用的标签。
2. 结果按模块分组，每组最多显示 5 条，可“查看更多”。
3. 每条显示：模块、标题、命中片段（关键词高亮）、日期。
4. 点击跳转到对应模块并定位记录。
5. 支持按模块过滤。
6. 保存最近 10 条搜索历史（`localStorage`）。
7. 多个关键词用空格分隔，按 AND 匹配。关键词长度 1~50。

### 3.4 技术方案
- 后端逐表 `LIKE` 查询后合并，每表 `LIMIT`；不引入新依赖。
- `%`、`_`、`\` 必须转义。

### 3.5 接口
`GET /api/search?q=关键词&modules=a,b&limit=5`
返回：`{ total, groups: [{ module, count, items: [{ id, title, snippet, date, link }] }] }`

### 3.6 验收标准
- 搜“复查”，能同时命中提醒、就诊备注、复盘。
- 搜 `%` 不会返回全部记录。
- 无结果显示空状态。
- 证件号不会出现在结果中。
- 常规数据量下响应小于 500 ms。

---

## 4. 功能三：日常收支记账（多账户 + 转账）

### 4.1 目标
补上日常流水，支持多账户、转账、预算、报表和微信账单导入。入口：财务域新增标签页“收支记账”。

### 4.2 数据模型

**`ledger_accounts`**
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK AUTO | |
| name | VARCHAR(60) NOT NULL | 唯一 |
| account_type | VARCHAR(16) NOT NULL | CASH / BANK / EWALLET / CREDIT / INVEST |
| initial_balance | DECIMAL(14,2) NOT NULL DEFAULT 0 | |
| active | BOOLEAN NOT NULL DEFAULT TRUE | |
| sort_order | INT NOT NULL DEFAULT 0 | |
| created_at, updated_at | TIMESTAMP | |

**`ledger_categories`**
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK AUTO | |
| name | VARCHAR(40) NOT NULL | |
| direction | VARCHAR(8) NOT NULL | EXPENSE / INCOME |
| parent_id | BIGINT NULL | 二级分类 |
| icon | VARCHAR(16) | emoji |
| builtin | BOOLEAN NOT NULL DEFAULT FALSE | 内置分类不可删除，可停用 |
| active | BOOLEAN NOT NULL DEFAULT TRUE | |
| 唯一约束 | (direction, name, parent_id) | |

内置支出分类：餐饮、交通、购物、居家、医疗、娱乐、学习、人情、旅行、订阅、其他。
内置收入分类：工资、奖金、理财收益、报销、其他。
内置分类由 `DataInitializer` 在表为空时写入。

**`ledger_entries`**
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK AUTO | |
| entry_type | VARCHAR(12) NOT NULL | EXPENSE / INCOME / TRANSFER |
| amount | DECIMAL(14,2) NOT NULL | 恒为正数 |
| entry_date | DATE NOT NULL | |
| entry_time | VARCHAR(8) NULL | `HH:mm:ss`，导入时保留 |
| account_id | BIGINT NOT NULL | 转账时为转出账户 |
| to_account_id | BIGINT NULL | 仅转账 |
| category_id | BIGINT NULL | 转账为空 |
| merchant | VARCHAR(80) | |
| note | VARCHAR(300) | |
| tags | VARCHAR(200) | 逗号分隔 |
| source | VARCHAR(16) NOT NULL DEFAULT 'MANUAL' | MANUAL / IMPORT / SUBSCRIPTION / MEDICAL / BUTLER |
| source_ref | VARCHAR(64) NULL | 来源记录 id |
| import_batch_no | VARCHAR(32) NULL | 导入批次 |
| import_hash | VARCHAR(64) NULL | 去重哈希，唯一索引（允许空） |
| attachment_urls | VARCHAR(2000) | 小票 |
| created_at, updated_at | TIMESTAMP | |
索引：`entry_date`、`account_id`、`category_id`、`import_batch_no`。

**`ledger_budgets`**
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK AUTO | |
| budget_month | VARCHAR(7) NOT NULL | `yyyy-MM` |
| category_id | BIGINT NULL | 为空表示月度总预算 |
| amount | DECIMAL(14,2) NOT NULL | |
| 唯一约束 | (budget_month, category_id) | H2/MySQL 对 NULL 的唯一约束行为不同，总预算用 `category_id = 0` 表示，不使用 NULL |

**`ledger_import_rules`**（导入分类映射）
| 字段 | 说明 |
|---|---|
| id | |
| keyword VARCHAR(80) | 商户或商品关键词 |
| category_id | 目标分类 |
| created_at | |

### 4.3 业务规则
1. 账户余额 = `initial_balance` + 该账户收入 − 支出 − 转出 + 转入。余额实时计算，不存储。
2. 转账：只改变两个账户余额，不计入收入、支出，不计入分类报表和预算。
3. 转账的转出账户与转入账户不能相同。
4. 金额必须大于 0，最多 2 位小数，上限 1 亿。
5. 日期不得晚于今天 + 365 天。
6. 停用账户或分类后，不能用于新流水；历史流水保持不变。
7. 有流水的账户不能删除，只能停用。有流水的分类同理。
8. 支出/收入流水的分类方向必须与类型一致。
9. 信用账户余额显示为负数表示欠款，标红。

### 4.4 功能点

**A. 记一笔**
1. 表单字段：类型、金额、分类、账户（转账为转出/转入）、日期（默认今天）、商户、备注、标签、小票。
2. 最近使用的账户和分类优先显示。
3. 编辑和删除；删除需确认。
4. 附件复用 `common/storage`。
5. “问管家”支持一句话记账，如“午饭花了32块，微信付的”。管家生成草稿卡，用户确认后写入，`source=BUTLER`。账户按名称匹配，匹配不到则让用户选择。

**B. 流水列表**
1. 按月浏览；每页默认 50 条。
2. 筛选：日期范围、类型、分类、账户、金额区间、关键词（商户/备注/标签）。
3. 按日分组，显示当日收支合计。
4. 页头显示本月收入、支出、结余。

**C. 账户管理**
1. 增删改查、停用、排序。
2. 列表显示每个账户当前余额和净总额。
3. 点击账户查看该账户流水。

**D. 预算**
1. 月度总预算 + 分类预算。
2. 进度条：小于 80% 绿，80%~100% 橙，超出红。
3. “复制上月预算”。
4. 管家新增巡检规则（去重落库）：分类或总预算使用达到 80%、达到 100% 各提醒一次，每月重置。

**E. 报表**
1. 月度概览：收入、支出、结余、储蓄率。
2. 支出分类占比（SVG 环形图）。
3. 近 12 个月收支趋势（SVG）。
4. 点击分类下钻到该分类流水。
5. 商户支出 Top 10。
6. 年度汇总，可导出 CSV（UTF-8 带 BOM，Excel 可直接打开）。
7. 报表不含转账。

**F. 与现有模块联动**
1. **订阅**：订阅到达 `next_billing_date` 当天，管家生成扣款草稿，用户确认后写入流水（`source=SUBSCRIPTION`，`source_ref` 为订阅 id + 扣款日）并推进下次扣款日。不自动记账。同一订阅同一扣款日只能记一次。
2. **医疗**：就诊记录的“同步到记账”按钮，生成“医疗”分类的支出（`source=MEDICAL`，`source_ref` 为就诊 id）。每条就诊只能同步一次；之后修改就诊费用时，提示是否更新已同步流水。
3. **月度快照**：新增快照时，“月支出”可一键填入该月记账支出合计，仍可手动修改。
4. **自由跑道**：有记账数据时，默认月支出取最近 3 个月记账支出平均值，并标明数据来源；没有时沿用快照值。
5. **年鉴**：显示年度收入、支出、结余。
6. **备份**：包含 5 张新表。

### 4.5 微信账单导入

**4.5.1 流程**
上传 CSV → 解析并预览 → 用户调整 → 确认导入 → 得到批次号，可整批撤销。

**4.5.2 解析规则**
1. 微信导出的 CSV 开头有若干行说明文字，再是表头行。解析时向下查找包含“交易时间”和“金额”的行作为表头，其上方内容跳过。
2. 编码：优先按 UTF-8（含 BOM）读取，失败则按 GBK。
3. 预期列（微信官方格式，**需拿真实样例核对**）：交易时间、交易类型、交易对方、商品、收/支、金额(元)、支付方式、当前状态、交易单号、商户单号、备注。
4. 列映射写在配置里（`application.yml` 或常量类），列名不同时只改配置，不改代码。
5. 金额去掉 `¥` 和千分位逗号，转为 `BigDecimal`。
6. 收/支列取值：“收入”→ INCOME，“支出”→ EXPENSE，“/” 或其他→ 默认不导入，在预览里标注“未识别，已跳过”，用户可手动指定。
7. 当前状态含“已退款”“已全额退款”“交易关闭”“支付失败”等，默认不导入，预览里可手动勾选。
8. 账户：导入前由用户选择一个目标账户（默认选名称含“微信”的账户）。不尝试自动识别“支付方式”到账户的映射，支付方式放进备注。
9. 分类：按 `ledger_import_rules` 的关键词匹配“交易对方”和“商品”，命中则用其分类；未命中为空，预览里必须让用户选分类，否则按“其他”。用户修改分类时，可勾选“记住规则”，写入 `ledger_import_rules`。
10. 去重：`import_hash = SHA-256(交易单号)`；交易单号为空时用 `SHA-256(交易时间 + 金额 + 交易对方 + 商品)`。已存在相同哈希的行在预览中标为“重复，已跳过”。
11. 单行解析失败不影响整批，失败行单独列出原因。
12. 文件大小上限 10 MB；超过行数 20000 拒绝。
13. 上传的原文件**不落盘保存**，只在内存里解析。

**4.5.3 预览返回**
`{ batchToken, total, importable, duplicates, skipped, failed, rows: [{ rowNo, date, time, merchant, note, amount, entryType, suggestedCategoryId, status, reason }] }`
`batchToken` 对应服务端临时缓存的解析结果，有效期 30 分钟。

**4.5.4 提交与撤销**
- `commit` 以 `batchToken` + 用户调整后的行（分类、是否导入）为入参，事务内批量写入，所有流水带同一 `import_batch_no`。
- 撤销：删除该批次所有流水，不影响其他流水。

### 4.6 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET / POST / PUT / DELETE | `/api/ledger/accounts[/{id}]` | 账户 |
| PATCH | `/api/ledger/accounts/{id}/active` | 启停 |
| GET / POST / PUT | `/api/ledger/categories[/{id}]` | 分类 |
| GET | `/api/ledger/entries` | 分页与筛选 |
| POST / PUT / DELETE | `/api/ledger/entries[/{id}]` | 流水（含转账） |
| GET / PUT | `/api/ledger/budgets?month=` | 预算查询、保存 |
| POST | `/api/ledger/budgets/copy?from=&to=` | 复制预算 |
| GET | `/api/ledger/reports/monthly?month=` | 月度概览与分类占比 |
| GET | `/api/ledger/reports/trend?months=12` | 趋势 |
| GET | `/api/ledger/reports/export?year=` | CSV 导出 |
| POST | `/api/ledger/import/wechat/preview` | multipart 上传，返回预览 |
| POST | `/api/ledger/import/wechat/commit` | 确认导入 |
| DELETE | `/api/ledger/import/batches/{batchNo}` | 撤销批次 |
| GET / POST / DELETE | `/api/ledger/import/rules[/{id}]` | 分类映射规则 |
| POST | `/api/ledger/entries/from-medical/{recordId}` | 医疗花费同步 |
| POST | `/api/ledger/entries/from-subscription/{subId}` | 订阅扣款确认 |

### 4.7 验收标准
- 记一笔支出后，账户余额、本月支出、预算进度同时变化。
- 转账后一个账户减少、一个增加；本月收入和支出不变。
- 转出与转入为同一账户时返回 400。
- 有流水的账户删除返回 409（或明确错误），停用成功。
- 同一份微信 CSV 导入两次，第二次预览全部为“重复”，不新增。
- 撤销导入批次后，该批流水消失，其他流水不变。
- 已退款、交易关闭的行默认不导入。
- GBK 和 UTF-8 的文件都能解析。
- 同一就诊费用同步两次，只生成一条流水。
- 同一订阅同一扣款日确认两次，只生成一条流水。
- 预算达到 80% 只提醒一次，不重复；下月重置。
- 金额累加 0.1 十次等于 1.00（`BigDecimal`）。

---

## 5. 功能四：药品库存与补药提醒

### 5.1 数据变更
`medication_plans` 新增字段：

| 字段 | 类型 | 说明 |
|---|---|---|
| stock_quantity | DECIMAL(10,2) NULL | 当前库存；空表示不管理库存 |
| stock_unit | VARCHAR(12) | 片、粒、ml、支、盒 |
| dose_per_intake | DECIMAL(10,2) NOT NULL DEFAULT 1 | 每次用量 |
| refill_threshold_days | INT NOT NULL DEFAULT 7 | 剩余可用天数不足该值时提醒 |
| expiry_date | DATE NULL | 药品有效期 |
| last_refill_alert_date | DATE NULL | 上次补药提醒日，用于去重 |

新表 **`medication_stock_logs`**
| 字段 | 说明 |
|---|---|
| id, plan_id | |
| change_type | PURCHASE / CONSUME / ADJUST |
| quantity DECIMAL(10,2) | 正数增加，负数减少 |
| log_date, note | |
| medication_log_id BIGINT NULL | 关联 `medication_logs.id`，用于取消打卡回滚 |
| created_at | |

### 5.2 业务规则
1. 打卡一个时段：库存减少 `dose_per_intake`，写 CONSUME 流水（关联该次打卡）。取消打卡：库存加回，删除对应 CONSUME 流水。二者在同一事务内。
2. 库存最低为 0，不出现负数；打卡仍允许，界面提示“库存已用完”。
3. 日用量 = `dose_per_intake` × 每日提醒时段数（`remind_times` 的数量，至少 1）。
4. 可用天数 = 向下取整（库存 ÷ 日用量）；预计耗尽日 = 今天 + 可用天数。
5. `stock_quantity` 为空的计划：不计算、不提醒，行为与现在一致。
6. 计划已停用或 `end_date` 已过：不提醒补药。
7. 补货或盘点后，清空 `last_refill_alert_date`，下次降到阈值可再次提醒。

### 5.3 功能点
1. 用药卡片显示：库存、单位、可用天数、预计耗尽日、进度条（绿 > 阈值，橙 ≤ 阈值，红 = 0）。
2. “补货”：输入数量与日期，生成 PURCHASE 流水并增加库存。
3. “盘点校正”：直接设置库存，生成 ADJUST 流水（数量为差值）。
4. 库存流水查看。
5. 药品有效期：到期前 30 天提醒，已过期标红并提示不要服用。
6. 管家巡检新增规则（去重落库）：
   - 可用天数 ≤ 阈值：补药提醒。
   - 有效期临近（30 天内）或已过期。
7. 日历显示 `MED_RUNOUT` 事件（可通过类型筛选关闭）。

### 5.4 接口
- 现有 `POST/PUT /api/health/medications` 增加上述字段。
- `GET /api/health/medications` 响应增加：`daysLeft`、`runOutDate`、`stockStatus`（OK / LOW / EMPTY / UNMANAGED）。
- `POST /api/health/medications/{id}/stock`：`{ changeType, quantity, date, note }`（ADJUST 的 `quantity` 传目标库存）。
- `GET /api/health/medications/{id}/stock-logs`
- `toggle-dose` 接口行为扩展为联动库存，响应保持兼容。

### 5.5 验收标准
- 库存 10、每日 3 次、每次 1：显示可用 3 天，耗尽日为今天 + 3 天。
- 打卡一次库存 −1；取消打卡库存 +1，库存流水同步。
- 库存为 0 时打卡，库存保持 0，无负数。
- 补货后，之前的补药提醒不再重复；再次降到阈值可再提醒。
- 未填库存的旧计划，没有新提醒，打卡行为不变。
- 已过有效期的药品标红且有提醒。

---

## 6. 功能五：体检指标结构化与趋势

### 6.1 数据模型

**`indicator_definitions`（指标字典）**
| 字段 | 说明 |
|---|---|
| id | |
| code VARCHAR(40) UNIQUE | 如 `LDL_C` |
| name VARCHAR(60) | |
| unit VARCHAR(20) | 默认单位 |
| category VARCHAR(20) | 血脂 / 血糖 / 肝功 / 肾功 / 血常规 / 尿酸 / 甲状腺 / 血压 / 体征 / 其他 |
| default_ref_low / default_ref_high DECIMAL(12,3) NULL | 默认参考范围 |
| builtin BOOLEAN | 内置不可删除 |
| active BOOLEAN | |

**内置字典（首批 24 项，参考范围仅为通用默认值，以化验单为准）**

| 分类 | 指标（编码） |
|---|---|
| 血脂 | 总胆固醇 `TC`、甘油三酯 `TG`、低密度脂蛋白 `LDL_C`、高密度脂蛋白 `HDL_C` |
| 血糖 | 空腹血糖 `FBG`、糖化血红蛋白 `HBA1C` |
| 肝功 | 谷丙转氨酶 `ALT`、谷草转氨酶 `AST` |
| 肾功 | 肌酐 `CREA`、尿素氮 `BUN` |
| 尿酸 | 尿酸 `UA` |
| 血常规 | 血红蛋白 `HGB`、白细胞 `WBC`、血小板 `PLT`、红细胞 `RBC` |
| 甲状腺 | 促甲状腺激素 `TSH`、游离T3 `FT3`、游离T4 `FT4` |
| 血压 | 收缩压 `SBP`、舒张压 `DBP`、静息心率 `HR` |
| 体征 | 体重 `WEIGHT`、BMI `BMI`、腰围 `WAIST` |

由 `DataInitializer` 在字典表为空时写入。用户可新增自定义指标。

**`health_indicators`（测量值）**
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK AUTO | |
| indicator_code | VARCHAR(40) NOT NULL | |
| value | DECIMAL(12,3) NOT NULL | |
| unit | VARCHAR(20) | 为空取字典单位 |
| measure_date | DATE NOT NULL | |
| ref_low / ref_high | DECIMAL(12,3) NULL | 本次化验单参考范围 |
| record_id | BIGINT NULL | 关联就诊 |
| case_id | BIGINT NULL | 关联病程 |
| source | VARCHAR(16) NOT NULL DEFAULT 'MANUAL' | MANUAL / CHECKUP / MEDICAL_RECORD |
| batch_label | VARCHAR(60) NULL | 体检批次名，如“2026 年度体检” |
| notes | VARCHAR(300) | |
| created_at, updated_at | TIMESTAMP | |
唯一约束：`(indicator_code, measure_date, source, IFNULL(record_id,0))` 在 H2/MySQL 间不易通用，因此改由服务层校验：同一指标、同一日期、同一来源只允许一条，重复录入时覆盖。

### 6.2 业务规则
1. 异常判定：先用本条记录的 `ref_low/ref_high`，缺失则用字典默认值，都没有则不判定。`value < ref_low` → 偏低；`value > ref_high` → 偏高。
2. `ref_low ≤ ref_high`，否则 400。
3. 数值须为有效数字；单位为空取字典单位。
4. 删除就诊记录或病程时，关联指标的 `record_id` / `case_id` 置空，不级联删除。
5. 自定义指标编码由用户输入名称自动生成（`CUSTOM_` 前缀 + 序号），不可与内置重复。
6. 保留 `key_indicators` 文本字段，不删除不改动。

### 6.3 功能点
1. 健康域新增标签页“指标趋势”；就诊记录表单里增加“添加结构化指标”入口，自动带上 `record_id`。
2. **批量录入**：选日期，选批次名（可选），按分类展开指标表格，一次录入多项，空行忽略。
3. **趋势图**：选择 1~3 个指标，SVG 折线图；参考范围用色带；异常点标红；悬停显示日期、值、单位、是否异常。
4. 时间范围：近 3 个月、近 1 年、全部。
5. **对比表**：选两个日期，显示每项指标的两次值、变化量、变化百分比、涨跌箭头；缺失项显示“—”。
6. **指标列表**：按日期倒序，可按指标、分类、日期筛选，支持编辑和删除。
7. **病程联动**：病程详情展示关联指标的演变小图。
8. **旧文本迁移助手**：对就诊的 `key_indicators`，点击“识别”后尝试解析 `名称 数值 单位` 形式，展示候选项，用户确认后写入。无法识别则返回空，不报错，不自动写入。
9. **管家规则**（去重落库）：某指标最近一次异常，且之后 30 天内没有该指标新记录，提醒复查。同一指标同一次异常只提醒一次。
10. **管家对话**：可回答“我的低密度脂蛋白最近怎么样”，返回最近 3 次的值、是否异常和趋势描述（上升/下降/平稳，变化小于 5% 视为平稳）。
11. 趋势数据可导出 CSV。
12. 页面固定显示“仅供个人记录参考，不能替代医生诊断”。

### 6.4 接口
- `GET /api/health/indicators/definitions`；`POST /api/health/indicators/definitions`（自定义）；`PATCH .../definitions/{id}/active`
- `GET /api/health/indicators?code=&category=&from=&to=&caseId=&recordId=`
- `POST /api/health/indicators/batch`：`{ measureDate, batchLabel?, recordId?, caseId?, source, items:[{code,value,unit?,refLow?,refHigh?,notes?}] }`
- `PUT /api/health/indicators/{id}`；`DELETE /api/health/indicators/{id}`
- `GET /api/health/indicators/trend?codes=LDL_C,FBG&range=3m|1y|all`
- `GET /api/health/indicators/compare?dateA=&dateB=`
- `POST /api/health/indicators/parse-text`：`{ text }` → 候选项，不落库
- `GET /api/health/indicators/export?codes=&range=`：CSV

### 6.5 验收标准
- 录入同一指标 3 次，趋势图 3 个点；高于上限的点为红色。
- 对比两次体检，显示每项变化量；仅一次有的指标显示“—”。
- 无参考范围的指标不显示“偏高/偏低”。
- 同一指标同一日期同一来源重复录入，覆盖旧值而不新增。
- 删除就诊记录后，指标保留且 `record_id` 为空。
- 文本解析遇到无法识别内容，返回空列表，HTTP 200。
- 最近一次异常且 30 天无新记录，管家只提醒一次。

---

## 7. 功能六：管家与全局联动汇总

| 项 | 内容 |
|---|---|
| 新增巡检规则 | 预算 80% / 100%；订阅扣款待确认；药品补药；药品有效期；指标异常待复查。共 5 条，加原有 11 条为 16 条。均沿用现有去重落库机制。 |
| 管家对话新增意图 | 记账草稿；查询本月支出/预算/账户余额；查询某指标趋势；查询某药剩余天数。写入类仍走“草稿确认”。 |
| 备份导出 | 新增表：`ledger_accounts`、`ledger_categories`、`ledger_entries`、`ledger_budgets`、`ledger_import_rules`、`medication_stock_logs`、`indicator_definitions`、`health_indicators`。并补充 `medication_plans` 新字段。 |
| 年鉴 | 增加年度收支概览。 |
| 隐私 | 新增的财务数据，在外部模型开关关闭时不发送给外部模型；指标和用药数据同样不外发。 |

## 8. 非功能需求
1. **性能**：日历、搜索在个人数据量下小于 500 ms；流水分页每页 50 条。
2. **事务**：打卡与库存、转账、导入提交、同步到记账均在事务内。
3. **兼容**：所有新增列带默认值或允许为空，旧数据不需要手动迁移。SQL 避免方言专有函数，兼容 H2（MySQL 模式）与 MySQL。
4. **测试**：每个功能补充服务层单元测试和接口集成测试。新测试按域拆分为独立类，不再扩大 `AnchorOsApiTest`。`mvn test` 全部通过后才算完成。
5. **前端**：新页面做成独立组件，放在 `frontend/src/components/`，不继续扩大 `WorkspaceShell.vue`、`HealthView.vue`；API 方法按域写在新文件，不再追加到 `client.js`（或在其下新增模块文件后统一导出）。
6. **权限预留**：本阶段所有接口无鉴权。新增代码里不要硬编码“当前用户”，也不要提前加 `user_id`，后续权限改造时统一处理。

## 9. 开发任务拆分与顺序

| 序号 | 任务 | 内容 | 估算 | 依赖 |
|---|---|---|---|---|
| T1 | 全局搜索 | 后端聚合 + 前端弹窗 + 测试 | 2~3 天 | 无 |
| T2 | 统一日历 | 聚合接口 + 三种视图 + 快速新增提醒 + 测试 | 4 天 | T5/T9 完成后补 `MED_RUNOUT` |
| T3 | 记账基础 | 表、账户、分类、流水、转账、列表、余额 | 5 天 | 无 |
| T4 | 预算与报表 | 预算、进度、月度概览、趋势、分类下钻、CSV 导出、管家预算规则 | 4 天 | T3 |
| T5 | 药品库存 | 字段、库存流水、打卡联动、补货、盘点、有效期、管家规则 | 3 天 | 无 |
| T6 | 微信账单导入 | 解析、预览、去重、规则、提交、撤销 | 4 天 | T3 |
| T7 | 记账联动 | 订阅、医疗、快照、跑道、年鉴 | 2 天 | T3、T4 |
| T8 | 体检指标 | 字典、批量录入、趋势、对比、异常、文本解析、管家规则 | 6 天 | 无 |
| T9 | 管家扩展与联调 | 对话新意图、备份导出、整体回归、更新 README 与 ROADMAP | 3 天 | 以上 |

总计约 33 人天，约 6~7 周单人开发（T1、T3、T5、T8 可并行）。

**版本拆分**
- **V3.6**：T1、T2、T3、T4、T6、T7（日历、搜索、记账）。
- **V3.7**：T5、T8、T9（药品库存、体检指标、管家扩展）。

## 10. 里程碑与交付物
- 每个任务完成条件：代码 + 测试通过 + 该功能验收标准全部满足 + 更新 `schema.sql`。
- V3.6 交付：功能可用、`mvn test` 与 `npm run build` 通过、README 增加说明、ROADMAP 勾选。
- V3.7 交付：同上，并补齐备份导出和管家规则文档。

## 11. 范围外（本阶段不做）
登录鉴权与用户权限；ICS 日历订阅；支付宝及其他银行账单导入；农历生日；股票基金行情；信用卡分期；化验单 OCR；可穿戴设备对接；多币种；多人共享账本；备份导入恢复（阶段 1）。

## 12. 风险与待校准项
| 风险 | 应对 |
|---|---|
| 没有微信账单真实样例，表头、列名、状态值可能与预期不一致 | 列映射配置化；提供“识别失败时显示表头并让用户手动映射”的兜底；拿到样例后用其写测试用例校准 |
| `important_people.birthday` 格式不确定 | 开发 T2 第一步核对，两种格式都兼容 |
| 搜索字段名与实体不一致 | T1 开始前对照实体类逐表确认 |
| 打卡与库存一致性 | 同一事务；覆盖“重复打卡”“取消打卡”测试 |
| H2 与 MySQL 唯一约束对 NULL 的差异 | 预算总预算用 `category_id = 0`；指标唯一性由服务层校验 |
| 表单与页面膨胀 | 新功能全部独立组件 |
