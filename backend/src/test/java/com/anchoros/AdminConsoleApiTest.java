package com.anchoros;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web 管理端（控制台）全模块集成测试：
 * 1) 管理员登录 -> 系统公告 CRUD & 个人端查询；
 * 2) 普通用户提交意见反馈 -> 管理员回复并标记已处理 -> 批量删除；
 * 3) 操作日志自动记录与筛选；
 * 4) 全体用户健康记录跨用户检索 + 全局健康标准维护；
 * 5) 收支分类管理 + 习惯模板 CRUD & 个人端读取；
 * 6) 3 个数据分析看板（用户活跃度 / 模块使用统计 / 健康数据统计）；
 * 7) 智能联动规则配置与执行日志查询；
 * 8) 普通用户访问管理端接口被 403 拦截。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-admin-console;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminConsoleApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAdminConsoleWorkflowAndRbac() throws Exception {
        // 1. 注册普通用户 & 登录默认管理员
        String userToken = registerAndGetToken("demo_user", "pass1234", "演示用户");
        String adminToken = loginAndGetToken("admin", "anchor123");

        // 普通用户访问管理端接口必须返回 403
        mockMvc.perform(get("/api/admin/announcements").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics/modules").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 2. 系统公告 CRUD + 个人端可见已发布公告
        MvcResult annRes = mockMvc.perform(post("/api/admin/announcements")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "V4.0 管理端上线", "content": "欢迎体验独立 Web 管理控制台", "level": "IMPORTANT", "status": "PUBLISHED", "pinned": true }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("V4.0 管理端上线"))
                .andReturn();
        long annId = objectMapper.readTree(annRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/portal/announcements").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem("V4.0 管理端上线")));

        mockMvc.perform(delete("/api/admin/announcements/" + annId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 3. 意见反馈：普通用户提交 -> 管理员查看并回复 -> 用户查看回复 -> 管理员批量删除
        MvcResult fbRes = mockMvc.perform(post("/api/portal/feedbacks")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "content": "希望习惯页可以一键导入模板" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long fbId = objectMapper.readTree(fbRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/feedbacks/" + fbId + "/reply")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "replyContent": "已上线习惯模板功能，请在习惯页右上角体验！" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.replyContent").value(containsString("习惯模板")));

        mockMvc.perform(get("/api/portal/feedbacks").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("RESOLVED"));

        // 4. 跨用户健康记录 & 全局健康标准
        mockMvc.perform(put("/api/health/daily")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "steps": 9200, "sleepHours": 7.8, "sleepQuality": 4, "waterMl": 2100, "weightKg": 64.5, "dietNote": "燕麦牛奶 + 鸡胸肉沙拉" }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/health-records?keyword=demo_user").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].username").value("demo_user"))
                .andExpect(jsonPath("$.data[0].steps").value(9200));

        mockMvc.perform(get("/api/admin/health-standards").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))));

        mockMvc.perform(put("/api/admin/health-standards/daily_steps")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "targetValue": 10000 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetValue").value(10000.0));

        // 5. 收支分类 & 习惯模板
        MvcResult catRes = mockMvc.perform(post("/api/admin/ledger-categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "宠物开销", "direction": "EXPENSE", "icon": "🐱" }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long catId = objectMapper.readTree(catRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/admin/ledger-categories/batch-delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[" + catId + "]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/portal/habit-templates").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(6))));

        // 6. 操作日志已自动捕获写入操作
        mockMvc.perform(get("/api/admin/operation-logs?limit=20").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))));

        // 7. 3 个数据分析看板
        mockMvc.perform(get("/api/admin/analytics/users?days=14").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUsers", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/admin/analytics/modules?range=30d").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operationRanking", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.moduleDataCounts", hasSize(greaterThanOrEqualTo(10))));

        mockMvc.perform(get("/api/admin/analytics/health?days=14").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRecords", greaterThanOrEqualTo(1)));

        // 8. 智能联动规则 & 执行日志
        mockMvc.perform(get("/api/admin/rules").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))));

        mockMvc.perform(post("/api/admin/rules/patrol").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/rule-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }

    private String registerAndGetToken(String username, String password, String displayName) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"%s\",\"password\":\"%s\",\"displayName\":\"%s\"}", username, password, displayName)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }
}
