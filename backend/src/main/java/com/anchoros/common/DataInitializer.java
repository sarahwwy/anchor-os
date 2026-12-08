package com.anchoros.common;

import com.anchoros.inbox.InboxService;
import com.anchoros.inbox.KnowledgeNoteRepository;
import com.anchoros.inbox.ThoughtCategory;
import com.anchoros.inbox.ThoughtRepository;
import com.anchoros.life.Habit;
import com.anchoros.life.HabitRepository;
import com.anchoros.life.LifeService;
import com.anchoros.mainline.*;
import com.anchoros.pipeline.JobApplicationRepository;
import com.anchoros.pipeline.JobStage;
import com.anchoros.pipeline.PipelineService;
import com.anchoros.review.DailyReviewRepository;
import com.anchoros.review.ReviewService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 首次启动且对应表为空时，写入温和的开箱引导示例数据，方便零配置体验 AnchorOS V2 全维度工作台。
 */
@Component
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    private final MainlineGoalRepository goalRepository;
    private final FocusTaskRepository taskRepository;
    private final MilestoneRepository milestoneRepository;
    private final ThoughtRepository thoughtRepository;
    private final KnowledgeNoteRepository noteRepository;
    private final JobApplicationRepository jobRepository;
    private final HabitRepository habitRepository;
    private final DailyReviewRepository reviewRepository;

    private final MainlineService mainlineService;
    private final InboxService inboxService;
    private final PipelineService pipelineService;
    private final LifeService lifeService;
    private final ReviewService reviewService;

    public DataInitializer(
            MainlineGoalRepository goalRepository,
            FocusTaskRepository taskRepository,
            MilestoneRepository milestoneRepository,
            ThoughtRepository thoughtRepository,
            KnowledgeNoteRepository noteRepository,
            JobApplicationRepository jobRepository,
            HabitRepository habitRepository,
            DailyReviewRepository reviewRepository,
            MainlineService mainlineService,
            InboxService inboxService,
            PipelineService pipelineService,
            LifeService lifeService,
            ReviewService reviewService
    ) {
        this.goalRepository = goalRepository;
        this.taskRepository = taskRepository;
        this.milestoneRepository = milestoneRepository;
        this.thoughtRepository = thoughtRepository;
        this.noteRepository = noteRepository;
        this.jobRepository = jobRepository;
        this.habitRepository = habitRepository;
        this.reviewRepository = reviewRepository;
        this.mainlineService = mainlineService;
        this.inboxService = inboxService;
        this.pipelineService = pipelineService;
        this.lifeService = lifeService;
        this.reviewService = reviewService;
    }

    @Override
    public void run(String... args) {
        LocalDate today = LocalDate.now();

        if (goalRepository.count() == 0) {
            MainlineGoal goal = mainlineService.getOrCreateActiveGoal();
            mainlineService.updateActiveGoal(
                    "拿下下一份 Java 后端核心开发 Offer",
                    "未来 3 周冻结副业与新语言焦虑，每天只推进 1~3 件求职最小动作，其余想法统一停放至停车场。",
                    today.minusDays(17),
                    today.plusDays(23)
            );
            assert goal != null;
        }

        if (taskRepository.count() == 0) {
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

        if (milestoneRepository.count() == 0) {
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

        if (thoughtRepository.count() == 0) {
            inboxService.createThought("看到有人用 Rust 重写命令行工具，有点手痒想学——先停在停车场，拿到 Offer 后再安排。", ThoughtCategory.IDEA);
            inboxService.createThought("AnchorOS 原型同步进代码后，持续打磨日常使用体验。", ThoughtCategory.WORK);
            inboxService.createThought("收到一家拒绝通知时有点心慌，深呼吸提醒自己：筛选掉不匹配不等于否定积累。", ThoughtCategory.MOOD);
            inboxService.createThought("周末送洗冬季外套，顺便补一袋浅烘挂耳咖啡。", ThoughtCategory.LIFE);
        }

        if (noteRepository.count() == 0) {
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

        if (jobRepository.count() == 0) {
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

        if (habitRepository.count() == 0) {
            Habit h1 = lifeService.createHabit("23:30 前入睡", "作息", true);
            Habit h2 = lifeService.createHabit("运动 30 分钟", "精力", false);
            Habit h3 = lifeService.createHabit("饮水 ≥ 1.8L", "基础", true);
            Habit h4 = lifeService.createHabit("午休 20 分钟", "恢复", true);
            Habit h5 = lifeService.createHabit("阅读 20 分钟", "滋养", false);

            // 近几天温和打卡引导数据
            for (int d : new int[]{6, 5, 3, 2, 1}) lifeService.toggleCheckin(h1.getId(), today.minusDays(d));
            for (int d : new int[]{6, 4, 2, 1}) lifeService.toggleCheckin(h2.getId(), today.minusDays(d));
            for (int d : new int[]{6, 5, 4, 3, 1}) lifeService.toggleCheckin(h3.getId(), today.minusDays(d));
            for (int d : new int[]{5, 4, 3, 2}) lifeService.toggleCheckin(h4.getId(), today.minusDays(d));
            for (int d : new int[]{6, 3, 2, 1}) lifeService.toggleCheckin(h5.getId(), today.minusDays(d));
        }

        if (reviewRepository.count() == 0) {
            reviewService.saveOrUpdate(today.minusDays(6), 3, "完成第一场正式一面并拿到反馈清单。", "面完略紧绷，复盘耗时稍久。");
            reviewService.saveOrUpdate(today.minusDays(5), 2, "补齐 MySQL 锁机制薄弱点。", "前一晚晚睡导致次日精力偏低。");
            reviewService.saveOrUpdate(today.minusDays(4), 4, "早睡后状态回升，精准投递 6 家高匹配岗位。", "几乎无岔路。");
            reviewService.saveOrUpdate(today.minusDays(3), 4, "沉淀岗位三维筛选标准，顺利通过一面。", "中途想折腾工具主题，及时止损。");
            reviewService.saveOrUpdate(today.minusDays(2), 5, "整理出 Redis 一致性口述框架，专注度极佳。", "无明显跑偏。");
            reviewService.saveOrUpdate(today.minusDays(1), 4, "美团一面完成 + 收到首家口头意向。", "收到拒信时波动 10 分钟，很快平复。");
            reviewService.saveOrUpdate(today, 4, "完成了简历里最难的一段订单风控项目量化改写，有了一个保底意向后心态稳了很多。", "看到一条 Rust 工具帖子差点跑偏，30 秒内放进停车场后顺利回到主线。");
        }
    }
}
