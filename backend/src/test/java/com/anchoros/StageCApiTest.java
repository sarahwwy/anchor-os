package com.anchoros;

import com.fasterxml.jackson.databind.JsonNode;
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
 * 阶段 C 集成测试（强认证模式 anchoros.auth.required=true）：
 * 1) 未登录访问业务接口返回 401，公开认证模式接口可访问；
 * 2) 注册普通用户 A / B 与登录签发 JWT；
 * 3) 用户 A 与用户 B 的并行目标、日常健康、物品/日记、专注记录、个人提醒严格数据隔离；
 * 4) 角色权限：普通用户访问 /api/admin/users 返回 403；默认管理员 admin 登录返回 200 并支持创建/禁用用户；
 * 5) 修改密码后旧密码失效、新密码可登录。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-stage-c;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "anchoros.auth.required=true"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageCApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedBlockedWhenAuthRequiredAndModePublic() throws Exception {
        mockMvc.perform(get("/api/auth/mode"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authRequired").value(true))
                .andExpect(jsonPath("$.data.authenticated").value(false));

        mockMvc.perform(get("/api/goals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void multiUserIsolationAndAdminRbacAndPasswordChange() throws Exception {
        // 1. 注册用户 Alice 与 Bob
        String tokenAlice = registerAndGetToken("alice_c", "pass1234", "爱丽丝");
        String tokenBob = registerAndGetToken("bob_c", "pass5678", "鲍勃");

        // 2. 获取 /api/auth/me
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenAlice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("alice_c"))
                .andExpect(jsonPath("$.data.role").value("USER"));

        // 3. Alice 创建目标、日常健康打卡、日记、专注记录、提醒
        MvcResult goalRes = mockMvc.perform(post("/api/goals")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Alice 专属目标", "category": "学习" }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long aliceGoalId = objectMapper.readTree(goalRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/health/daily")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "steps": 12000, "waterMl": 2400 }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/life/diaries")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Alice 的秘密日记", "content": "仅 Alice 可见" }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/mainline/focus-sessions")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "taskLabel": "Alice 专注", "category": "学习", "plannedMinutes": 25, "actualMinutes": 25 }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reminders")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Alice 私有提醒", "category": "LIFE" }
                                """))
                .andExpect(status().isOk());

        // 4. Bob 查询上述模块，均应看不到 Alice 的任何数据，且无法修改/删除 Alice 的目标
        mockMvc.perform(get("/api/goals").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(delete("/api/goals/" + aliceGoalId).header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/health/daily?days=7").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.logs", hasSize(0)))
                .andExpect(jsonPath("$.data.standards", hasSize(4)));

        mockMvc.perform(get("/api/life/diaries").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/api/mainline/focus-sessions?range=week").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalMinutes").value(0));

        mockMvc.perform(get("/api/reminders").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // 5. 普通用户 Alice 访问管理员接口 -> 403 Forbidden
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenAlice))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 6. 默认管理员 admin 登录 -> 访问 /api/admin/users 返回 200，并能停用 Bob
        String tokenAdmin = loginAndGetToken("admin", "anchor123");
        MvcResult usersRes = mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(3))))
                .andReturn();

        long bobId = -1L;
        for (JsonNode u : objectMapper.readTree(usersRes.getResponse().getContentAsString()).path("data")) {
            if ("bob_c".equals(u.path("username").asText())) {
                bobId = u.path("id").asLong();
            }
        }

        // 停用 Bob 后，Bob 的已有 token 立刻失效 (401)
        mockMvc.perform(patch("/api/admin/users/" + bobId)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "enabled": false }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(get("/api/goals").header("Authorization", "Bearer " + tokenBob))
                .andExpect(status().isUnauthorized());

        // 7. Alice 修改密码 -> 旧密码失败，新密码登录成功
        mockMvc.perform(put("/api/auth/password")
                        .header("Authorization", "Bearer " + tokenAlice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "oldPassword": "pass1234", "newPassword": "newpass999" }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "username": "alice_c", "password": "pass1234" }
                                """))
                .andExpect(status().isBadRequest());

        loginAndGetToken("alice_c", "newpass999");
    }

    private String registerAndGetToken(String username, String password, String displayName) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"username\":\"%s\",\"password\":\"%s\",\"displayName\":\"%s\"}",
                                username, password, displayName)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"%s\",\"password\":\"%s\"}", username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }
}
