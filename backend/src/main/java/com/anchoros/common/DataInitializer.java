package com.anchoros.common;

import com.anchoros.finance.AssetSnapshotMapper;
import com.anchoros.finance.FinanceService;
import com.anchoros.finance.RecurringSubscriptionMapper;
import com.anchoros.health.HealthProfileMapper;
import com.anchoros.health.HealthService;
import com.anchoros.health.MedicalCase;
import com.anchoros.health.MedicalCaseMapper;
import com.anchoros.health.MedicalRecord;
import com.anchoros.health.MedicalRecordMapper;
import com.anchoros.health.MedicationPlanMapper;
import com.anchoros.health.WorkoutLogMapper;
import com.anchoros.inbox.InboxService;
import com.anchoros.inbox.KnowledgeNoteMapper;
import com.anchoros.inbox.LearningTopicMapper;
import com.anchoros.inbox.Thought;
import com.anchoros.inbox.ThoughtCategory;
import com.anchoros.inbox.ThoughtMapper;
import com.anchoros.life.Habit;
import com.anchoros.life.HabitMapper;
import com.anchoros.life.ImportantPersonMapper;
import com.anchoros.life.LifeArchiveService;
import com.anchoros.life.LifeLeisureService;
import com.anchoros.life.LifeService;
import com.anchoros.life.MediaItemMapper;
import com.anchoros.life.PersonalDocumentMapper;
import com.anchoros.life.TravelTripMapper;
import com.anchoros.mainline.*;
import com.anchoros.pipeline.JobApplicationMapper;
import com.anchoros.pipeline.JobStage;
import com.anchoros.pipeline.PipelineService;
import com.anchoros.reminder.PersonalReminderMapper;
import com.anchoros.reminder.ReminderService;
import com.anchoros.review.DailyReviewMapper;
import com.anchoros.review.ReviewService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * 首次启动且对应表为空时，写入温和的开箱引导示例数据，方便零配置体验 AnchorOS 全维度工作台。
 */
