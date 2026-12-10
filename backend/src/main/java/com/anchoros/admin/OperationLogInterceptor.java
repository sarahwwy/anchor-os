package com.anchoros.admin;

import com.anchoros.auth.AuthUser;
import com.anchoros.auth.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.Set;

/**
 * 自动记录写操作（POST/PUT/PATCH/DELETE）到 operation_logs 表，
 * 用于管理端「操作日志」查询与「模块使用统计」图表分析。
 */
@Component
public class OperationLogInterceptor implements HandlerInterceptor {

    private static final Set<String> TRACKED_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final OperationLogMapper logMapper;

    public OperationLogInterceptor(OperationLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex
    ) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if (method == null || !TRACKED_METHODS.contains(method.toUpperCase())) return;
        if (path == null || !path.startsWith("/api/")) return;

        try {
            AuthUser user = UserContext.get();
            long userId = user != null ? user.id() : UserContext.DEFAULT_USER_ID;
            String username = user != null ? user.username() : "local_user";
            String module = resolveModule(path);
            String action = resolveAction(method, path);

            OperationLog log = new OperationLog();
            log.setUserId(userId);
            log.setUsername(username);
            log.setModule(module);
            log.setAction(action);
            log.setMethod(method.toUpperCase());
            log.setPath(path.length() > 200 ? path.substring(0, 200) : path);
            log.setStatusCode(response.getStatus());
            log.setDetail(ex != null ? ("异常: " + ex.getMessage()) : (method.toUpperCase() + " " + path));
            log.setCreatedAt(Instant.now());
            logMapper.insert(log);
        } catch (Exception ignored) {
            // 日志写入失败不应影响主业务请求
        }
    }

    static String resolveModule(String path) {
        if (path.startsWith("/api/admin/users") || path.startsWith("/api/auth/")) return "账号管理";
        if (path.startsWith("/api/admin/announcements") || path.startsWith("/api/portal/announcements")) return "系统公告";
        if (path.startsWith("/api/admin/feedbacks") || path.startsWith("/api/portal/feedbacks")) return "意见反馈";
        if (path.startsWith("/api/admin/habit-templates") || path.startsWith("/api/portal/habit-templates")) return "习惯模板";
        if (path.startsWith("/api/admin/health") || path.startsWith("/api/health")) return "健康记录";
        if (path.startsWith("/api/admin/ledger") || path.startsWith("/api/ledger")) return "收支记录";
        if (path.startsWith("/api/admin/rules") || path.startsWith("/api/butler")) return "联动规则";
        if (path.startsWith("/api/life/habits")) return "习惯打卡";
        if (path.startsWith("/api/life/diaries")) return "日记";
        if (path.startsWith("/api/life/items")) return "物品清单";
        if (path.startsWith("/api/life/loans")) return "借还记录";
        if (path.startsWith("/api/goals")) return "目标管理";
        if (path.startsWith("/api/mainline/focus-sessions")) return "番茄钟";
        if (path.startsWith("/api/mainline")) return "待办事项";
        if (path.startsWith("/api/reminders")) return "备忘录";
        if (path.startsWith("/api/calendar")) return "日程管理";
        return "其他模块";
    }

    private static String resolveAction(String method, String path) {
        String verb = switch (method.toUpperCase()) {
            case "POST" -> "新增/提交";
            case "PUT" -> "更新/保存";
            case "PATCH" -> "状态变更";
            case "DELETE" -> "删除";
            default -> method;
        };
        if (path.contains("/reply")) return "回复反馈";
        if (path.contains("/patrol")) return "执行规则巡检";
        if (path.contains("/toggle")) return "切换打卡/状态";
        if (path.contains("/return")) return "标记已归还";
        if (path.contains("/login")) return "用户登录";
        if (path.contains("/register")) return "用户注册";
        if (path.contains("/password")) return "修改密码";
        if (path.contains("/batch-delete")) return "批量删除";
        return verb;
    }
}
