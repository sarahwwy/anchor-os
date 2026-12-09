package com.anchoros.butler.ai;

import com.anchoros.butler.ButlerService;
import com.anchoros.finance.AssetSnapshot;
import com.anchoros.finance.AssetSnapshotMapper;
import com.anchoros.finance.RecurringSubscription;
import com.anchoros.finance.RecurringSubscriptionMapper;
import com.anchoros.health.*;
import com.anchoros.inbox.InboxService;
import com.anchoros.inbox.ThoughtCategory;
import com.anchoros.ledger.*;
import com.anchoros.life.*;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.FocusTaskMapper;
import com.anchoros.mainline.MainlineService;
import com.anchoros.reminder.PersonalReminder;
import com.anchoros.reminder.PersonalReminderMapper;
import com.anchoros.reminder.ReminderService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * V3.3 一句话 AI 个人管家服务：
 * - 双模式运行：已配置 OpenAI 兼容模型时优先调用外部大模型（受财务隐私开关控制）；未配置或调用失败时，自动由纯本地确定性管家 NLU 兜底。
 * - Human-in-the-Loop：AI 仅返回结构化动作草稿卡（DraftAction），由用户点击「确认执行」后才调用真实领域 Service 落库。
 */
@Service
public class ButlerAssistantService {

    private static final String SECRET_MASK = "******";
    private static final Pattern BOOK_TITLE_PATTERN = Pattern.compile("《([^》]{1,60})》");
    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern TIME_COLON_PATTERN = Pattern.compile("(\\d{1,2})[:：](\\d{2})");
    private static final Pattern TIME_CN_PATTERN = Pattern.compile("(上午|早上|中午|下午|晚上)?\\s*(\\d{1,2})\\s*点(半|(\\d{1,2})分?)?");
    private static final Pattern LEDGER_AMOUNT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块|块钱|¥)");

    private final ButlerAiConfigMapper configMapper;
    private final ButlerService butlerService;
    private final MainlineService mainlineService;
    private final FocusTaskMapper taskMapper;
    private final InboxService inboxService;
    private final HealthService healthService;
    private final MedicalCaseMapper medicalCaseMapper;
    private final MedicalRecordMapper medicalRecordMapper;
    private final ReminderService reminderService;
    private final PersonalReminderMapper reminderMapper;
    private final LifeLeisureService leisureService;
    private final MediaItemMapper mediaMapper;
    private final TravelTripMapper tripMapper;
    private final PersonalDocumentMapper documentMapper;
    private final ImportantPersonMapper personMapper;
    private final AssetSnapshotMapper snapshotMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;
    private final LedgerService ledgerService;
    private final LedgerAccountMapper ledgerAccountMapper;
    private final LedgerCategoryMapper ledgerCategoryMapper;
    private final LedgerBudgetAndReportService ledgerBudgetService;
    private final HealthIndicatorService indicatorService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public ButlerAssistantService(
            ButlerAiConfigMapper configMapper,
            ButlerService butlerService,
            MainlineService mainlineService,
            FocusTaskMapper taskMapper,
            InboxService inboxService,
            HealthService healthService,
            MedicalCaseMapper medicalCaseMapper,
            MedicalRecordMapper medicalRecordMapper,
            ReminderService reminderService,
            PersonalReminderMapper reminderMapper,
            LifeLeisureService leisureService,
            MediaItemMapper mediaMapper,
            TravelTripMapper tripMapper,
            PersonalDocumentMapper documentMapper,
            ImportantPersonMapper personMapper,
            AssetSnapshotMapper snapshotMapper,
            RecurringSubscriptionMapper subscriptionMapper,
            LedgerService ledgerService,
            LedgerAccountMapper ledgerAccountMapper,
            LedgerCategoryMapper ledgerCategoryMapper,
            LedgerBudgetAndReportService ledgerBudgetService,
            HealthIndicatorService indicatorService,
            ObjectMapper objectMapper
    ) {
        this.configMapper = configMapper;
        this.butlerService = butlerService;
        this.mainlineService = mainlineService;
        this.taskMapper = taskMapper;
        this.inboxService = inboxService;
        this.healthService = healthService;
        this.medicalCaseMapper = medicalCaseMapper;
        this.medicalRecordMapper = medicalRecordMapper;
        this.reminderService = reminderService;
        this.reminderMapper = reminderMapper;
        this.leisureService = leisureService;
        this.mediaMapper = mediaMapper;
        this.tripMapper = tripMapper;
        this.documentMapper = documentMapper;
        this.personMapper = personMapper;
        this.snapshotMapper = snapshotMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.ledgerService = ledgerService;
        this.ledgerAccountMapper = ledgerAccountMapper;
        this.ledgerCategoryMapper = ledgerCategoryMapper;
        this.ledgerBudgetService = ledgerBudgetService;
        this.indicatorService = indicatorService;
        this.objectMapper = objectMapper;
    }

    public record AiConfigView(
            boolean enabled,
            String providerName,
            String apiBaseUrl,
            String apiKey,
            boolean hasApiKey,
            String modelName,
            boolean shareFinanceData
    ) {}

    public record DraftAction(
            String id,
            String type,
            String label,
            String summary,
            String targetDomain,
            Map<String, Object> payload
    ) {}

    public record ChatResponse(
            String mode,
            String reply,
            List<DraftAction> actions
    ) {}

    public record ExecuteResult(
            boolean executed,
            String type,
            String summary,
            String targetDomain
    ) {}

    // ==================== AI 模型配置 CRUD（密钥脱敏） ====================

    @Transactional
    public AiConfigView getConfigView() {
        ButlerAiConfig cfg = getOrCreateConfig();
        boolean hasKey = cfg.getApiKey() != null && !cfg.getApiKey().isBlank();
        return new AiConfigView(
                cfg.isEnabled(),
                cfg.getProviderName(),
                cfg.getApiBaseUrl(),
                hasKey ? SECRET_MASK : "",
                hasKey,
                cfg.getModelName(),
                cfg.isShareFinanceData()
        );
    }

    @Transactional
    public AiConfigView saveConfig(
            Boolean enabled,
            String providerName,
            String apiBaseUrl,
            String apiKey,
            String modelName,
            Boolean shareFinanceData
    ) {
        ButlerAiConfig cfg = getOrCreateConfig();
        if (enabled != null) cfg.setEnabled(enabled);
        if (providerName != null && !providerName.isBlank()) cfg.setProviderName(providerName.trim());
        if (apiBaseUrl != null && !apiBaseUrl.isBlank()) cfg.setApiBaseUrl(apiBaseUrl.trim());
        if (apiKey != null && !apiKey.isBlank() && !SECRET_MASK.equals(apiKey.trim())) {
            cfg.setApiKey(apiKey.trim());
        }
        if (modelName != null && !modelName.isBlank()) cfg.setModelName(modelName.trim());
        if (shareFinanceData != null) cfg.setShareFinanceData(shareFinanceData);
        cfg.setUpdatedAt(Instant.now());
        configMapper.updateById(cfg);
        return getConfigView();
    }

    private ButlerAiConfig getOrCreateConfig() {
        List<ButlerAiConfig> all = configMapper.selectList(null);
        if (!all.isEmpty()) {
            return all.get(0);
        }
        ButlerAiConfig cfg = new ButlerAiConfig();
        cfg.setEnabled(false);
        cfg.setProviderName("DeepSeek");
        cfg.setApiBaseUrl("https://api.deepseek.com/v1");
        cfg.setModelName("deepseek-chat");
        cfg.setShareFinanceData(false);
        cfg.setUpdatedAt(Instant.now());
        configMapper.insert(cfg);
        return cfg;
    }

    // ==================== 对话问答与一句话草稿拆解 ====================

    @Transactional(readOnly = true)
    public ChatResponse chat(String userMessage) {
        String msg = userMessage == null ? "" : userMessage.trim();
        if (msg.isEmpty()) {
            return new ChatResponse("LOCAL", "你好！我是你的 AnchorOS 个人管家。你可以直接问我看病用药、资产订阅、证件到期、人脉生日，或者一句话让我帮你建提醒、加书单、记任务。", List.of());
        }

        ButlerAiConfig cfg = getOrCreateConfig();
        if (cfg.isEnabled()
                && cfg.getApiBaseUrl() != null && !cfg.getApiBaseUrl().isBlank()
                && cfg.getApiKey() != null && !cfg.getApiKey().isBlank()) {
            try {
                return callExternalLlm(cfg, msg);
            } catch (Exception e) {
                ChatResponse fallback = localChat(msg);
                return new ChatResponse(
                        "LOCAL_FALLBACK",
                        fallback.reply() + "\n\n（提示：外部大模型调用暂未连通：" + e.getMessage() + "，已由本地管家直接为你检索与拆解）",
                        fallback.actions()
                );
            }
        }
        return localChat(msg);
    }

    // ==================== 用户确认后执行草稿落库 ====================

    @Transactional
    public ExecuteResult executeAction(String type, Map<String, Object> payload) {
        String norm = type == null ? "" : type.trim().toUpperCase();
        Map<String, Object> data = payload != null ? payload : Map.of();

        return switch (norm) {
            case "CREATE_REMINDER" -> {
                String title = str(data.get("title"), "未命名提醒");
                String content = str(data.get("content"), "");
                String category = str(data.get("category"), "GENERAL");
                LocalDate remindDate = parseDate(data.get("remindDate"));
                String remindTime = str(data.get("remindTime"), null);
                String repeatRule = str(data.get("repeatRule"), "NONE");
                String priority = str(data.get("priority"), "NORMAL");
                reminderService.create(title, content, category, remindDate, remindTime, repeatRule, priority, false, "");
                yield new ExecuteResult(true, norm, "已写入提醒备忘：「" + title + "」", "reminders");
            }
            case "CREATE_TASK" -> {
                String title = str(data.get("title"), "未命名任务");
                String notes = str(data.get("notes"), "");
                LocalDate focusDate = parseDate(data.get("focusDate"));
                mainlineService.createTask(title, notes, focusDate != null ? focusDate : LocalDate.now(), null, "AI 管家", 1);
                yield new ExecuteResult(true, norm, "已加入今日聚焦任务：「" + title + "」", "hub");
            }
            case "CREATE_THOUGHT" -> {
                String content = str(data.get("content"), "灵感记录");
                String catStr = str(data.get("category"), "IDEA").toUpperCase();
                ThoughtCategory cat;
                try {
                    cat = ThoughtCategory.valueOf(catStr);
                } catch (Exception ex) {
                    cat = ThoughtCategory.IDEA;
                }
                inboxService.createThought(content, cat);
                yield new ExecuteResult(true, norm, "已停放到想法停车场：「" + content + "」", "mind");
            }
            case "CREATE_MEDIA" -> {
                String title = str(data.get("title"), "未命名作品");
                String mediaType = str(data.get("mediaType"), "BOOK").toUpperCase();
                String status = str(data.get("status"), "WISH").toUpperCase();
                String creator = str(data.get("creator"), "");
                String comment = str(data.get("comment"), "");
                leisureService.createMedia(mediaType, title, creator, status, 0, "管家添加", null, null, comment);
                yield new ExecuteResult(true, norm, "已加入书影音馆：《" + title + "》", "life");
            }
            case "CREATE_MEDICAL" -> {
                String diseaseName = str(data.get("diseaseName"), "就诊记录");
                String hospital = str(data.get("hospital"), "待补充医院");
                String department = str(data.get("department"), "");
                String doctorName = str(data.get("doctorName"), "");
                String symptoms = str(data.get("symptoms"), "");
                String diagnosis = str(data.get("diagnosis"), "");
                String medications = str(data.get("medications"), "");
                LocalDate visitDate = parseDate(data.get("visitDate"));
                LocalDate followUpDate = parseDate(data.get("followUpDate"));
                healthService.createMedicalRecord(
                        null, "INITIAL", visitDate != null ? visitDate : LocalDate.now(),
                        "OUTPATIENT", diseaseName, hospital, department, doctorName,
                        null, symptoms, diagnosis, "", medications, followUpDate, "", "由 AI 管家对话记录"
                );
                yield new ExecuteResult(true, norm, "已登记就医记录：「" + diseaseName + "」", "health");
            }
            case "CREATE_LEDGER_ENTRY" -> {
                String entryType = str(data.get("entryType"), "EXPENSE").toUpperCase();
                BigDecimal amount = data.get("amount") != null
                        ? new BigDecimal(String.valueOf(data.get("amount"))) : BigDecimal.ZERO;
                LocalDate entryDate = parseDate(data.get("entryDate"));
                Long accountId = data.get("accountId") != null ? ((Number) data.get("accountId")).longValue() : null;
                Long categoryId = data.get("categoryId") != null ? ((Number) data.get("categoryId")).longValue() : null;
                String note = str(data.get("note"), "");
                String merchant = str(data.get("merchant"), "");
                if (accountId == null) {
                    List<LedgerAccount> accs = ledgerAccountMapper.selectList(
                            new LambdaQueryWrapper<LedgerAccount>().eq(LedgerAccount::getActive, true));
                    if (accs.isEmpty()) throw new IllegalArgumentException("请先创建一个记账账户");
                    accountId = accs.getFirst().getId();
                }
                if (categoryId == null) {
                    ledgerService.ensureBuiltinCategories();
                    List<LedgerCategory> cats = ledgerCategoryMapper.selectList(
                            new LambdaQueryWrapper<LedgerCategory>()
                                    .eq(LedgerCategory::getDirection, entryType)
                                    .eq(LedgerCategory::getActive, true));
                    if (!cats.isEmpty()) categoryId = cats.getFirst().getId();
                }
                ledgerService.createEntry(new LedgerService.EntryRequest(
                        entryType, amount, entryDate != null ? entryDate : LocalDate.now(), null,
                        accountId, null, categoryId, merchant, note, null, null, "BUTLER", null));
                yield new ExecuteResult(true, norm, "已记一笔：" + ("INCOME".equals(entryType) ? "+" : "-") + "¥" + amount + " " + note, "finance");
            }
            default -> throw new IllegalArgumentException("暂不支持该管家动作类型: " + type);
        };
    }

    // ==================== 本地确定性管家 NLU（零 API Key 开箱可用） ====================

    private ChatResponse localChat(String msg) {
        List<DraftAction> actions = extractDraftActions(msg);
        boolean looksLikeQuestion = msg.contains("？") || msg.contains("?")
                || containsAny(msg, "多少", "什么", "怎么", "哪些", "有没有", "查", "看看", "帮我看", "总结", "概览", "情况", "何时", "什么时候");

        StringBuilder reply = new StringBuilder();
        if (!actions.isEmpty()) {
            reply.append("明白！我已从你的话里整理出 ").append(actions.size()).append(" 条待确认草稿卡，核对无误后点击下方「确认执行 ✓」即可直接写入对应模块：");
        }

        if (actions.isEmpty() || looksLikeQuestion) {
            String qa = answerFromLocalDatabase(msg);
            if (!reply.isEmpty()) {
                reply.append("\n\n");
            }
            reply.append(qa);
        }

        return new ChatResponse("LOCAL", reply.toString(), actions);
    }

    private List<DraftAction> extractDraftActions(String msg) {
        List<DraftAction> actions = new ArrayList<>();
        // 支持一句话拆多段（按分号、换行、或「顺便/另外/还有」）
        String[] segments = msg.split("[;；\\n]+|(?:，|,)?\\s*(?:顺便|另外|同时|还有)");
        LocalDate today = LocalDate.now();

        for (String rawSeg : segments) {
            String seg = rawSeg.trim();
            if (seg.length() < 3) continue;

            // 1. 书影音馆动作（包含《...》且涉及读/看/加入/想读/想看/书/电影/剧/播客）
            Matcher bookMatcher = BOOK_TITLE_PATTERN.matcher(seg);
            if (bookMatcher.find() && containsAny(seg, "书", "读", "看", "电影", "剧", "播客", "书单", "片单", "加入", "添加", "记录")) {
                String title = bookMatcher.group(1).trim();
                String mediaType = "BOOK";
                if (containsAny(seg, "电影", "影片", "片单")) mediaType = "MOVIE";
                else if (containsAny(seg, "剧", "动漫", "纪录片")) mediaType = "SERIES";
                else if (containsAny(seg, "播客", "音频")) mediaType = "PODCAST";

                String status = containsAny(seg, "看完", "读完", "已看", "已读") ? "DONE"
                        : (containsAny(seg, "在看", "在读") ? "DOING" : "WISH");
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("mediaType", mediaType);
                payload.put("title", title);
                payload.put("status", status);
                actions.add(new DraftAction(
                        UUID.randomUUID().toString().substring(0, 8),
                        "CREATE_MEDIA",
                        "书影音馆",
                        "添加《" + title + "》至书影音馆（" + mediaTypeLabel(mediaType) + " · " + statusLabel(status) + "）",
                        "life",
                        payload
                ));
                continue;
            }

            // 2. 个人提醒 / 备忘动作
            if (containsAny(seg, "提醒我", "提醒", "备忘：", "备忘:", "记得", "别忘了")
                    && !containsAny(seg, "有哪些提醒", "查提醒", "看看提醒", "多少提醒", "提醒情况")) {
                LocalDate date = extractRelativeDate(seg, today);
                String time = extractTime(seg);
                String cleanTitle = cleanReminderTitle(seg);
                if (!cleanTitle.isEmpty()) {
                    String category = containsAny(seg, "医", "病", "药", "复查", "挂号", "医保") ? "MEDICAL"
                            : (containsAny(seg, "房租", "还", "账单", "保单", "续费", "钱") ? "FINANCE"
                            : (containsAny(seg, "生日", "纪念日") ? "BIRTHDAY" : "GENERAL"));
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("title", cleanTitle);
                    payload.put("category", category);
                    payload.put("remindDate", date.toString());
                    if (time != null) payload.put("remindTime", time);
                    payload.put("repeatRule", containsAny(seg, "每天", "每日") ? "DAILY"
                            : (containsAny(seg, "每周") ? "WEEKLY"
                            : (containsAny(seg, "每月") ? "MONTHLY" : "NONE")));
                    payload.put("priority", containsAny(seg, "重要", "紧急", "一定", "务必", "复查", "医保") ? "HIGH" : "NORMAL");

                    actions.add(new DraftAction(
                            UUID.randomUUID().toString().substring(0, 8),
                            "CREATE_REMINDER",
                            "新建提醒",
                            cleanTitle + "（" + date + (time != null ? " " + time : "") + "）",
                            "reminders",
                            payload
                    ));
                    continue;
                }
            }

            // 3. 今日聚焦任务动作
            if (containsAny(seg, "任务：", "任务:", "今日任务", "专注任务", "今天要完成", "加个任务", "记个任务")) {
                String taskTitle = seg.replaceAll("^(?:帮我|请)?(?:加个|记个|新建|添加)?(?:今日|专注)?任务[：:\\s]*", "")
                        .replaceAll("^今天要完成[：:\\s]*", "")
                        .trim();
                if (!taskTitle.isEmpty()) {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("title", taskTitle);
                    payload.put("focusDate", extractRelativeDate(seg, today).toString());
                    actions.add(new DraftAction(
                            UUID.randomUUID().toString().substring(0, 8),
                            "CREATE_TASK",
                            "今日聚焦任务",
                            "加入今日聚焦：「" + taskTitle + "」",
                            "hub",
                            payload
                    ));
                    continue;
                }
            }

            // 4. 想法停车场动作
            if (containsAny(seg, "想法：", "想法:", "灵感：", "灵感:", "停放想法", "记个想法")) {
                String thought = seg.replaceAll("^(?:帮我|请)?(?:停放|记个|记录)?(?:想法|灵感)[：:\\s]*", "").trim();
                if (!thought.isEmpty()) {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("content", thought);
                    payload.put("category", "IDEA");
                    actions.add(new DraftAction(
                            UUID.randomUUID().toString().substring(0, 8),
                            "CREATE_THOUGHT",
                            "想法停车场",
                            "存入想法停车场：「" + thought + "」",
                            "mind",
                            payload
                    ));
                    continue;
                }
            }

            // 5. 一句话记账动作（如："午饭花了32块，微信付的"）
            Matcher amtMatcher = LEDGER_AMOUNT_PATTERN.matcher(seg);
            if (amtMatcher.find() && containsAny(seg, "花", "消费", "买", "付", "吃", "打车", "收到", "收入", "入账", "工资", "报销", "记账")) {
                BigDecimal amount = new BigDecimal(amtMatcher.group(1));
                String entryType = containsAny(seg, "收到", "收入", "入账", "工资", "报销") ? "INCOME" : "EXPENSE";
                LocalDate date = extractRelativeDate(seg, today);
                Long matchedAccId = matchAccountIdByText(seg);
                Long matchedCatId = matchCategoryIdByText(seg, entryType);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("entryType", entryType);
                payload.put("amount", amount);
                payload.put("entryDate", date.toString());
                if (matchedAccId != null) payload.put("accountId", matchedAccId);
                if (matchedCatId != null) payload.put("categoryId", matchedCatId);
                payload.put("note", seg);
                actions.add(new DraftAction(
                        UUID.randomUUID().toString().substring(0, 8),
                        "CREATE_LEDGER_ENTRY",
                        "记一笔",
                        ("INCOME".equals(entryType) ? "收入 +" : "支出 -") + "¥" + amount + " · " + seg,
                        "finance",
                        payload
                ));
            }
        }
        return actions;
    }

    private Long matchAccountIdByText(String seg) {
        List<LedgerAccount> accs = ledgerAccountMapper.selectList(
                new LambdaQueryWrapper<LedgerAccount>().eq(LedgerAccount::getActive, true));
        for (LedgerAccount a : accs) {
            if (seg.contains(a.getName())) return a.getId();
        }
        if (seg.contains("微信")) {
            return accs.stream().filter(a -> a.getName().contains("微信")).map(LedgerAccount::getId).findFirst().orElse(null);
        }
        if (seg.contains("支付宝")) {
            return accs.stream().filter(a -> a.getName().contains("支付宝")).map(LedgerAccount::getId).findFirst().orElse(null);
        }
        if (seg.contains("现金")) {
            return accs.stream().filter(a -> a.getName().contains("现金")).map(LedgerAccount::getId).findFirst().orElse(null);
        }
        return accs.isEmpty() ? null : accs.getFirst().getId();
    }

    private Long matchCategoryIdByText(String seg, String entryType) {
        ledgerService.ensureBuiltinCategories();
        List<LedgerCategory> cats = ledgerCategoryMapper.selectList(
                new LambdaQueryWrapper<LedgerCategory>()
                        .eq(LedgerCategory::getDirection, entryType)
                        .eq(LedgerCategory::getActive, true));
        if ("EXPENSE".equals(entryType)) {
            if (containsAny(seg, "午饭", "晚饭", "早饭", "饭", "咖啡", "奶茶", "吃", "外卖")) {
                return cats.stream().filter(c -> "餐饮".equals(c.getName())).map(LedgerCategory::getId).findFirst().orElse(null);
            }
            if (containsAny(seg, "打车", "地铁", "公交", "高铁", "机票", "加油")) {
                return cats.stream().filter(c -> "交通".equals(c.getName())).map(LedgerCategory::getId).findFirst().orElse(null);
            }
            if (containsAny(seg, "药", "看病", "挂号", "体检")) {
                return cats.stream().filter(c -> "医疗".equals(c.getName())).map(LedgerCategory::getId).findFirst().orElse(null);
            }
        }
        for (LedgerCategory c : cats) {
            if (seg.contains(c.getName())) return c.getId();
        }
        return cats.isEmpty() ? null : cats.getFirst().getId();
    }

    private String answerFromLocalDatabase(String msg) {
        LocalDate today = LocalDate.now();
        List<String> blocks = new ArrayList<>();

        // 1. 看病 / 病程 / 用药 / 体检指标
        List<HealthService.MedicationPlanView> activeMeds = healthService.listMedicationPlans(today).stream()
                .filter(HealthService.MedicationPlanView::active)
                .toList();
        boolean mentionsDrug = activeMeds.stream()
                .anyMatch(m -> m.drugName() != null && msg.contains(m.drugName()));
        if (mentionsDrug || containsAny(msg, "病", "医", "牙", "药", "体检", "复查", "健康", "咽喉", "挂号", "指标", "血脂", "血糖", "尿酸", "蛋白", "血压", "ldl")) {
            List<MedicalCase> cases = medicalCaseMapper.selectList(null);
            List<MedicalRecord> records = medicalRecordMapper.selectList(
                    new LambdaQueryWrapper<MedicalRecord>().orderByDesc(MedicalRecord::getVisitDate)
            );

            double totalCost = records.stream()
                    .filter(r -> r.getCostAmount() != null)
                    .mapToDouble(MedicalRecord::getCostAmount).sum();
            StringBuilder sb = new StringBuilder("【健康与就医档案】\n");
            sb.append("- 共记录 ").append(records.size()).append(" 次就诊/检查，累计登记医疗花费 ¥").append(String.format("%.1f", totalCost)).append("。\n");
            if (!cases.isEmpty()) {
                sb.append("- 长期病程专题（").append(cases.size()).append(" 个）：\n");
                for (MedicalCase c : cases.stream().limit(4).toList()) {
                    sb.append("  · ").append(c.getTitle()).append("（阶段：").append(stageLabel(c.getStage()));
                    if (c.getNextFollowUpDate() != null) {
                        sb.append("，下次复查 ").append(c.getNextFollowUpDate());
                    }
                    sb.append("）\n");
                }
            }
            if (!activeMeds.isEmpty()) {
                sb.append("- 当前在服药物（").append(activeMeds.size()).append(" 种）：\n");
                for (var m : activeMeds) {
                    long taken = m.slots().stream().filter(s -> m.todayTakenSlots().contains(s)).count();
                    sb.append("  · ").append(m.drugName()).append("（").append(m.dosage()).append(" · ").append(m.frequency())
                            .append("，今日已打卡 ").append(taken).append("/").append(m.slots().size());
                    if (m.daysLeft() != null) {
                        sb.append("，剩余可用 ").append(m.daysLeft()).append(" 天，预计 ").append(m.runOutDate()).append(" 用完");
                    }
                    sb.append("）\n");
                }
            }

            // 指标趋势查询
            List<IndicatorDefinition> defs = indicatorService.listDefinitions();
            for (IndicatorDefinition def : defs) {
                String lowerMsg = msg.toLowerCase(Locale.ROOT);
                boolean matched = lowerMsg.contains(def.getName().toLowerCase(Locale.ROOT))
                        || lowerMsg.contains(def.getCode().toLowerCase(Locale.ROOT))
                        || ("LDL_C".equals(def.getCode()) && lowerMsg.contains("ldl"));
                if (matched) {
                    List<Map<String, Object>> series = indicatorService.trend(List.of(def.getCode()), "all");
                    if (!series.isEmpty()) {
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> pts = (List<Map<String, Object>>) series.getFirst().get("points");
                        if (pts != null && !pts.isEmpty()) {
                            int fromIdx = Math.max(0, pts.size() - 3);
                            List<Map<String, Object>> recent = pts.subList(fromIdx, pts.size());
                            StringBuilder vals = new StringBuilder();
                            for (Map<String, Object> pt : recent) {
                                if (!vals.isEmpty()) vals.append(" → ");
                                vals.append(pt.get("date")).append(": ").append(pt.get("value")).append(" ").append(def.getUnit());
                            }
                            String trendDesc = "平稳";
                            if (recent.size() >= 2) {
                                BigDecimal first = new BigDecimal(String.valueOf(recent.getFirst().get("value")));
                                BigDecimal last = new BigDecimal(String.valueOf(recent.getLast().get("value")));
                                if (first.compareTo(BigDecimal.ZERO) != 0) {
                                    BigDecimal pct = last.subtract(first).abs()
                                            .multiply(new BigDecimal("100"))
                                            .divide(first.abs(), 1, RoundingMode.HALF_UP);
                                    if (pct.compareTo(new BigDecimal("5")) >= 0) {
                                        trendDesc = last.compareTo(first) > 0 ? "上升" : "下降";
                                    }
                                }
                            }
                            sb.append("- ").append(def.getName()).append(" 最近趋势（").append(trendDesc).append("）：").append(vals).append("\n");
                        }
                    }
                }
            }
            blocks.add(sb.toString().trim());
        }

        // 2. 财务 / 资产 / 自由跑道 / 固定订阅 / 收支记账与预算
        if (containsAny(msg, "钱", "资产", "净资产", "跑道", "安全垫", "订阅", "扣费", "财务", "开销", "支出", "预算", "余额", "收入", "花")) {
            List<AssetSnapshot> snaps = snapshotMapper.selectList(
                    new LambdaQueryWrapper<AssetSnapshot>().orderByDesc(AssetSnapshot::getSnapshotMonth)
            );
            List<RecurringSubscription> subs = subscriptionMapper.selectList(
                    new LambdaQueryWrapper<RecurringSubscription>().eq(RecurringSubscription::isActive, true)
            );
            StringBuilder sb = new StringBuilder("【财务安全垫、收支与订阅】\n");
            String curMonth = YearMonth.from(today).toString();
            Map<String, Object> mReport = ledgerBudgetService.monthlyReport(curMonth);
            Map<String, Object> mBudgets = ledgerBudgetService.getBudgets(curMonth);
            Map<String, Object> accSummary = ledgerService.listAccounts();
            sb.append("- 本月记账（").append(curMonth).append("）：收入 ¥").append(mReport.get("totalIncome"))
                    .append(" · 支出 ¥").append(mReport.get("totalExpense"))
                    .append(" · 结余 ¥").append(mReport.get("balance")).append("。\n");
            @SuppressWarnings("unchecked")
            Map<String, Object> totalBudget = (Map<String, Object>) mBudgets.get("totalBudget");
            if (totalBudget != null && totalBudget.get("amount") != null) {
                sb.append("- 本月总预算：已用 ").append(totalBudget.get("percent")).append("%（¥")
                        .append(totalBudget.get("spent")).append(" / ¥").append(totalBudget.get("amount")).append("）。\n");
            }
            sb.append("- 记账账户净总额：¥").append(accSummary.get("totalBalance")).append("。\n");

            if (!snaps.isEmpty()) {
                AssetSnapshot latest = snaps.get(0);
                double net = latest.getNetWorth();
                sb.append("- 最新快照（").append(latest.getSnapshotMonth()).append("）：净资产 ¥").append(String.format("%,.0f", net));
                if (latest.getMonthlyExpense() > 0) {
                    double runway = Math.max(0, net) / latest.getMonthlyExpense();
                    sb.append("，按月均支出 ¥").append(String.format("%,.0f", latest.getMonthlyExpense()))
                            .append(" 估算自由跑道约 ").append(String.format("%.1f", runway)).append(" 个月。\n");
                } else {
                    sb.append("。\n");
                }
            }
            double monthlySubs = subs.stream()
                    .mapToDouble(s -> "YEARLY".equals(s.getBillingCycle()) ? s.getAmount() / 12.0 : s.getAmount())
                    .sum();
            sb.append("- 生效中固定订阅 ").append(subs.size()).append(" 项，折合月均 ¥").append(String.format("%.0f", monthlySubs)).append("。");
            blocks.add(sb.toString().trim());
        }

        // 3. 证件 / 合同 / 保单到期
        if (containsAny(msg, "证件", "护照", "驾照", "身份证", "合同", "保单", "保险", "到期", "租房")) {
            List<PersonalDocument> docs = documentMapper.selectList(null);
            docs.sort(Comparator.comparing(PersonalDocument::getExpiryDate, Comparator.nullsLast(Comparator.naturalOrder())));
            StringBuilder sb = new StringBuilder("【证件 / 合同 / 保单档案】\n");
            if (docs.isEmpty()) {
                sb.append("- 暂未登记证件或保单档案，可在「财务与理财 → 证件合同保单」中添加。");
            } else {
                for (PersonalDocument d : docs.stream().limit(5).toList()) {
                    sb.append("- ").append(d.getTitle());
                    if (d.getExpiryDate() != null) {
                        long days = ChronoUnit.DAYS.between(today, d.getExpiryDate());
                        sb.append("：有效期至 ").append(d.getExpiryDate())
                                .append("（").append(days < 0 ? "已过期 " + Math.abs(days) + " 天" : "剩余 " + days + " 天").append("）");
                    }
                    sb.append("\n");
                }
            }
            blocks.add(sb.toString().trim());
        }

        // 4. 重要人脉 / 生日 / 联系
        if (containsAny(msg, "人脉", "生日", "妈妈", "爸爸", "家人", "朋友", "挚友", "联系", "礼物")) {
            List<ImportantPerson> people = personMapper.selectList(null);
            StringBuilder sb = new StringBuilder("【重要人脉与生日备忘】\n");
            if (people.isEmpty()) {
                sb.append("- 暂未添加重要人脉档案，可在「生活与热爱 → 重要人脉」中记录。");
            } else {
                for (ImportantPerson p : people.stream().limit(5).toList()) {
                    sb.append("- ").append(p.getName());
                    Long bDays = LifeArchiveService.daysUntilBirthday(p.getBirthday(), today);
                    if (bDays != null) {
                        sb.append(" · 生日 ").append(p.getBirthday()).append("（").append(bDays == 0 ? "今天" : bDays + "天后").append("）");
                    }
                    if (p.getLastContactDate() != null) {
                        long since = ChronoUnit.DAYS.between(p.getLastContactDate(), today);
                        sb.append(" · 上次联系 ").append(since).append(" 天前");
                    }
                    if (p.getGiftNotes() != null && !p.getGiftNotes().isBlank()) {
                        sb.append(" · 礼物灵感：").append(p.getGiftNotes());
                    }
                    sb.append("\n");
                }
            }
            blocks.add(sb.toString().trim());
        }

        // 5. 书影音与旅行
        if (containsAny(msg, "书", "电影", "剧", "播客", "旅行", "旅游", "出游", "京都", "大理")) {
            List<MediaItem> media = mediaMapper.selectList(null);
            List<TravelTrip> trips = tripMapper.selectList(null);
            StringBuilder sb = new StringBuilder("【书影音与旅行足迹】\n");
            long doingMedia = media.stream().filter(m -> "DOING".equals(m.getStatus())).count();
            long doneMedia = media.stream().filter(m -> "DONE".equals(m.getStatus())).count();
            sb.append("- 书影音馆共 ").append(media.size()).append(" 部（在看/在读 ").append(doingMedia).append("，已完结 ").append(doneMedia).append("）。\n");
            List<TravelTrip> planned = trips.stream().filter(t -> "PLANNED".equals(t.getStatus())).toList();
            if (!planned.isEmpty()) {
                sb.append("- 规划中的旅行：");
                for (TravelTrip t : planned) {
                    sb.append(t.getDestination()).append(t.getStartDate() != null ? "（" + t.getStartDate() + "出发）" : "").append(" ");
                }
            }
            blocks.add(sb.toString().trim());
        }

        // 6. 默认或全局概览 / 今日简报
        if (blocks.isEmpty() || containsAny(msg, "今天", "今日", "主线", "任务", "提醒", "待办", "总结", "概览", "简报")) {
            ButlerService.DailyBriefing b = butlerService.getDailyBriefing();
            StringBuilder sb = new StringBuilder("【今日全景简报】\n");
            sb.append("- 当前主线：").append(b.mainlineTitle()).append("（第 ").append(b.mainlineDays()).append(" 天 · 里程碑 ").append(b.milestonePercent()).append("%）\n");
            sb.append("- 今日聚焦：已完成 ").append(b.todayTasksDone()).append("/").append(b.todayTasksTotal()).append(" 项；待服药 ")
                    .append(b.pendingMedDosesToday()).append("/").append(b.totalMedDosesToday()).append(" 次；7 日内提醒 ").append(b.dueRemindersCount()).append(" 条。\n");
            if (!b.alerts().isEmpty()) {
                sb.append("- 当前管家预警（前 3 条）：\n");
                b.alerts().stream().limit(3).forEach(a -> sb.append("  · ").append(a.getTitle()).append("\n"));
            }
            blocks.add(sb.toString().trim());
        }

        return String.join("\n\n", blocks);
    }

    // ==================== OpenAI 兼容外部大模型调用 ====================

    private ChatResponse callExternalLlm(ButlerAiConfig cfg, String userMessage) throws Exception {
        String baseUrl = cfg.getApiBaseUrl().replaceAll("/+$", "");
        String endpoint = baseUrl.endsWith("/chat/completions") ? baseUrl : baseUrl + "/chat/completions";

        String contextSnapshot = buildCompactContextSnapshot(cfg.isShareFinanceData());
        String systemPrompt = """
                你是 AnchorOS 个人生活操作系统的温和、务实的私人管家。
                下面是用户当前系统的真实摘要数据（严格基于此回答，不要编造数据）：
                %s

                你必须只返回纯 JSON 对象（不要加 Markdown 代码块包裹），格式如下：
                {
                  "reply": "给用户的自然语言中文回复（简洁有条理）",
                  "actions": [
                    {
                      "type": "CREATE_REMINDER | CREATE_TASK | CREATE_THOUGHT | CREATE_MEDIA | CREATE_MEDICAL",
                      "label": "简短动作标签",
                      "summary": "一句清晰的草稿摘要供用户确认",
                      "targetDomain": "reminders | hub | mind | life | health",
                      "payload": { ...对应字段... }
                    }
                  ]
                }
                如果用户只是提问而不需要新建任何记录，actions 返回空数组 []。
                """.formatted(contextSnapshot);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", cfg.getModelName());
        body.put("temperature", 0.3);
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userMessage)
        ));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + cfg.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + resp.statusCode());
        }

        JsonNode root = objectMapper.readTree(resp.body());
        String content = root.path("choices").path(0).path("message").path("content").asText("").trim();
        // 清理可能的 ```json ... ``` 围栏
        if (content.startsWith("```")) {
            content = content.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
        }
        JsonNode parsed = objectMapper.readTree(content);
        String reply = parsed.path("reply").asText(content);
        List<DraftAction> actions = new ArrayList<>();
        if (parsed.has("actions") && parsed.get("actions").isArray()) {
            for (JsonNode n : parsed.get("actions")) {
                Map<String, Object> payloadMap = n.has("payload") && n.get("payload").isObject()
                        ? objectMapper.convertValue(n.get("payload"), new TypeReference<>() {})
                        : Map.of();
                actions.add(new DraftAction(
                        UUID.randomUUID().toString().substring(0, 8),
                        n.path("type").asText("CREATE_REMINDER"),
                        n.path("label").asText("建议动作"),
                        n.path("summary").asText(""),
                        n.path("targetDomain").asText("hub"),
                        payloadMap
                ));
            }
        }
        return new ChatResponse("AI:" + cfg.getModelName(), reply, actions);
    }

    private String buildCompactContextSnapshot(boolean includeFinance) {
        LocalDate today = LocalDate.now();
        ButlerService.DailyBriefing b = butlerService.getDailyBriefing();
        StringBuilder sb = new StringBuilder();
        sb.append("今天日期: ").append(today).append("\n");
        sb.append("当前唯一主线: ").append(b.mainlineTitle()).append(" (第").append(b.mainlineDays()).append("天, 里程碑").append(b.milestonePercent()).append("%)\n");
        sb.append("今日任务: ").append(b.todayTasksDone()).append("/").append(b.todayTasksTotal()).append("\n");
        sb.append("在服药: ").append(b.activeMedicationsCount()).append("种, 今日待服 ").append(b.pendingMedDosesToday()).append("/").append(b.totalMedDosesToday()).append("\n");

        List<PersonalReminder> rems = reminderMapper.selectList(
                new LambdaQueryWrapper<PersonalReminder>().eq(PersonalReminder::getStatus, "PENDING").last("LIMIT 6")
        );
        if (!rems.isEmpty()) {
            sb.append("待办提醒: ");
            rems.forEach(r -> sb.append(r.getTitle()).append("(").append(r.getRemindDate()).append("); "));
            sb.append("\n");
        }

        List<PersonalDocument> docs = documentMapper.selectList(null);
        if (!docs.isEmpty()) {
            sb.append("重要证件合同: ");
            docs.stream().limit(5).forEach(d -> sb.append(d.getTitle()).append("(到期:").append(d.getExpiryDate()).append("); "));
            sb.append("\n");
        }

        List<ImportantPerson> people = personMapper.selectList(null);
        if (!people.isEmpty()) {
            sb.append("重要人脉: ");
            people.stream().limit(5).forEach(p -> sb.append(p.getName()).append("(生日:").append(p.getBirthday()).append("); "));
            sb.append("\n");
        }

        if (includeFinance) {
            List<AssetSnapshot> snaps = snapshotMapper.selectList(
                    new LambdaQueryWrapper<AssetSnapshot>().orderByDesc(AssetSnapshot::getSnapshotMonth).last("LIMIT 1")
            );
            if (!snaps.isEmpty()) {
                sb.append("最新净资产: ¥").append(String.format("%.0f", snaps.get(0).getNetWorth())).append("\n");
            }
        } else {
            sb.append("财务数据: [用户已开启隐私保护，未上传财务明细]\n");
        }
        return sb.toString();
    }

    // ==================== 辅助解析工具 ====================

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private LocalDate extractRelativeDate(String text, LocalDate today) {
        Matcher iso = ISO_DATE_PATTERN.matcher(text);
        if (iso.find()) {
            try { return LocalDate.parse(iso.group(1)); } catch (Exception ignored) {}
        }
        if (text.contains("大后天")) return today.plusDays(3);
        if (text.contains("后天")) return today.plusDays(2);
        if (text.contains("明天") || text.contains("明早")) return today.plusDays(1);
        if (text.contains("下周")) return today.plusDays(7);
        return today;
    }

    private String extractTime(String text) {
        Matcher m1 = TIME_COLON_PATTERN.matcher(text);
        if (m1.find()) {
            int h = Math.min(23, Integer.parseInt(m1.group(1)));
            int min = Math.min(59, Integer.parseInt(m1.group(2)));
            return String.format("%02d:%02d", h, min);
        }
        Matcher m2 = TIME_CN_PATTERN.matcher(text);
        if (m2.find()) {
            String period = m2.group(1);
            int h = Integer.parseInt(m2.group(2));
            if (("下午".equals(period) || "晚上".equals(period)) && h < 12) {
                h += 12;
            }
            int min = 0;
            if ("半".equals(m2.group(3))) {
                min = 30;
            } else if (m2.group(4) != null) {
                min = Math.min(59, Integer.parseInt(m2.group(4)));
            }
            return String.format("%02d:%02d", Math.min(23, h), min);
        }
        return null;
    }

    private String cleanReminderTitle(String seg) {
        String s = seg
                .replaceAll("\\d{4}-\\d{2}-\\d{2}", "")
                .replaceAll("(?:今天|明天|明早|后天|大后天|下周|每天|每日|每周|每月)", "")
                .replaceAll("(?:上午|早上|中午|下午|晚上)?\\s*\\d{1,2}[:：]\\d{2}", "")
                .replaceAll("(?:上午|早上|中午|下午|晚上)?\\s*\\d{1,2}\\s*点(?:半|\\d{1,2}分?)?", "")
                .replaceAll("^(?:请|帮我)?(?:设个|加个|记个)?(?:提醒我|提醒|备忘[：:]?|记得|别忘了)[：:\\s]*", "")
                .replaceAll("(?:提醒我|提醒)$", "")
                .trim();
        return s.isEmpty() ? seg.trim() : s;
    }

    private String stageLabel(String s) {
        if (s == null) return "跟进中";
        return switch (s) {
            case "INITIAL" -> "初诊排查";
            case "TREATMENT" -> "治疗用药中";
            case "FOLLOW_UP" -> "复查随访中";
            case "RECOVERED" -> "已康复结案";
            default -> s;
        };
    }

    private String mediaTypeLabel(String t) {
        return switch (t) {
            case "MOVIE" -> "电影";
            case "SERIES" -> "剧集";
            case "PODCAST" -> "播客";
            default -> "读书";
        };
    }

    private String statusLabel(String s) {
        return switch (s) {
            case "DOING" -> "在看/在读";
            case "DONE" -> "已完结";
            default -> "想看/想读";
        };
    }

    private String str(Object obj, String fallback) {
        if (obj == null) return fallback;
        String s = String.valueOf(obj).trim();
        return s.isEmpty() ? fallback : s;
    }

    private LocalDate parseDate(Object obj) {
        if (obj == null) return null;
        String s = String.valueOf(obj).trim();
        if (s.isEmpty()) return null;
        try { return LocalDate.parse(s); } catch (Exception e) { return null; }
    }
}
