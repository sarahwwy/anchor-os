package com.anchoros.common;

import com.anchoros.inbox.InboxService;
import com.anchoros.inbox.ThoughtCategory;
import com.anchoros.inbox.ThoughtRepository;
import com.anchoros.mainline.FocusTaskRepository;
import com.anchoros.mainline.MainlineGoalRepository;
import com.anchoros.mainline.MainlineService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 首次启动且数据库为空时，写入少量温和的引导示例数据，方便开箱体验。
 */
@Component
@Profile("!test")
public class DataInitializer implements CommandLineRunner {

    private final MainlineGoalRepository goalRepository;
    private final FocusTaskRepository taskRepository;
    private final ThoughtRepository thoughtRepository;
    private final MainlineService mainlineService;
    private final InboxService inboxService;

    public DataInitializer(
            MainlineGoalRepository goalRepository,
            FocusTaskRepository taskRepository,
            ThoughtRepository thoughtRepository,
            MainlineService mainlineService,
            InboxService inboxService
    ) {
        this.goalRepository = goalRepository;
        this.taskRepository = taskRepository;
        this.thoughtRepository = thoughtRepository;
        this.mainlineService = mainlineService;
        this.inboxService = inboxService;
    }

    @Override
    public void run(String... args) {
        if (goalRepository.count() == 0) {
            mainlineService.getOrCreateActiveGoal();
        }
        if (taskRepository.count() == 0) {
            LocalDate today = LocalDate.now();
            mainlineService.createTask(
                    "整理简历里最拿手的 1 个 Java 核心项目（用量化结果改写 3 条）",
                    "不要一次改完所有内容，先搞定最核心的一段。",
                    today,
                    null
            );
            mainlineService.createTask(
                    "筛选 5 个匹配的 Java 后端岗位并完成投递",
                    "只看核心要求匹配的，不盲目海投。",
                    today,
                    null
            );
        }
        if (thoughtRepository.count() == 0) {
            inboxService.createThought(
                    "想顺便做副业或学个全新技术栈？先停在停车场，等主线拿到面试后再看。",
                    ThoughtCategory.IDEA
            );
            inboxService.createThought(
                    "给 AnchorOS V2 预留一个“求职投递看板”模块，用来追踪投递和面试复盘。",
                    ThoughtCategory.WORK
            );
        }
    }
}
