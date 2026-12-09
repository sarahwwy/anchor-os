package com.anchoros;

import com.anchoros.mainline.MainlineService;
import com.anchoros.mainline.Milestone;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class AnchorOsApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MainlineService mainlineService;

    @Test
    void fullWorkflow_mainlineInboxPromoteAndReview() throws Exception {
        // 1. 更新核心主线（含目标节点）
        mockMvc.perform(put("/api/mainline/goal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "主线：拿下 Java 后端 Offer",
                                  "description": "每天聚焦 1-3 件小事",
                                  "targetDate": "2026-12-31"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("主线：拿下 Java 后端 Offer"))
                .andExpect(jsonPath("$.data.targetDate").value("2026-12-31"));

        // 2. 在思维倾倒箱记一条想法
        MvcResult thoughtResult = mockMvc.perform(post("/api/inbox/thoughts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "复盘昨天面试被问到的线程池参数问题",
                                  "category": "WORK"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARKED"))
                .andReturn();

        JsonNode thoughtNode = objectMapper.readTree(thoughtResult.getResponse().getContentAsString());
        long thoughtId = thoughtNode.path("data").path("id").asLong();
        assertThat(thoughtId).isPositive();

        // 3. 将想法一键提拔为今日主线聚焦任务
        MvcResult promoteResult = mockMvc.perform(post("/api/inbox/thoughts/" + thoughtId + "/promote"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thought.status").value("PROMOTED"))
                .andExpect(jsonPath("$.data.task.status").value("TODO"))
                .andReturn();

        long taskId = objectMapper.readTree(promoteResult.getResponse().getContentAsString())
                .path("data").path("task").path("id").asLong();

        // 4. 完成 1 个番茄并勾选完成该主线任务
        mockMvc.perform(patch("/api/mainline/tasks/" + taskId + "/pomodoro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completedPomodoros").value(1));

        mockMvc.perform(patch("/api/mainline/tasks/" + taskId + "/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));

        // 5. 保存今日极简复盘并查询 14 天趋势
        mockMvc.perform(put("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "energyLevel": 4,
                                  "progressNote": "完成了线程池复盘并投了 3 家公司",
                                  "distractionNote": "下午差点去刷了一小时技术框架对比，及时停住了"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.energyLevel").value(4));

        mockMvc.perform(get("/api/reviews/trend?days=14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(14));

        // 6. 验证概览统计
        mockMvc.perform(get("/api/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayDoneTasks").value(1))
                .andExpect(jsonPath("$.data.totalReviews").value(1));
    }

    @Test
    void v2Domains_milestonesNotesPipelineAndLifeHabits() throws Exception {
        // 1. 里程碑步骤添加、切换与推入今日聚焦
        Milestone m = mainlineService.createMilestone("M1", "简历量化", "本周", 0);
        MvcResult stepRes = mockMvc.perform(post("/api/mainline/milestones/" + m.getId() + "/steps")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"重写订单链路核心项目\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.done").value(false))
                .andReturn();
        long stepId = objectMapper.readTree(stepRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/mainline/milestones/steps/" + stepId + "/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.done").value(true));

        mockMvc.perform(post("/api/mainline/milestones/steps/" + stepId + "/push-today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originLabel").value("里程碑 M1"));

        // 2. 想法一键转知识卡片 + 编辑卡片
        MvcResult thRes = mockMvc.perform(post("/api/inbox/thoughts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Cache Aside 与 Binlog 异步删缓存口述框架\", \"category\": \"IDEA\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long thId = objectMapper.readTree(thRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult noteRes = mockMvc.perform(post("/api/inbox/thoughts/" + thId + "/to-note"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thought.status").value("NOTED"))
                .andExpect(jsonPath("$.data.note.title").isNotEmpty())
                .andReturn();
        long noteId = objectMapper.readTree(noteRes.getResponse().getContentAsString())
                .path("data").path("note").path("id").asLong();

        mockMvc.perform(put("/api/inbox/notes/" + noteId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"缓存一致性口述\", \"tag\": \"Java 面试\", \"content\": \"先写库再删缓存\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("缓存一致性口述"));

        // 3. 求职看板新建、流转阶段并推入今日任务
        MvcResult jobRes = mockMvc.perform(post("/api/pipeline/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "company": "美团 · 核心本地商业",
                                  "role": "高级 Java 后端开发",
                                  "matchScore": 92,
                                  "salary": "35-45k",
                                  "nextStep": "准备二面系统设计"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("APPLIED"))
                .andReturn();
        long jobId = objectMapper.readTree(jobRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/pipeline/jobs/" + jobId + "/stage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\": \"INTERVIEW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("INTERVIEW"));

        mockMvc.perform(post("/api/pipeline/jobs/" + jobId + "/push-today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originLabel").value("求职看板"));

        // 4. 生活节律习惯新增与打卡切换
        MvcResult habitRes = mockMvc.perform(post("/api/life/habits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"23:30 前入睡\", \"tag\": \"作息\", \"checkToday\": true}"))
                .andExpect(status().isOk())
                .andReturn();
        long habitId = objectMapper.readTree(habitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/life/habits?days=7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dates.length()").value(7));

        mockMvc.perform(post("/api/life/habits/" + habitId + "/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(false));
    }

    @Test
    void v21_thoughtIncubationAndLearningTopics() throws Exception {
        // 1. 创建想法并进行四维评估 + 1 页孵化卡填写
        MvcResult thRes = mockMvc.perform(post("/api/inbox/thoughts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"做一个个人年度复盘自动生成器\", \"category\": \"IDEA\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long thId = objectMapper.readTree(thRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/inbox/thoughts/" + thId + "/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "desireScore": 5,
                                  "valueScore": 4,
                                  "effortLevel": "MEDIUM",
                                  "conflictLevel": "LOW",
                                  "coolingUntil": "2026-12-15",
                                  "decisionOutcome": "INCUBATING",
                                  "goalStatement": "自动聚合每月生活与工作足迹",
                                  "mvpAction": "花 2 小时先做出月度任务与复盘统计接口",
                                  "stopLossRule": "若连续 2 周没点开就精简为纯导出脚本"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.desireScore").value(5))
                .andExpect(jsonPath("$.data.decisionOutcome").value("INCUBATING"))
                .andExpect(jsonPath("$.data.mvpAction").value("花 2 小时先做出月度任务与复盘统计接口"));

        // 2. 一键将孵化卡立项为阶段里程碑
        mockMvc.perform(post("/api/inbox/thoughts/" + thId + "/incubate-milestone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.thought.status").value("PROMOTED"))
                .andExpect(jsonPath("$.data.milestone.title").value("自动聚合每月生活与工作足迹"));

        // 3. 学习主题 CRUD
        MvcResult lrRes = mockMvc.perform(post("/api/inbox/learning")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "DDIA 分布式数据系统",
                                  "category": "技术",
                                  "status": "LEARNING",
                                  "progressPercent": 35,
                                  "nextAction": "读完第 5 章主从复制并输出卡片"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progressPercent").value(35))
                .andReturn();
        long lrId = objectMapper.readTree(lrRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/inbox/learning/" + lrId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"DDIA 分布式数据系统\", \"progressPercent\": 50, \"status\": \"LEARNING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progressPercent").value(50));

        mockMvc.perform(get("/api/inbox/learning"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("DDIA 分布式数据系统"));
    }

    @Test
    void v22_healthProfileMedicalWorkoutsAndUpload() throws Exception {
        // 1. 更新个人基础健康卡
        mockMvc.perform(put("/api/health/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bloodType": "A 型",
                                  "heightCm": 170.0,
                                  "weightKg": 60.5,
                                  "allergies": "海鲜轻微过敏",
                                  "regularMedications": "无"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bloodType").value("A 型"))
                .andExpect(jsonPath("$.data.weightKg").value(60.5));

        // 2. 上传检查单附件（MockMultipartFile）
        org.springframework.mock.web.MockMultipartFile mockFile =
                new org.springframework.mock.web.MockMultipartFile(
                        "file", "report.png", "image/png", new byte[]{1, 2, 3, 4}
                );
        MvcResult upRes = mockMvc.perform(multipart("/api/files/upload").file(mockFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andReturn();
        String uploadedUrl = objectMapper.readTree(upRes.getResponse().getContentAsString())
                .path("data").path("url").asText();

        mockMvc.perform(get(uploadedUrl))
                .andExpect(status().isOk());

        // 3. 记录看病就医档案并关联附件与复查提醒
        mockMvc.perform(post("/api/health/medical")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "visitDate": "2026-12-01",
                                  "recordType": "OUTPATIENT",
                                  "hospital": "协和医院",
                                  "department": "呼吸内科",
                                  "symptoms": "换季咳嗽",
                                  "diagnosis": "轻度咽炎",
                                  "medications": "润喉含片",
                                  "followUpDate": "2026-12-20",
                                  "attachmentUrls": "%s"
                                }
                                """.formatted(uploadedUrl)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hospital").value("协和医院"));

        // 4. 记录运动日志并验证体重同步
        mockMvc.perform(post("/api/health/workouts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sportType": "跑步",
                                  "durationMinutes": 40,
                                  "intensity": "MEDIUM",
                                  "calories": 350,
                                  "weightKg": 59.8,
                                  "feeling": "状态很轻盈"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.durationMinutes").value(40));

        mockMvc.perform(get("/api/health/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weightKg").value(59.8));
    }

    @Test
    void v23_mediaItemsAndTravelTrips() throws Exception {
        // 1. 书影音馆新增与更新评分
        MvcResult mediaRes = mockMvc.perform(post("/api/life/media")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mediaType": "BOOK",
                                  "title": "纳瓦尔宝典",
                                  "creator": "埃里克·乔根森",
                                  "status": "DOING",
                                  "rating": 4,
                                  "tags": "思维,财富",
                                  "comment": "关于杠杆与专长的思考很启发人"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("纳瓦尔宝典"))
                .andReturn();
        long mediaId = objectMapper.readTree(mediaRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/life/media/" + mediaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mediaType": "BOOK",
                                  "title": "纳瓦尔宝典",
                                  "creator": "埃里克·乔根森",
                                  "status": "DONE",
                                  "rating": 5,
                                  "tags": "思维,财富,年度推荐"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.rating").value(5));

        mockMvc.perform(get("/api/life/media?mediaType=BOOK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("纳瓦尔宝典"));

        // 2. 旅行计划与足迹 CRUD
        MvcResult tripRes = mockMvc.perform(post("/api/life/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destination": "云南大理 · 洱海环线",
                                  "status": "PLANNED",
                                  "startDate": "2027-03-10",
                                  "endDate": "2027-03-15",
                                  "budgetAmount": 4500.0,
                                  "companions": "好友同行",
                                  "checklist": "身份证,防晒霜,相机,薄外套",
                                  "highlights": "喜洲麦田、龙龛码头日出、环洱海骑行"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.destination").value("云南大理 · 洱海环线"))
                .andReturn();
        long tripId = objectMapper.readTree(tripRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/life/trips"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].budgetAmount").value(4500.0));

        mockMvc.perform(delete("/api/life/trips/" + tripId))
                .andExpect(status().isOk());
    }

    @Test
    void v24_financeAlmanacRemindersAndExport() throws Exception {
        // 1. 保存两期月度资产快照并校验自由跑道与净资产
        mockMvc.perform(post("/api/finance/snapshots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "snapshotMonth": "2026-11",
                                  "cashAmount": 80000,
                                  "investmentAmount": 120000,
                                  "debtAmount": 10000,
                                  "monthlyExpense": 8000,
                                  "notes": "11 月盘点"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netWorth").value(190000.0));

        mockMvc.perform(post("/api/finance/snapshots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "snapshotMonth": "2026-12",
                                  "cashAmount": 85000,
                                  "investmentAmount": 125000,
                                  "debtAmount": 8000,
                                  "monthlyExpense": 8000,
                                  "notes": "12 月盘点"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netWorth").value(202000.0));

        // 2. 新增固定订阅
        mockMvc.perform(post("/api/finance/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "iCloud+ 200GB",
                                  "category": "云存储",
                                  "amount": 21.0,
                                  "billingCycle": "MONTHLY",
                                  "nextBillingDate": "%s",
                                  "active": true
                                }
                                """.formatted(java.time.LocalDate.now().plusDays(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("iCloud+ 200GB"));

        // 3. 跨领域人生年鉴聚合
        mockMvc.perform(get("/api/reviews/almanac"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.latestNetWorth").value(202000.0))
                .andExpect(jsonPath("$.data.runwayMonths").value(25.3));

        // 4. 跨模块近期提醒
        mockMvc.perform(get("/api/summary/reminders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // 5. 全量 JSON 备份导出
        mockMvc.perform(get("/api/export/backup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").isNotEmpty())
                .andExpect(jsonPath("$.assetSnapshots").isArray())
                .andExpect(jsonPath("$.recurringSubscriptions").isArray())
                .andExpect(jsonPath("$.medicalCases").isArray())
                .andExpect(jsonPath("$.medicationPlans").isArray())
                .andExpect(jsonPath("$.personalDocuments").isArray())
                .andExpect(jsonPath("$.importantPeople").isArray())
                .andExpect(jsonPath("$.personalReminders").isArray());
    }

    @Test
    void v25_medicalDoctorMedicationPlansAndPersonalReminders() throws Exception {
        // 1. 记录精细化就医档案（看什么病 / 医院 / 医生 / 费用）
        MvcResult recRes = mockMvc.perform(post("/api/health/medical")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "visitDate": "2026-12-06",
                                  "recordType": "OUTPATIENT",
                                  "diseaseName": "急性咽喉炎",
                                  "hospital": "市第一人民医院",
                                  "department": "耳鼻喉科",
                                  "doctorName": "李华 副主任医师",
                                  "costAmount": 168.5,
                                  "symptoms": "咽痛干痒、轻微低热",
                                  "diagnosis": "急性咽喉炎（细菌感染可能）",
                                  "medications": "蓝芩口服液 + 蒲地蓝消炎片",
                                  "followUpDate": "%s"
                                }
                                """.formatted(java.time.LocalDate.now().plusDays(4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.diseaseName").value("急性咽喉炎"))
                .andExpect(jsonPath("$.data.doctorName").value("李华 副主任医师"))
                .andReturn();
        long medicalId = objectMapper.readTree(recRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. 创建关联该次看病的结构化处方药与吃法提醒，并完成早间服药打卡
        MvcResult planRes = mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "medicalRecordId": %d,
                                  "drugName": "蓝芩口服液",
                                  "dosage": "2 支 (20ml)",
                                  "frequency": "每日 3 次",
                                  "timingNote": "三餐后半小时温水送服，忌辛辣生冷",
                                  "remindTimes": "08:30,13:00,20:00",
                                  "active": true
                                }
                                """.formatted(medicalId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.drugName").value("蓝芩口服液"))
                .andReturn();
        long planId = objectMapper.readTree(planRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/health/medications/" + planId + "/toggle-dose?slot=08:30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taken").value(true));

        mockMvc.perform(get("/api/health/medications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].linkedDisease").value("急性咽喉炎"))
                .andExpect(jsonPath("$.data[0].todayTakenSlots[0]").value("08:30"));

        // 3. 创建通用个人提醒与周期备忘，校验完成顺延 + 稍后延后 + 置顶
        MvcResult remRes = mockMvc.perform(post("/api/reminders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "更换电动牙刷头",
                                  "content": "备忘：洗漱台抽屉里还有 2 个替换装",
                                  "category": "LIFE",
                                  "remindDate": "%s",
                                  "remindTime": "20:00",
                                  "repeatRule": "MONTHLY",
                                  "priority": "NORMAL",
                                  "pinned": true
                                }
                                """.formatted(java.time.LocalDate.now())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pinned").value(true))
                .andReturn();
        long remId = objectMapper.readTree(remRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/reminders/" + remId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rolledToNext").value(true))
                .andExpect(jsonPath("$.data.reminder.status").value("PENDING"));

        mockMvc.perform(post("/api/reminders/" + remId + "/snooze?days=2"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reminders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("更换电动牙刷头"));
    }

    @Test
    void v26_medicalCasePipelineAndLinkedVisits() throws Exception {
        // 1. 创建长期病程流水线
        MvcResult caseRes = mockMvc.perform(post("/api/health/cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "右侧甲状腺结节 TI-RADS 3 级随访",
                                  "stage": "INITIAL",
                                  "primaryHospital": "协和医院",
                                  "primaryDepartment": "内分泌科",
                                  "primaryDoctor": "周主任",
                                  "startDate": "2026-06-10",
                                  "summary": "每半年复查一次颈部超声与甲功五项",
                                  "attentionNotes": "复查前一天清淡饮食，保持情绪平稳"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("右侧甲状腺结节 TI-RADS 3 级随访"))
                .andReturn();
        long caseId = objectMapper.readTree(caseRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. 关联两次就诊节点（初诊 + 复诊），校验自动汇总费用、就诊次数与关键指标
        mockMvc.perform(post("/api/health/medical")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "caseId": %d,
                                  "visitStage": "INITIAL",
                                  "visitDate": "2026-06-10",
                                  "recordType": "OUTPATIENT",
                                  "diseaseName": "右侧甲状腺结节",
                                  "hospital": "协和医院",
                                  "department": "内分泌科",
                                  "doctorName": "周主任",
                                  "costAmount": 320.0,
                                  "keyIndicators": "结节 4.2x3.1mm · TSH 2.35",
                                  "diagnosis": "TI-RADS 3 级，良性可能大，建议半年随访"
                                }
                                """.formatted(caseId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/health/medical")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "caseId": %d,
                                  "visitStage": "FOLLOW_UP",
                                  "visitDate": "2026-12-05",
                                  "recordType": "OUTPATIENT",
                                  "diseaseName": "右侧甲状腺结节半年复查",
                                  "hospital": "协和医院",
                                  "department": "内分泌科",
                                  "doctorName": "周主任",
                                  "costAmount": 280.0,
                                  "keyIndicators": "结节 4.1x3.0mm · TSH 2.18（稳定无增大）",
                                  "diagnosis": "结节大小稳定，继续年度随访即可",
                                  "followUpDate": "2027-06-05"
                                }
                                """.formatted(caseId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/health/cases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].visitCount").value(2))
                .andExpect(jsonPath("$.data[0].totalCost").value(600.0))
                .andExpect(jsonPath("$.data[0].stage").value("FOLLOW_UP"))
                .andExpect(jsonPath("$.data[0].nextFollowUpDate").value("2027-06-05"))
                .andExpect(jsonPath("$.data[0].records[1].keyIndicators").value("结节 4.1x3.0mm · TSH 2.18（稳定无增大）"));

        // 3. 一键流转病程阶段至已康复结案
        mockMvc.perform(patch("/api/health/cases/" + caseId + "/stage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\": \"RECOVERED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("RECOVERED"));
    }

    @Test
    void v30_butlerBriefingPatrolAndEveningDraft() throws Exception {
        // 1. 创建一条今日待服药物与一条今日提醒，触发管家规则巡检
        mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "drugName": "维生素 C 泡腾片",
                                  "dosage": "1 片",
                                  "frequency": "每日 1 次",
                                  "timingNote": "温水冲服",
                                  "remindTimes": "09:00",
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reminders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "今天提交体检报销单",
                                  "category": "FINANCE",
                                  "remindDate": "%s",
                                  "priority": "HIGH"
                                }
                                """.formatted(java.time.LocalDate.now())))
                .andExpect(status().isOk());

        // 2. 拉取今日管家简报，校验聚合指标与自动预警
        MvcResult briefRes = mockMvc.perform(get("/api/butler/briefing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.greeting").isNotEmpty())
                .andExpect(jsonPath("$.data.pendingMedDosesToday").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.alerts.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andReturn();
        long firstAlertId = objectMapper.readTree(briefRes.getResponse().getContentAsString())
                .path("data").path("alerts").get(0).path("id").asLong();

        // 3. 再次巡检验证幂等去重，并测试一键忽略预警
        mockMvc.perform(post("/api/butler/patrol"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/butler/alerts/" + firstAlertId + "/dismiss"))
                .andExpect(status().isOk());

        // 4. 拉取晚间一键收口复盘初稿
        mockMvc.perform(get("/api/butler/evening-draft"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draftProgressNote").isNotEmpty())
                .andExpect(jsonPath("$.data.suggestedEnergy").isNumber());
    }

    @Test
    void v31_notificationChannelsFeishuAndEmailDryRun() throws Exception {
        // 1. 查询支持的推送渠道类型（含 FEISHU / EMAIL 与预留扩展槽位）
        mockMvc.perform(get("/api/butler/notifications/types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));

        // 2. 新建飞书机器人推送渠道并验证签名密钥脱敏返回
        MvcResult feishuRes = mockMvc.perform(post("/api/butler/notifications/channels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelType": "FEISHU",
                                  "name": "个人飞书管家群",
                                  "enabled": true,
                                  "dailyBriefingEnabled": true,
                                  "briefingTime": "08:30",
                                  "alertPushEnabled": true,
                                  "config": {
                                    "webhookUrl": "https://open.feishu.cn/open-apis/bot/v2/hook/demo-token",
                                    "secret": "my-feishu-sign-secret"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.channelType").value("FEISHU"))
                .andExpect(jsonPath("$.data.config.secret").value("******"))
                .andReturn();
        long feishuId = objectMapper.readTree(feishuRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 3. 新建 SMTP 邮件推送渠道并验证授权码脱敏返回
        MvcResult emailRes = mockMvc.perform(post("/api/butler/notifications/channels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "channelType": "EMAIL",
                                  "name": "个人 QQ 邮箱晨报",
                                  "enabled": true,
                                  "dailyBriefingEnabled": true,
                                  "briefingTime": "08:30",
                                  "alertPushEnabled": false,
                                  "config": {
                                    "smtpHost": "smtp.qq.com",
                                    "smtpPort": 465,
                                    "ssl": true,
                                    "username": "anchor@qq.com",
                                    "password": "smtp-auth-password",
                                    "fromEmail": "anchor@qq.com",
                                    "toEmail": "me@example.com"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.channelType").value("EMAIL"))
                .andExpect(jsonPath("$.data.config.password").value("******"))
                .andReturn();
        long emailId = objectMapper.readTree(emailRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 4. 分别对飞书与邮件渠道执行 dryRun 连通测试
        mockMvc.perform(post("/api/butler/notifications/channels/" + feishuId + "/test?dryRun=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRY_RUN"))
                .andExpect(jsonPath("$.data.channelType").value("FEISHU"));

        mockMvc.perform(post("/api/butler/notifications/channels/" + emailId + "/test?dryRun=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRY_RUN"))
                .andExpect(jsonPath("$.data.channelType").value("EMAIL"));

        // 5. 触发一次今日晨报批量推送（dryRun）并核查推送日志记录
        mockMvc.perform(post("/api/butler/notifications/briefing/push?dryRun=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(get("/api/butler/notifications/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)));
    }

    @Test
    void v32_personalDocumentsAndImportantPeople() throws Exception {
        java.time.LocalDate today = java.time.LocalDate.now();
        // 1. 新增临期证件/合同档案并验证列表查询
        mockMvc.perform(post("/api/life/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "docType": "CONTRACT",
                                  "title": "房屋租赁合同",
                                  "docNumber": "HT-2026-01",
                                  "issuer": "房东张先生",
                                  "expiryDate": "%s",
                                  "remindDaysBefore": 45,
                                  "notes": "到期前 1 个月确认续签"
                                }
                                """.formatted(today.plusDays(15))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("房屋租赁合同"));

        mockMvc.perform(get("/api/life/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].docNumber").value("HT-2026-01"));

        // 2. 新增重要人脉（即将生日 + 超过联系周期），并验证一键「今天已联系」
        java.time.LocalDate bday = today.plusDays(3);
        String bdayStr = String.format("%02d-%02d", bday.getMonthValue(), bday.getDayOfMonth());
        MvcResult personRes = mockMvc.perform(post("/api/life/people")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "老爸",
                                  "relationship": "FAMILY",
                                  "birthday": "%s",
                                  "preferences": "喜欢下棋、喝铁观音",
                                  "lastContactDate": "%s",
                                  "contactIntervalDays": 7,
                                  "giftNotes": "今年送一套紫砂茶具"
                                }
                                """.formatted(bdayStr, today.minusDays(10))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("老爸"))
                .andReturn();
        long personId = objectMapper.readTree(personRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 3. 触发管家巡检，确认证件临期与生日均产生主动预警
        mockMvc.perform(post("/api/butler/patrol"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        // 4. 一键标记今日已联系
        mockMvc.perform(post("/api/life/people/" + personId + "/contacted"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastContactDate").value(today.toString()));
    }

    @Test
    void v33_butlerAssistantChatAndDraftExecution() throws Exception {
        // 1. 保存 AI 管家配置并验证 apiKey 脱敏返回（保持 disabled 以验证纯本地确定性管家）
        mockMvc.perform(put("/api/butler/ai/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": false,
                                  "providerName": "DeepSeek",
                                  "apiBaseUrl": "https://api.deepseek.com/v1",
                                  "apiKey": "sk-demo-secret-key",
                                  "modelName": "deepseek-chat",
                                  "shareFinanceData": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.apiKey").value("******"))
                .andExpect(jsonPath("$.data.hasApiKey").value(true));

        // 2. 一句话同时拆解多条草稿动作（提醒 + 书单）
        MvcResult chatRes = mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "明天上午9点提醒我带医保卡复查，顺便把《深度工作》加入想读书单"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mode").value("LOCAL"))
                .andExpect(jsonPath("$.data.actions.length()").value(2))
                .andReturn();

        var actionsNode = objectMapper.readTree(chatRes.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .path("data").path("actions");

        // 3. 逐条执行用户确认后的草稿卡
        for (var act : actionsNode) {
            String execBody = objectMapper.writeValueAsString(java.util.Map.of(
                    "type", act.path("type").asText(),
                    "payload", objectMapper.convertValue(act.path("payload"), java.util.Map.class)
            ));
            mockMvc.perform(post("/api/butler/ai/execute")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(execBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.executed").value(true));
        }

        // 4. 校验两条记录已真实写入数据库，并测试跨库问答
        mockMvc.perform(get("/api/reminders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/life/media?mediaType=BOOK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("深度工作"));

        mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"我最近看病和证件情况怎么样？\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply").isNotEmpty());
    }
}








