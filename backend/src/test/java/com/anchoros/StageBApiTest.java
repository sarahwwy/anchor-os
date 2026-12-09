package com.anchoros;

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

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-stage-b;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class StageBApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testDailyHealthLogsAndStandards() throws Exception {
        String today = LocalDate.now().toString();
        mockMvc.perform(put("/api/health/daily")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "logDate": "%s",
                                  "steps": 8500,
                                  "sleepHours": 7.4,
                                  "sleepQuality": 4,
                                  "waterMl": 1800,
                                  "weightKg": 64.5,
                                  "dietNote": "燕麦牛奶+鸡胸沙拉"
                                }
                                """.formatted(today)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.steps").value(8500));

        mockMvc.perform(put("/api/health/daily/standards/daily_steps")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetValue\": 10000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetValue").value(10000.0));

        mockMvc.perform(get("/api/health/daily").param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayLog.steps").value(8500))
                .andExpect(jsonPath("$.data.avgSteps").value(8500))
                .andExpect(jsonPath("$.data.latestWeight").value(64.5))
                .andExpect(jsonPath("$.data.standards", hasSize(4)));
    }

    @Test
    void testParallelPersonalGoalsAndSubtasks() throws Exception {
        MvcResult gRes = mockMvc.perform(post("/api/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "通过 PMP 认证",
                                  "description": "系统掌握项目管理知识体系",
                                  "category": "考证学习",
                                  "deadline": "2026-10-26"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long goalId = objectMapper.readTree(gRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult t1Res = mockMvc.perform(post("/api/goals/" + goalId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"购买教材与题库\", \"status\": \"DONE\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long t1Id = objectMapper.readTree(t1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/goals/" + goalId + "/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"刷完1000道模拟题\", \"status\": \"DOING\"}"))
                .andExpect(status().isOk());

        // 1 of 2 done => 50% progress
        mockMvc.perform(get("/api/goals").param("status", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id==" + goalId + ")].progressPercent", contains(50)))
                .andExpect(jsonPath("$.data[?(@.id==" + goalId + ")].tasks", hasSize(1)));

        mockMvc.perform(patch("/api/goals/tasks/" + t1Id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"TODO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/goals").param("status", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id==" + goalId + ")].progressPercent", contains(0)));
    }

    @Test
    void testItemsLoansAndDiaryFlow() throws Exception {
        // 1. Create item
        MvcResult itemRes = mockMvc.perform(post("/api/life/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sony WH-1000XM5 耳机",
                                  "category": "数码",
                                  "quantity": 1,
                                  "location": "书房-抽屉"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Lend item -> auto marks item LENT
        MvcResult loanRes = mockMvc.perform(post("/api/life/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemId": %d,
                                  "direction": "LEND",
                                  "counterparty": "刘明",
                                  "notes": "出差借用一周"
                                }
                                """.formatted(itemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemName").value("Sony WH-1000XM5 耳机"))
                .andExpect(jsonPath("$.data.status").value("OUT"))
                .andReturn();
        long loanId = objectMapper.readTree(loanRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/life/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id==" + itemId + ")].status", contains("LENT")));

        // 3. Mark returned -> restores item status IN_USE
        mockMvc.perform(post("/api/life/loans/" + loanId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"));

        mockMvc.perform(get("/api/life/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id==" + itemId + ")].status", contains("IN_USE")));

        // 4. Create diary entry
        mockMvc.perform(post("/api/life/diaries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "入冬第一天",
                                  "content": "中午和同事去吃了火锅，下午效率很高。",
                                  "mood": "开心",
                                  "weather": "晴"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("入冬第一天"));

        mockMvc.perform(get("/api/life/diaries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }
}
