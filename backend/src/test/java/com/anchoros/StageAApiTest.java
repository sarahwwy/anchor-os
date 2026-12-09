package com.anchoros;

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

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-stage-a;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class StageAApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testFocusSessionsAndTimeDistributionStats() throws Exception {
        // Create 2 focus sessions across categories
        MvcResult r1 = mockMvc.perform(post("/api/mainline/focus-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskLabel": "写后端接口",
                                  "category": "工作",
                                  "plannedMinutes": 25,
                                  "actualMinutes": 25,
                                  "completed": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.taskLabel").value("写后端接口"))
                .andReturn();
        long s1Id = objectMapper.readTree(r1.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/mainline/focus-sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskLabel": "刷系统设计",
                                  "category": "学习",
                                  "plannedMinutes": 40,
                                  "actualMinutes": 40,
                                  "completed": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mainline/focus-sessions").param("range", "week"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalMinutes").value(65))
                .andExpect(jsonPath("$.data.completedCount").value(2))
                .andExpect(jsonPath("$.data.completionRate").value(100))
                .andExpect(jsonPath("$.data.categoryStats", hasSize(2)))
                .andExpect(jsonPath("$.data.labelStats[0].label").value("刷系统设计"));

        mockMvc.perform(delete("/api/mainline/focus-sessions/" + s1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void testHabitStreaksComputation() throws Exception {
        MvcResult createRes = mockMvc.perform(post("/api/life/habits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "早起喝水", "tag": "健康", "checkToday": false }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long habitId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        LocalDate today = LocalDate.now();
        // Check in 3 consecutive days ending today + an isolated day 6 days ago
        for (int offset : new int[]{0, 1, 2, 6}) {
            mockMvc.perform(post("/api/life/habits/" + habitId + "/toggle")
                            .param("date", today.minusDays(offset).toString()))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/life/habits").param("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.habits[?(@.id==" + habitId + ")].currentStreak", contains(3)))
                .andExpect(jsonPath("$.data.habits[?(@.id==" + habitId + ")].longestStreak", contains(3)))
                .andExpect(jsonPath("$.data.habits[?(@.id==" + habitId + ")].totalCheckins", contains(4)));
    }

    @Test
    void testLedgerCategoryCrudAndDeleteGuard() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/ledger/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "宠物开销", "direction": "EXPENSE", "icon": "🐱" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("宠物开销"))
                .andReturn();
        long catId = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(put("/api/ledger/categories/" + catId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "猫咪开销", "icon": "🐈", "active": true }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("猫咪开销"));

        // Deleting unused custom category succeeds
        mockMvc.perform(delete("/api/ledger/categories/" + catId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // Deleting a builtin category is rejected with 409
        MvcResult catsRes = mockMvc.perform(get("/api/ledger/categories"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode cats = objectMapper.readTree(catsRes.getResponse().getContentAsString()).path("data");
        long builtinId = cats.get(0).path("id").asLong();
        mockMvc.perform(delete("/api/ledger/categories/" + builtinId))
                .andExpect(status().isConflict());
    }

    @Test
    void testButlerRuleConfigsAndLogs() throws Exception {
        mockMvc.perform(get("/api/butler/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(14))))
                .andExpect(jsonPath("$.data[?(@.ruleKey=='NO_WORKOUT')].daysWindow", contains(4)));

        // Update threshold & disable a rule
        mockMvc.perform(put("/api/butler/rules/NO_WORKOUT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "enabled": false, "daysWindow": 7 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.daysWindow").value(7));

        // Run patrol and verify execution log is written
        mockMvc.perform(post("/api/butler/patrol"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/butler/rule-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].triggerSource").value("MANUAL"))
                .andExpect(jsonPath("$.data[0].rulesChecked").value(13));
    }
}
