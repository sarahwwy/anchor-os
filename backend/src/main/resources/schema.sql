-- AnchorOS V2 显式建表脚本（兼容 H2 MODE=MySQL 与 MySQL 8.0）

CREATE TABLE IF NOT EXISTS mainline_goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    start_date DATE NOT NULL,
    target_date DATE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS focus_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    notes VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'TODO',
    focus_date DATE NOT NULL,
    source_thought_id BIGINT,
    origin_label VARCHAR(60),
    estimated_pomodoros INT NOT NULL DEFAULT 1,
    completed_pomodoros INT NOT NULL DEFAULT 0,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS milestones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(16) NOT NULL,
    title VARCHAR(120) NOT NULL,
    due_label VARCHAR(40),
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS milestone_steps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    milestone_id BIGINT NOT NULL,
    text VARCHAR(220) NOT NULL,
    done BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS thoughts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    content VARCHAR(1000) NOT NULL,
    category VARCHAR(20) NOT NULL DEFAULT 'IDEA',
    status VARCHAR(20) NOT NULL DEFAULT 'PARKED',
    promoted_task_id BIGINT,
    desire_score INT,
    value_score INT,
    effort_level VARCHAR(20),
    conflict_level VARCHAR(20),
    cooling_until DATE,
    decision_outcome VARCHAR(30) DEFAULT 'UNDECIDED',
    drop_reason VARCHAR(500),
    goal_statement VARCHAR(300),
    mvp_action VARCHAR(300),
    stop_loss_rule VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS knowledge_notes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    tag VARCHAR(40) NOT NULL DEFAULT '知识沉淀',
    content VARCHAR(4000) NOT NULL,
    source_thought_id BIGINT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS learning_topics (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    category VARCHAR(30) NOT NULL DEFAULT '技术',
    status VARCHAR(20) NOT NULL DEFAULT 'LEARNING',
    progress_percent INT NOT NULL DEFAULT 0,
    resource_link VARCHAR(300),
    next_action VARCHAR(220),
    notes VARCHAR(1500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS job_applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    company VARCHAR(100) NOT NULL,
    role VARCHAR(100) NOT NULL,
    stage VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
    match_score INT NOT NULL DEFAULT 85,
    salary VARCHAR(60),
    next_step VARCHAR(200),
    notes VARCHAR(2000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS habits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(60) NOT NULL,
    tag VARCHAR(24) NOT NULL DEFAULT '习惯',
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS habit_checkins (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    habit_id BIGINT NOT NULL,
    checkin_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_habit_checkin_day UNIQUE (habit_id, checkin_date)
);

CREATE TABLE IF NOT EXISTS daily_reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_date DATE NOT NULL,
    energy_level INT NOT NULL DEFAULT 3,
    progress_note VARCHAR(1000),
    distraction_note VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_daily_review_date UNIQUE (review_date)
);

-- V2.2 健康与就医档案
CREATE TABLE IF NOT EXISTS health_profiles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    blood_type VARCHAR(16),
    height_cm DOUBLE,
    weight_kg DOUBLE,
    allergies VARCHAR(500),
    chronic_conditions VARCHAR(500),
    regular_medications VARCHAR(500),
    emergency_contact VARCHAR(120),
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS medical_cases (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(140) NOT NULL,
    stage VARCHAR(24) NOT NULL DEFAULT 'INITIAL',
    primary_hospital VARCHAR(120),
    primary_department VARCHAR(80),
    primary_doctor VARCHAR(60),
    start_date DATE,
    next_follow_up_date DATE,
    summary VARCHAR(1000),
    attention_notes VARCHAR(800),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS medical_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    case_id BIGINT,
    visit_stage VARCHAR(24) DEFAULT 'INITIAL',
    visit_date DATE NOT NULL,
    record_type VARCHAR(24) NOT NULL DEFAULT 'OUTPATIENT',
    disease_name VARCHAR(120),
    hospital VARCHAR(120) NOT NULL,
    department VARCHAR(80),
    doctor_name VARCHAR(60),
    cost_amount DOUBLE,
    symptoms VARCHAR(500),
    diagnosis VARCHAR(500),
    key_indicators VARCHAR(500),
    medications VARCHAR(800),
    follow_up_date DATE,
    attachment_urls VARCHAR(2000),
    notes VARCHAR(1500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS workout_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    workout_date DATE NOT NULL,
    sport_type VARCHAR(30) NOT NULL,
    duration_minutes INT NOT NULL,
    intensity VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
    calories INT,
    weight_kg DOUBLE,
    feeling VARCHAR(300),
    created_at TIMESTAMP NOT NULL
);

-- V2.3: 精神角落与生活（书影音馆 & 旅行计划与足迹）
CREATE TABLE IF NOT EXISTS media_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    media_type VARCHAR(16) NOT NULL DEFAULT 'BOOK',
    title VARCHAR(160) NOT NULL,
    creator VARCHAR(120),
    status VARCHAR(16) NOT NULL DEFAULT 'WISH',
    rating INT DEFAULT 0,
    tags VARCHAR(200),
    finish_date DATE,
    cover_url VARCHAR(500),
    comment VARCHAR(1500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS travel_trips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    destination VARCHAR(120) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'WISH',
    start_date DATE,
    end_date DATE,
    budget_amount DOUBLE,
    actual_amount DOUBLE,
    companions VARCHAR(120),
    checklist VARCHAR(1500),
    highlights VARCHAR(1500),
    photo_urls VARCHAR(2000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- V2.4: 财务安全垫与固定订阅
CREATE TABLE IF NOT EXISTS asset_snapshots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    snapshot_month VARCHAR(7) NOT NULL UNIQUE,
    cash_amount DOUBLE NOT NULL DEFAULT 0,
    investment_amount DOUBLE NOT NULL DEFAULT 0,
    debt_amount DOUBLE NOT NULL DEFAULT 0,
    monthly_expense DOUBLE NOT NULL DEFAULT 0,
    notes VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS recurring_subscriptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    category VARCHAR(30),
    amount DOUBLE NOT NULL,
    billing_cycle VARCHAR(16) NOT NULL DEFAULT 'MONTHLY',
    next_billing_date DATE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- V2.5: 结构化处方用药提醒、服药打卡与通用个人提醒备忘中心
CREATE TABLE IF NOT EXISTS medication_plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    medical_record_id BIGINT,
    drug_name VARCHAR(120) NOT NULL,
    dosage VARCHAR(80),
    frequency VARCHAR(60),
    timing_note VARCHAR(300),
    remind_times VARCHAR(120),
    start_date DATE,
    end_date DATE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS medication_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    log_date DATE NOT NULL,
    time_slot VARCHAR(32) NOT NULL,
    taken_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_med_log_slot UNIQUE (plan_id, log_date, time_slot)
);

CREATE TABLE IF NOT EXISTS personal_reminders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    content VARCHAR(1500),
    category VARCHAR(24) NOT NULL DEFAULT 'GENERAL',
    remind_date DATE,
    remind_time VARCHAR(5),
    repeat_rule VARCHAR(16) NOT NULL DEFAULT 'NONE',
    priority VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    attachment_urls VARCHAR(2000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- V3.0: 个人管家规则巡检预警记录
CREATE TABLE IF NOT EXISTS butler_alerts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    alert_key VARCHAR(120) NOT NULL UNIQUE,
    level VARCHAR(16) NOT NULL DEFAULT 'INFO',
    category VARCHAR(24) NOT NULL DEFAULT 'GENERAL',
    title VARCHAR(160) NOT NULL,
    detail VARCHAR(600),
    action_domain VARCHAR(24),
    dismissed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL
);

-- V3.1: 外部主动推送渠道与发送记录（飞书 / 邮件 / 可扩展多渠道）
CREATE TABLE IF NOT EXISTS notification_channels (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    channel_type VARCHAR(24) NOT NULL,
    name VARCHAR(80) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    daily_briefing_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    briefing_time VARCHAR(5) DEFAULT '08:30',
    alert_push_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    config_json VARCHAR(2500),
    last_sent_at TIMESTAMP,
    last_status VARCHAR(24),
    last_error VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS notification_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    channel_id BIGINT,
    channel_type VARCHAR(24) NOT NULL,
    channel_name VARCHAR(80),
    event_type VARCHAR(32) NOT NULL,
    title VARCHAR(160) NOT NULL,
    content VARCHAR(3000),
    status VARCHAR(24) NOT NULL,
    detail VARCHAR(500),
    sent_at TIMESTAMP NOT NULL
);

-- V3.2: 重要证件/合同/保单到期管家 & 重要人脉备忘
CREATE TABLE IF NOT EXISTS personal_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    doc_type VARCHAR(24) NOT NULL DEFAULT 'ID_CARD',
    title VARCHAR(120) NOT NULL,
    doc_number VARCHAR(80),
    issuer VARCHAR(120),
    issue_date DATE,
    expiry_date DATE,
    remind_days_before INT NOT NULL DEFAULT 60,
    attachment_urls VARCHAR(2000),
    notes VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS important_people (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    relationship VARCHAR(24) NOT NULL DEFAULT 'FRIEND',
    birthday VARCHAR(16),
    phone VARCHAR(40),
    preferences VARCHAR(500),
    last_contact_date DATE,
    contact_interval_days INT,
    gift_notes VARCHAR(500),
    notes VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

-- V3.3: AI 个人管家配置（兼容 OpenAI 协议，含财务隐私开关）
CREATE TABLE IF NOT EXISTS butler_ai_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    provider_name VARCHAR(60) DEFAULT 'DeepSeek',
    api_base_url VARCHAR(300) DEFAULT 'https://api.deepseek.com/v1',
    api_key VARCHAR(300),
    model_name VARCHAR(120) DEFAULT 'deepseek-chat',
    share_finance_data BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP NOT NULL
);

-- V3.6: 日常收支记账（多账户 + 分类 + 流水/转账）
CREATE TABLE IF NOT EXISTS ledger_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(60) NOT NULL UNIQUE,
    account_type VARCHAR(16) NOT NULL,
    initial_balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS ledger_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(40) NOT NULL,
    direction VARCHAR(8) NOT NULL,
    parent_id BIGINT NULL,
    icon VARCHAR(16),
    builtin BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS ledger_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    entry_type VARCHAR(12) NOT NULL,
    amount DECIMAL(14,2) NOT NULL,
    entry_date DATE NOT NULL,
    entry_time VARCHAR(8) NULL,
    account_id BIGINT NOT NULL,
    to_account_id BIGINT NULL,
    category_id BIGINT NULL,
    merchant VARCHAR(80),
    note VARCHAR(300),
    tags VARCHAR(200),
    source VARCHAR(16) NOT NULL DEFAULT 'MANUAL',
    source_ref VARCHAR(64) NULL,
    import_batch_no VARCHAR(32) NULL,
    import_hash VARCHAR(64) NULL UNIQUE,
    attachment_urls VARCHAR(2000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ledger_entries_date ON ledger_entries (entry_date);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_account ON ledger_entries (account_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_category ON ledger_entries (category_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_batch ON ledger_entries (import_batch_no);

CREATE TABLE IF NOT EXISTS ledger_budgets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    budget_month VARCHAR(7) NOT NULL,
    category_id BIGINT NOT NULL DEFAULT 0,
    amount DECIMAL(14,2) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_ledger_budget UNIQUE (budget_month, category_id)
);

-- V3.7: 药品库存与补药提醒
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS stock_quantity DECIMAL(10,2) NULL;
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS stock_unit VARCHAR(12);
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS dose_per_intake DECIMAL(10,2) NOT NULL DEFAULT 1.00;
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS refill_threshold_days INT NOT NULL DEFAULT 7;
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS expiry_date DATE NULL;
ALTER TABLE medication_plans ADD COLUMN IF NOT EXISTS last_refill_alert_date DATE NULL;

CREATE TABLE IF NOT EXISTS medication_stock_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    change_type VARCHAR(16) NOT NULL,
    quantity DECIMAL(10,2) NOT NULL,
    log_date DATE NOT NULL,
    note VARCHAR(300),
    medication_log_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_med_stock_plan ON medication_stock_logs (plan_id);

CREATE TABLE IF NOT EXISTS ledger_import_rules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    keyword VARCHAR(80) NOT NULL,
    category_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL
);

-- V3.7: 体检指标结构化与趋势
CREATE TABLE IF NOT EXISTS indicator_definitions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(60) NOT NULL,
    unit VARCHAR(20),
    category VARCHAR(20) NOT NULL,
    default_ref_low DECIMAL(12,3) NULL,
    default_ref_high DECIMAL(12,3) NULL,
    builtin BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS health_indicators (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    indicator_code VARCHAR(40) NOT NULL,
    measure_value DECIMAL(12,3) NOT NULL,
    unit VARCHAR(20),
    measure_date DATE NOT NULL,
    ref_low DECIMAL(12,3) NULL,
    ref_high DECIMAL(12,3) NULL,
    record_id BIGINT NULL,
    case_id BIGINT NULL,
    source VARCHAR(16) NOT NULL DEFAULT 'MANUAL',
    batch_label VARCHAR(60) NULL,
    notes VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_hi_code ON health_indicators (indicator_code);
CREATE INDEX IF NOT EXISTS idx_hi_date ON health_indicators (measure_date);
CREATE INDEX IF NOT EXISTS idx_hi_record ON health_indicators (record_id);
CREATE INDEX IF NOT EXISTS idx_hi_case ON health_indicators (case_id);

-- V3.8 Stage A: 番茄专注记录与时间分布、管家巡检规则配置与执行日志
CREATE TABLE IF NOT EXISTS focus_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NULL,
    task_label VARCHAR(120) NOT NULL,
    category VARCHAR(40) NOT NULL DEFAULT '工作',
    planned_minutes INT NOT NULL DEFAULT 25,
    actual_minutes INT NOT NULL DEFAULT 25,
    completed BOOLEAN NOT NULL DEFAULT TRUE,
    session_date DATE NOT NULL,
    note VARCHAR(300),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_focus_sessions_date ON focus_sessions (session_date);

CREATE TABLE IF NOT EXISTS butler_rule_configs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_key VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(100) NOT NULL,
    category VARCHAR(32) NOT NULL,
    description VARCHAR(300),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    threshold_value DOUBLE NULL,
    unit VARCHAR(24) NULL,
    days_window INT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS butler_rule_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trigger_source VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    rules_checked INT NOT NULL DEFAULT 0,
    active_alerts INT NOT NULL DEFAULT 0,
    summary VARCHAR(500),
    executed_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_butler_rule_logs_time ON butler_rule_logs (executed_at);

-- V3.8 Stage B: 日常轻量健康打卡、多目标并行管理、物品清单、借还记录与图文日记
CREATE TABLE IF NOT EXISTS daily_health_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    log_date DATE NOT NULL,
    steps INT NULL,
    sleep_hours DOUBLE NULL,
    sleep_quality INT NULL,
    water_ml INT NULL,
    weight_kg DOUBLE NULL,
    diet_note VARCHAR(500),
    diet_images VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_daily_health_user_date UNIQUE (user_id, log_date)
);
CREATE INDEX IF NOT EXISTS idx_daily_health_date ON daily_health_logs (log_date);

CREATE TABLE IF NOT EXISTS health_standards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    standard_key VARCHAR(40) NOT NULL,
    name VARCHAR(60) NOT NULL,
    target_value DOUBLE NOT NULL,
    unit VARCHAR(20),
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_health_std_user_key UNIQUE (user_id, standard_key)
);

CREATE TABLE IF NOT EXISTS personal_goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(40),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    deadline DATE NULL,
    progress_percent INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS personal_goal_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    goal_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'TODO',
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_goal_tasks_gid ON personal_goal_tasks (goal_id);

CREATE TABLE IF NOT EXISTS personal_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(40),
    quantity INT NOT NULL DEFAULT 1,
    location VARCHAR(120),
    status VARCHAR(20) NOT NULL DEFAULT 'IN_USE',
    purchase_date DATE NULL,
    price DECIMAL(12,2) NULL,
    notes VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS loan_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    item_id BIGINT NULL,
    item_name VARCHAR(120) NOT NULL,
    direction VARCHAR(16) NOT NULL DEFAULT 'LEND',
    counterparty VARCHAR(80) NOT NULL,
    loan_date DATE NOT NULL,
    due_date DATE NULL,
    return_date DATE NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OUT',
    notes VARCHAR(300),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_loan_status ON loan_records (status);

CREATE TABLE IF NOT EXISTS diary_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    diary_date DATE NOT NULL,
    title VARCHAR(120) NOT NULL,
    content TEXT NOT NULL,
    mood VARCHAR(32),
    weather VARCHAR(32),
    image_urls VARCHAR(1500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_diary_date ON diary_entries (diary_date);

-- V3.9 Stage C: 多用户账户与角色权限体系 + 数据隔离列
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(60) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'USER',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

ALTER TABLE daily_health_logs ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE health_standards ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE personal_goals ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE personal_items ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE loan_records ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE diary_entries ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE focus_sessions ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;
ALTER TABLE personal_reminders ADD COLUMN IF NOT EXISTS user_id BIGINT NOT NULL DEFAULT 1;

-- V4.0 Web 管理端控制台：系统公告、意见反馈、操作日志、习惯模板
CREATE TABLE IF NOT EXISTS system_announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    level VARCHAR(16) NOT NULL DEFAULT 'INFO',
    status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED',
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    author_name VARCHAR(80),
    published_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS user_feedbacks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    username VARCHAR(60) NOT NULL,
    content TEXT NOT NULL,
    image_urls VARCHAR(1500),
    reply_content TEXT NULL,
    replied_at TIMESTAMP NULL,
    replied_by VARCHAR(60) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_feedback_status ON user_feedbacks (status);

CREATE TABLE IF NOT EXISTS operation_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL DEFAULT 1,
    username VARCHAR(60) NOT NULL,
    module VARCHAR(40) NOT NULL,
    action VARCHAR(80) NOT NULL,
    method VARCHAR(10) NOT NULL,
    path VARCHAR(200) NOT NULL,
    status_code INT NOT NULL DEFAULT 200,
    detail VARCHAR(400),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_op_logs_time ON operation_logs (created_at);
CREATE INDEX IF NOT EXISTS idx_op_logs_module ON operation_logs (module);

CREATE TABLE IF NOT EXISTS habit_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    tag VARCHAR(32) NOT NULL DEFAULT '健康',
    description VARCHAR(300),
    icon VARCHAR(16) DEFAULT '⭐',
    recommended_freq VARCHAR(32) DEFAULT '每日',
    sort_order INT NOT NULL DEFAULT 0,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);