@Component
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    private final MainlineGoalMapper goalMapper;
    private final FocusTaskMapper taskMapper;
    private final MilestoneMapper milestoneMapper;
    private final ThoughtMapper thoughtMapper;
    private final KnowledgeNoteMapper noteMapper;
    private final LearningTopicMapper learningMapper;
    private final JobApplicationMapper jobMapper;
    private final HabitMapper habitMapper;
    private final DailyReviewMapper reviewMapper;
    private final HealthProfileMapper healthProfileMapper;
    private final MedicalCaseMapper medicalCaseMapper;
    private final MedicalRecordMapper medicalMapper;
    private final MedicationPlanMapper medPlanMapper;
    private final WorkoutLogMapper workoutMapper;
    private final MediaItemMapper mediaMapper;
    private final TravelTripMapper tripMapper;
    private final AssetSnapshotMapper snapshotMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;
    private final PersonalReminderMapper reminderMapper;
    private final PersonalDocumentMapper documentMapper;
    private final ImportantPersonMapper personMapper;

    private final MainlineService mainlineService;
    private final InboxService inboxService;
    private final PipelineService pipelineService;
    private final LifeService lifeService;
    private final ReviewService reviewService;
    private final HealthService healthService;
    private final LifeLeisureService leisureService;
    private final FinanceService financeService;
    private final ReminderService reminderService;
    private final LifeArchiveService archiveService;

    public DataInitializer(
            MainlineGoalMapper goalMapper,
            FocusTaskMapper taskMapper,
            MilestoneMapper milestoneMapper,
            ThoughtMapper thoughtMapper,
            KnowledgeNoteMapper noteMapper,
            LearningTopicMapper learningMapper,
            JobApplicationMapper jobMapper,
            HabitMapper habitMapper,
            DailyReviewMapper reviewMapper,
            HealthProfileMapper healthProfileMapper,
            MedicalCaseMapper medicalCaseMapper,
            MedicalRecordMapper medicalMapper,
            MedicationPlanMapper medPlanMapper,
            WorkoutLogMapper workoutMapper,
            MediaItemMapper mediaMapper,
            TravelTripMapper tripMapper,
            AssetSnapshotMapper snapshotMapper,
            RecurringSubscriptionMapper subscriptionMapper,
            PersonalReminderMapper reminderMapper,
            PersonalDocumentMapper documentMapper,
            ImportantPersonMapper personMapper,
            MainlineService mainlineService,
            InboxService inboxService,
            PipelineService pipelineService,
            LifeService lifeService,
            ReviewService reviewService,
            HealthService healthService,
            LifeLeisureService leisureService,
            FinanceService financeService,
            ReminderService reminderService,
            LifeArchiveService archiveService
    ) {
        this.goalMapper = goalMapper;
        this.taskMapper = taskMapper;
        this.milestoneMapper = milestoneMapper;
        this.thoughtMapper = thoughtMapper;
        this.noteMapper = noteMapper;
        this.learningMapper = learningMapper;
        this.jobMapper = jobMapper;
        this.habitMapper = habitMapper;
        this.reviewMapper = reviewMapper;
        this.healthProfileMapper = healthProfileMapper;
        this.medicalCaseMapper = medicalCaseMapper;
        this.medicalMapper = medicalMapper;
        this.medPlanMapper = medPlanMapper;
        this.workoutMapper = workoutMapper;
        this.mediaMapper = mediaMapper;
        this.tripMapper = tripMapper;
        this.snapshotMapper = snapshotMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.reminderMapper = reminderMapper;
        this.documentMapper = documentMapper;
        this.personMapper = personMapper;
        this.mainlineService = mainlineService;
        this.inboxService = inboxService;
        this.pipelineService = pipelineService;
        this.lifeService = lifeService;
        this.reviewService = reviewService;
        this.healthService = healthService;
        this.leisureService = leisureService;
        this.financeService = financeService;
        this.reminderService = reminderService;
        this.archiveService = archiveService;
    }

    @Override
    public void run(String... args) {
        LocalDate today = LocalDate.now();

        if (goalMapper.selectCount(null) == 0) {
            mainlineService.getOrCreateActiveGoal();
            mainlineService.updateActiveGoal(
                    "拿下下一份 Java 后端核心开发 Offer",
                    "未来 3 周冻结副业与新语言焦虑，每天只推进 1~3 件求职最小动作，其余想法统一停放至停车场。",
                    today.minusDays(17),
                    today.plusDays(23)
            );
        }

        if (taskMapper.selectCount(null) == 0) {
            FocusTask t1 = mainlineService.createTask(
                    "用量化数据重写简历中「订单风控链路」核心项目",
                    "完成标准：输出 3 条包含 QPS 与耗时优化数据的项目成果句",
                    today,
                    null,
                    "里程碑 M1",
                    2
            );
            mainlineService.incrementPomodoro(t1.getId());
            mainlineService.incrementPomodoro(t1.getId());
            mainlineService.toggleTask(t1.getId());

            mainlineService.createTask(
                    "筛选 5 个高匹配 Java 后端岗位并完成精准投递",
                    "聚焦核心交易与中台方向，避免盲目海投",
                    today,
                    null,
                    "今日规划",
                    1
            );
            mainlineService.createTask(
                    "整理美团一面追问的「Redis 缓存一致性与分布式锁」口述卡片",
                    "沉淀为 1 份思维域知识卡片，方便后续二面速查",
                    today,
                    null,
                    "求职看板",
                    1
            );
        }

        if (milestoneMapper.selectCount(null) == 0) {
            Milestone m1 = mainlineService.createMilestone("M1", "简历重构与核心项目量化打磨", "阶段一", 0);
            MilestoneStep s1 = mainlineService.addStep(m1.getId(), "提炼近 3 年最具技术深度的 2 个核心业务系统");
            mainlineService.toggleStep(s1.getId());
            MilestoneStep s2 = mainlineService.addStep(m1.getId(), "完成订单风控链路项目量化改写（QPS / RT / 稳定性）");
            mainlineService.toggleStep(s2.getId());
            mainlineService.addStep(m1.getId(), "导出 PDF 终稿并找资深后端同行做 15 分钟体检");

            Milestone m2 = mainlineService.createMilestone("M2", "精准投递 30 家目标岗位并建立节奏", "阶段二", 1);
            MilestoneStep s4 = mainlineService.addStep(m2.getId(), "整理目标城市 20 家技术氛围好的中大厂及独角兽清单");
            mainlineService.toggleStep(s4.getId());
            MilestoneStep s5 = mainlineService.addStep(m2.getId(), "完成第一批 12 家高匹配岗位投递与内推跟进");
            mainlineService.toggleStep(s5.getId());
            mainlineService.addStep(m2.getId(), "每周复盘简历通过率并微调关键词");

            Milestone m3 = mainlineService.createMilestone("M3", "高频后端八股 + 系统设计口述演练", "阶段三", 2);
            MilestoneStep s7 = mainlineService.addStep(m3.getId(), "JVM 内存与 GC 调优实战案例整理");
            mainlineService.toggleStep(s7.getId());
            mainlineService.addStep(m3.getId(), "MySQL 索引/锁机制 + 分库分表高频追问梳理");
            mainlineService.addStep(m3.getId(), "完成 2 套高并发秒杀与消息队列系统设计白板演练");

            Milestone m4 = mainlineService.createMilestone("M4", "面试复盘闭环与 Offer 综合评估", "阶段四", 3);
            mainlineService.addStep(m4.getId(), "每次面试结束后 2 小时内记录卡壳点与改进话术");
            mainlineService.addStep(m4.getId(), "横向对比技术成长、业务前景与薪资总包");
        }

        if (thoughtMapper.selectCount(null) == 0) {
            Thought tRust = inboxService.createThought("看到有人用 Rust 重写命令行工具，有点手痒想学——先停在停车场，拿到 Offer 后再安排。", ThoughtCategory.IDEA);
            inboxService.evaluateThought(tRust.getId(), new InboxService.EvaluateInput(
                    3, 4, "HIGH", "HIGH", today.plusDays(7), "SOMEDAY",
                    "", "系统学习 Rust 并写 1 个本地效率小工具", "周末花 2 小时跑通 Rust Book 前 4 章", "当前求职主线未收口前绝不开启"
            ));

            Thought tAnchor = inboxService.createThought("把 AnchorOS 扩展成覆盖想法孵化、健康就医、书影音、旅行与财务的个人全生命周期 OS。", ThoughtCategory.WORK);
            inboxService.evaluateThought(tAnchor.getId(), new InboxService.EvaluateInput(
                    5, 5, "MEDIUM", "LOW", null, "INCUBATING",
                    "", "分 V2.1~V2.4 四个小版本逐步上线个人全维度管理", "先完成 V2.1 想法评估与孵化漏斗闭环", "每个小版本严格控制 2~3 张表，拒绝过度设计"
            ));

            inboxService.createThought("收到一家拒绝通知时有点心慌，深呼吸提醒自己：筛选掉不匹配不等于否定积累。", ThoughtCategory.MOOD);
            inboxService.createThought("周末送洗冬季外套，顺便补一袋浅烘挂耳咖啡。", ThoughtCategory.LIFE);
        }

        if (learningMapper.selectCount(null) == 0) {
            inboxService.createLearningTopic(
                    "高并发系统设计与分布式一致性实战",
                    "技术",
                    "LEARNING",
                    65,
                    "https://ddia.vonng.com/",
                    "整理缓存双写一致性与分布式事务 2 份口述脑图",
                    "结合面试高频追问，每学完一章沉淀 1 张知识卡片。"
            );
            inboxService.createLearningTopic(
                    "Spring Boot 3 + MyBatis-Plus + Vue 3 个人全栈体系",
                    "技术",
                    "LEARNING",
                    80,
                    "",
                    "完成 AnchorOS 通用本地文件上传与跨模块数据汇总",
                    "以战代练，把自己的个人系统作为长期作品打磨。"
            );
            inboxService.createLearningTopic(
                    "个人资产配置与指数基金定投入门",
                    "理财",
                    "PLANNED",
                    20,
                    "",
                    "梳理现有储蓄结构并建立每月 1 次的资产快照习惯",
                    "不追短期热点，重在建立稳健安全垫与现金流意识。"
            );
        }

        if (noteMapper.selectCount(null) == 0) {
            inboxService.createNote(
                    "Redis 与 MySQL 缓存一致性口述框架",
                    "Java 面试",
                    "1. 先明确业务一致性边界（最终一致 vs 强一致）。\n2. 常规读多写少：Cache Aside（先更新 DB 再删缓存），极低并发脏读用延迟双删或短 TTL 兜底。\n3. 删缓存失败兜底：基于 Binlog (Canal) 异步重试删除，解耦主业务链路。\n4. 强一致诉求：直接走主库读或分布式读写锁，说明吞吐代价。"
            );
            inboxService.createNote(
                    "情绪跑偏 60 秒刹车清单",
                    "心智锚点",
                    "当冒出「要不要换赛道 / 我是不是太慢了」时：\n1. 把念头原话扔进想法停车场，贴上「情绪」标签。\n2. 回到今日中枢，只看当前 1 件未完成的小动作。\n3. 启动一个 25 分钟番茄钟，只推进这一小步。"
            );
            inboxService.createNote(
                    "目标岗位三维筛选标准",
                    "求职策略",
                    "• 技术匹配：Java 17+/21、Spring Cloud、高并发中间件至少命中 2 项。\n• 业务阶段：优先核心交易、中台或 AI 工程化基础服务。\n• 团队工程质量：有清晰 Code Review 与稳定性建设机制。"
            );
        }

        if (jobMapper.selectCount(null) == 0) {
            pipelineService.create("美团 · 核心本地商业", "高级 Java 后端开发", JobStage.INTERVIEW, 92, "32-45k · 15.5薪",
                    "准备二面系统设计与并发压测追问",
                    "一面整体顺畅，项目量化成果获得认可；缓存一致性边界追问较深，需补强 Canal 异常幂等细节。");
            pipelineService.create("小红书 · 交易中台", "Java 业务架构研发", JobStage.SCHEDULED, 88, "35-48k · 16薪",
                    "周四 15:00 一面视频面试",
                    "内推直达业务组，JD 高度契合订单链路与履约状态机设计。");
            pipelineService.create("字节跳动 · 飞书企业服务", "后端开发工程师（Java/Go）", JobStage.APPLIED, 82, "34-46k · 15薪",
                    "等待 HR 简历评估反馈",
                    "支持 Java 转 Go，重视底层网络、数据库与工程素养。");
            pipelineService.create("MiniMax · 平台工程组", "AI 平台后端开发（Java）", JobStage.INTERVIEW, 86, "35-50k",
                    "周五复试 · 聚焦网关限流与计费系统",
                    "一面面试官很务实，关注 API 计费一致性与异步任务编排。");
            pipelineService.create("米哈游 · 平台研发中心", "Java 服务端开发", JobStage.APPLIED, 80, "30-42k · 16薪",
                    "已官网投递，持续关注流程",
                    "对高可用与高并发峰值治理要求较高。");
            pipelineService.create("某头部 SaaS 独角兽", "核心后端工程师", JobStage.OFFER, 78, "30k · 14薪",
                    "已获口头意向，作为保底选项对比中",
                    "团队氛围稳定，拿到意向后心理压力明显减轻。");
        }

        if (habitMapper.selectCount(null) == 0) {
            Habit h1 = lifeService.createHabit("23:30 前入睡", "作息", true);
            Habit h2 = lifeService.createHabit("运动 30 分钟", "精力", false);
            Habit h3 = lifeService.createHabit("饮水 ≥ 1.8L", "基础", true);
            Habit h4 = lifeService.createHabit("午休 20 分钟", "恢复", true);
            Habit h5 = lifeService.createHabit("阅读 20 分钟", "滋养", false);

            for (int d : new int[]{6, 5, 3, 2, 1}) lifeService.toggleCheckin(h1.getId(), today.minusDays(d));
            for (int d : new int[]{6, 4, 2, 1}) lifeService.toggleCheckin(h2.getId(), today.minusDays(d));
            for (int d : new int[]{6, 5, 4, 3, 1}) lifeService.toggleCheckin(h3.getId(), today.minusDays(d));
            for (int d : new int[]{5, 4, 3, 2}) lifeService.toggleCheckin(h4.getId(), today.minusDays(d));
            for (int d : new int[]{6, 3, 2, 1}) lifeService.toggleCheckin(h5.getId(), today.minusDays(d));
        }

        if (reviewMapper.selectCount(null) == 0) {
            reviewService.saveOrUpdate(today.minusDays(6), 3, "完成第一场正式一面并拿到反馈清单。", "面完略紧绷，复盘耗时稍久。");
            reviewService.saveOrUpdate(today.minusDays(5), 2, "补齐 MySQL 锁机制薄弱点。", "前一晚晚睡导致次日精力偏低。");
            reviewService.saveOrUpdate(today.minusDays(4), 4, "早睡后状态回升，精准投递 6 家高匹配岗位。", "几乎无岔路。");
            reviewService.saveOrUpdate(today.minusDays(3), 4, "沉淀岗位三维筛选标准，顺利通过一面。", "中途想折腾工具主题，及时止损。");
            reviewService.saveOrUpdate(today.minusDays(2), 5, "整理出 Redis 一致性口述框架，专注度极佳。", "无明显跑偏。");
            reviewService.saveOrUpdate(today.minusDays(1), 4, "美团一面完成 + 收到首家口头意向。", "收到拒信时波动 10 分钟，很快平复。");
            reviewService.saveOrUpdate(today, 4, "完成了简历里最难的一段订单风控项目量化改写，有了一个保底意向后心态稳了很多。", "看到一条 Rust 工具帖子差点跑偏，30 秒内放进停车场后顺利回到主线。");
        }

        if (healthProfileMapper.selectCount(null) == 0) {
            healthService.updateProfile("O 型", 168.0, 56.5, "青霉素不过敏，轻微花粉过敏", "无慢病史", "维生素 D3（每日 1 粒）", "家人紧急联系人");
        }

        MedicalCase dentalCase = null;
        MedicalCase throatCase = null;
        if (medicalCaseMapper.selectCount(null) == 0) {
            dentalCase = healthService.createMedicalCase(
                    "左上第一磨牙根管治疗与全瓷冠修复",
                    "FOLLOW_UP",
                    "口腔专科医院",
                    "牙体牙髓科",
                    "陈明 医师",
                    today.minusDays(28),
                    today.plusDays(10),
                    "已完成 3 步标准根管治疗（初诊开髓 → 根管预备封药 → 根管充填取模），目前等待全瓷冠加工完成后戴冠收尾。",
                    "戴冠前避免用左侧咬硬物，饭后及时使用牙线清洁；下次戴冠预计耗时 40 分钟。"
            );
            throatCase = healthService.createMedicalCase(
                    "换季急性咽喉炎诊治",
                    "TREATING",
                    "市第一人民医院",
                    "耳鼻喉科",
                    "李华 副主任医师",
                    today.minusDays(2),
                    today.plusDays(5),
                    "当前按 7 天疗程服用蓝芩口服液与蒲地蓝消炎片，观察咽痛与扁桃体充血消退情况。",
                    "近一周忌辛辣冰饮，多喝温水，若 5 天后仍痛需复查血常规。"
            );
        }

        MedicalRecord recentOutpatient = null;
        if (medicalMapper.selectCount(null) == 0) {
            Long throatCaseId = throatCase != null ? throatCase.getId() : null;
            Long dentalCaseId = dentalCase != null ? dentalCase.getId() : null;

            // 流水线 1：左上第一磨牙根管治疗（3 次连续节点）
            healthService.createMedicalRecord(
                    dentalCaseId,
                    "INITIAL",
                    today.minusDays(28),
                    "DENTAL",
                    "左上磨牙冷热痛初诊",
                    "口腔专科医院",
                    "牙体牙髓科",
                    "陈明 医师",
                    480.0,
                    "左上后牙喝冷水酸痛、夜间轻微自发痛",
                    "左上第一磨牙深龋继发急性牙髓炎",
                    "牙片示近髓深龋，根尖周未见明显暗影",
                    "局麻下开髓引流 + 失活封药",
                    today.minusDays(18),
                    "",
                    "开髓后疼痛明显缓解，约 10 天后二次复诊清理根管。"
            );
            healthService.createMedicalRecord(
                    dentalCaseId,
                    "TREATMENT",
                    today.minusDays(18),
                    "DENTAL",
                    "根管预备与消炎封药",
                    "口腔专科医院",
                    "牙体牙髓科",
                    "陈明 医师",
                    620.0,
                    "无明显自发痛，咬合偶有轻微胀感",
                    "3 根管长度测定与机用镍钛预备完成",
                    "根测长度稳定，根管内无渗出液",
                    "氢氧化钙糊剂封药消毒",
                    today.minusDays(7),
                    "",
                    "封药期间切勿咬硬物，避免暂封材料脱落。"
            );
            healthService.createMedicalRecord(
                    dentalCaseId,
                    "FOLLOW_UP",
                    today.minusDays(7),
                    "DENTAL",
                    "根管充填与全瓷冠取模",
                    "口腔专科医院",
                    "牙体牙髓科",
                    "陈明 医师",
                    1850.0,
                    "无扣痛、无咬合不适，恢复良好",
                    "热牙胶严密充填 + 数字化口扫取模",
                    "试片示根充恰填，边缘密合",
                    "定制威兰德全瓷牙冠（加工周期约 14 天）",
                    today.plusDays(10),
                    "",
                    "加工完成后医院短信通知预约戴冠，即完成全部疗程。"
            );

            // 流水线 2：换季急性咽喉炎诊治
            recentOutpatient = healthService.createMedicalRecord(
                    throatCaseId,
                    "INITIAL",
                    today.minusDays(2),
                    "OUTPATIENT",
                    "换季急性咽喉炎",
                    "市第一人民医院",
                    "耳鼻喉科",
                    "李华 副主任医师",
                    168.5,
                    "咽部干痛、吞咽异物感、轻微咳嗽",
                    "急性咽喉炎（轻度扁桃体充血）",
                    "体温 37.1°C · 咽后壁充血 · 扁桃体 I 度",
                    "蓝芩口服液（每日3次，饭后半小时温水送服）+ 蒲地蓝消炎片（每日2次，每次3片），疗程 7 天",
                    today.plusDays(5),
                    "",
                    "医生嘱咐近一周忌辛辣冰饮，多喝温水，若 5 天后仍痛需复查血常规。"
            );

            // 独立记录：年度常规体检
            healthService.createMedicalRecord(
                    null,
                    "EXAM",
                    today.minusDays(45),
                    "CHECKUP",
                    "2026 年度全面体检",
                    "市第一人民医院 · 体检中心",
                    "健康管理中心",
                    "王静 主检医师",
                    980.0,
                    "常规年度体检",
                    "血常规、肝肾功能、血糖均正常；轻度维生素 D 偏低、颈椎曲度略直",
                    "空腹血糖 4.9 · 25-羟维生素D 18.6 ng/mL(偏低)",
                    "每日补充维生素 D3（1 粒，随早餐服用），每小时起身活动颈肩",
                    today.plusMonths(10),
                    "",
                    "整体健康状况良好，来年复查维生素 D 指标。"
            );
        }

        if (medPlanMapper.selectCount(null) == 0) {
            Long visitId = recentOutpatient != null ? recentOutpatient.getId() : null;
            var p1 = healthService.createMedicationPlan(
                    visitId,
                    "蓝芩口服液",
                    "2 支 (20ml)",
                    "每日 3 次",
                    "三餐后半小时温水送服，服药期间忌辛辣生冷",
                    "08:30,13:00,20:00",
                    today.minusDays(2),
                    today.plusDays(5),
                    true,
                    "市第一人民医院耳鼻喉科李华医师开具"
            );
            healthService.toggleMedicationDose(p1.getId(), "08:30", today);

            healthService.createMedicationPlan(
                    visitId,
                    "蒲地蓝消炎片",
                    "3 片",
                    "每日 2 次",
                    "早晚餐后口服，不可空腹服用",
                    "08:30,20:00",
                    today.minusDays(2),
                    today.plusDays(5),
                    true,
                    "搭配蓝芩口服液连续服用 7 天"
            );
            healthService.createMedicationPlan(
                    null,
                    "维生素 D3 软胶囊 (1000 IU)",
                    "1 粒",
                    "每日 1 次",
                    "随早餐含油脂食物一起吞服，吸收更佳",
                    "09:00",
                    today.minusDays(30),
                    null,
                    true,
                    "年度体检后日常营养补充"
            );
        }

        if (workoutMapper.selectCount(null) == 0) {
            healthService.createWorkout(today.minusDays(5), "跑步", 35, "MEDIUM", 310, 56.8, "慢跑 5 公里，配速稳定，跑完头脑非常清醒");
            healthService.createWorkout(today.minusDays(3), "力量", 45, "HIGH", 260, 56.6, "核心与背部训练，肩颈放松很多");
            healthService.createWorkout(today.minusDays(1), "瑜伽", 30, "LOW", 110, 56.5, "晚间拉伸放松，入睡质量提升");
        }

        if (mediaMapper.selectCount(null) == 0) {
            leisureService.createMedia("BOOK", "置身事内", "兰小欢", "DONE", 5, "经济,通识",
                    today.minusDays(28), null, "把地方政府与宏观经济讲得极度通透，建立了很多现实世界的底层认知框架。");
            leisureService.createMedia("BOOK", "数据密集型应用系统设计 (DDIA)", "Martin Kleppmann", "DOING", 5, "技术,分布式",
                    null, null, "精读复制与事务章节中，每一章都能直接和后端实践呼应。");
            leisureService.createMedia("MOVIE", "星际穿越", "克里斯托弗·诺兰", "DONE", 5, "科幻,经典",
                    today.minusDays(14), null, "重刷依然震撼，配乐与时间张力把情绪推到了极点。");
            leisureService.createMedia("PODCAST", "纵横四海 · 精力管理与长期主义", "携隐Melody", "WISH", 0, "播客,生活方式",
                    null, null, "留着周末长跑或散步时慢慢听。");
        }

        if (tripMapper.selectCount(null) == 0) {
            leisureService.createTrip("云南大理 · 洱海慢生活", "DONE",
                    today.minusDays(90), today.minusDays(85), 4200.0, 3980.0, "好友 2 人",
                    "防晒霜,墨镜,相机,舒适跑鞋,薄外套",
                    "龙龛码头晨跑看日出、喜洲古镇麦田咖啡、环洱海西线骑行，节奏极其治愈。", null);
            leisureService.createTrip("日本京都 · 春季赏樱与古寺漫步", "PLANNED",
                    today.plusDays(42), today.plusDays(48), 9500.0, null, "独行 / 自由行",
                    "护照签证,西瓜卡,转换插头,移动WiFi,岚山小火车预约",
                    "哲学之道晨走、伏见稻荷大社避开人流早起登顶、宇治抹茶体验。", null);
            leisureService.createTrip("新疆北疆 · 喀纳斯秋色环线", "WISH",
                    null, null, 11000.0, null, "待定",
                    "冲锋衣,保温杯,长焦镜头,无人机电池",
                    "禾木晨雾、赛里木湖自驾、五彩滩日落。", null);
        }

        if (snapshotMapper.selectCount(null) == 0) {
            YearMonth ym = YearMonth.now();
            financeService.saveSnapshot(ym.minusMonths(3).toString(), 68000, 95000, 8000, 7500, "建立紧急备用金 + 宽基指数定投");
            financeService.saveSnapshot(ym.minusMonths(2).toString(), 72000, 102000, 6000, 7200, "控制非必要消费，安全垫稳步增厚");
            financeService.saveSnapshot(ym.minusMonths(1).toString(), 76500, 108000, 4000, 7400, "年终盘点前保持高流动性");
            financeService.saveSnapshot(ym.toString(), 82000, 115000, 2000, 7500, "自由跑道已超过 26 个月，面对职业选择从容许多");
        }

        if (subscriptionMapper.selectCount(null) == 0) {
            financeService.createSubscription("iCloud+ 200GB 云存储", "云服务", 21.0, "MONTHLY",
                    today.plusDays(6), true, "备份照片与个人文档");
            financeService.createSubscription("云服务器 (轻量应用)", "开发工具", 48.0, "MONTHLY",
                    today.plusDays(14), true, "个人项目与实验环境托管");
            financeService.createSubscription("Apple Music / 播客会员", "精神滋养", 11.0, "MONTHLY",
                    today.plusDays(19), true, "专注白噪音与日常听歌");
            financeService.createSubscription("年度体检 / 运动健身卡", "健康投资", 1800.0, "YEARLY",
                    today.plusDays(28), true, "固定年度健康预算");
        }

        if (reminderMapper.selectCount(null) == 0) {
            reminderService.create(
                    "带医保卡与病历本去耳鼻喉科复查咽喉",
                    "1. 携带电子医保卡和上次处方单\n2. 问李华医生停药后是否需要巩固\n3. 顺便咨询换季鼻咽防护建议",
                    "MEDICAL",
                    today.plusDays(5),
                    "09:30",
                    "NONE",
                    "HIGH",
                    true,
                    ""
            );
            reminderService.create(
                    "每月 1 号 3 分钟月度资产盘点",
                    "核对银行卡活期、理财投资余额与信用卡账单，更新安全垫与自由跑道。",
                    "FINANCE",
                    today.plusDays(23),
                    "20:00",
                    "MONTHLY",
                    "NORMAL",
                    false,
                    ""
            );
            reminderService.create(
                    "更换电动牙刷头 & 清理饮水机滤芯",
                    "洗手台下方抽屉里还有 2 个备用刷头。",
                    "LIFE",
                    today.plusDays(2),
                    "21:00",
                    "MONTHLY",
                    "NORMAL",
                    false,
                    ""
            );
            reminderService.create(
                    "个人重要证件与紧急信息备忘",
                    "护照有效期至 2032-08；驾照换证提前 90 天可在交管 12123 线上办理；社保卡密码提示见纸质备忘。",
                    "GENERAL",
                    null,
                    null,
                    "NONE",
                    "NORMAL",
                    true,
                    ""
            );
        }

        if (documentMapper.selectCount(null) == 0) {
            archiveService.createDocument(
                    "CONTRACT",
                    "现住房租赁合同（两居室）",
                    "ZL-2026-0418",
                    "链家 / 房东王先生",
                    today.minusMonths(11),
                    today.plusDays(26),
                    45,
                    "",
                    "提前 30 天与房东确认是否续租，押金 1 个月。"
            );
            archiveService.createDocument(
                    "INSURANCE",
                    "个人百万医疗险（保额 400 万）",
                    "INS-MED-889210",
                    "平安健康保险",
                    today.minusMonths(10),
                    today.plusDays(52),
                    60,
                    "",
                    "含外购药与质子重离子责任，到期前核对续保条款。"
            );
            archiveService.createDocument(
                    "PASSPORT",
                    "中华人民共和国普通护照",
                    "EJ829****",
                    "国家移民管理局",
                    today.minusYears(4),
                    today.plusYears(6),
                    180,
                    "",
                    "出境旅行需确保护照有效期大于 6 个月，放书房上层抽屉档案袋。"
            );
        }

        if (personMapper.selectCount(null) == 0) {
            LocalDate momBday = today.plusDays(6);
            String momBdayStr = String.format("%02d-%02d", momBday.getMonthValue(), momBday.getDayOfMonth());
            archiveService.createPerson(
                    "妈妈",
                    "FAMILY",
                    momBdayStr,
                    "138****6620",
                    "喜欢喝正山小种、爱吃无糖糕点、平时早上喜欢公园快走",
                    today.minusDays(8),
                    7,
                    "生日可以提前买一条羊绒围巾或一套轻便徒步鞋",
                    "每周至少视频通话 1 次，提醒换季体检。"
            );
            archiveService.createPerson(
                    "林嘉（大学挚友）",
                    "FRIEND",
                    "08-19",
                    "139****3108",
                    "手冲咖啡重度爱好者、喜欢科幻小说和徒步",
                    today.minusDays(34),
                    30,
                    "下次见面可以带一袋埃塞俄比亚耶加雪菲豆子",
                    "在杭州做架构师，约好春天一起去徒步。"
            );
            archiveService.createPerson(
                    "陈明 医师",
                    "DOCTOR",
                    null,
                    "口腔专科医院 · 牙体牙髓科",
                    "周二、周四全天坐诊，复诊需提前 7 天在公众号挂号",
                    today.minusDays(7),
                    null,
                    "",
                    "负责左上第一磨牙根管治疗与全瓷冠戴冠。"
            );
        }
    }
}




