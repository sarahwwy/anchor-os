package com.anchoros.butler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-butler-p3;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class ButlerPhase3ApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clean() {
        for (String t : List.of("health_indicators", "indicator_definitions", "medication_stock_logs",
                "medication_plans", "ledger_entries", "ledger_accounts", "ledger_categories")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    @Test
    void backupContainsAllPhase3Tables() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/export/backup"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString(StandardCharsets.UTF_8));
        for (String key : List.of("ledgerAccounts", "ledgerCategories", "ledgerEntries", "ledgerBudgets",
                "ledgerImportRules", "medicationStockLogs", "indicatorDefinitions", "healthIndicators")) {
            assertThat(root.has(key)).as("backup contains " + key).isTrue();
        }
    }

    @Test
    void butlerChatLedgerDraftExecutionAndPhase3Queries() throws Exception {
        // Seed account, medication with stock, and 3 LDL_C indicators
        mockMvc.perform(post("/api/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"微信零钱\",\"accountType\":\"EWALLET\",\"initialBalance\":500}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drugName\":\"阿莫西林\",\"remindTimes\":\"08:00,20:00\",\"stockQuantity\":10,\"stockUnit\":\"片\",\"dosePerIntake\":1}"))
                .andExpect(status().isOk());

        for (String[] pt : List.of(
                new String[]{"2026-08-01", "2.80"},
                new String[]{"2026-10-01", "3.20"},
                new String[]{"2026-12-01", "3.80"}
        )) {
            mockMvc.perform(post("/api/health/indicators/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"measureDate":"%s","source":"CHECKUP","items":[{"code":"LDL_C","value":%s}]}
                                    """.formatted(pt[0], pt[1])))
                    .andExpect(status().isOk());
        }

        // 1. Ledger draft from natural language & execute
        MvcResult chatRes = mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"午饭花了32块，微信付的\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actions[0].type").value("CREATE_LEDGER_ENTRY"))
                .andReturn();
        JsonNode action = objectMapper.readTree(chatRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("actions").get(0);

        mockMvc.perform(post("/api/butler/ai/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("type", "CREATE_LEDGER_ENTRY", "payload", action.path("payload")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executed").value(true));

        mockMvc.perform(get("/api/ledger/entries"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].source").value("BUTLER"));

        // 2. Query monthly expense & balance
        MvcResult finChat = mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"本月支出和账户余额是多少？\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String finReply = objectMapper.readTree(finChat.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("reply").asText();
        assertThat(finReply).contains("32.00").contains("468.00");

        // 3. Query LDL_C trend
        MvcResult indChat = mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"我的低密度脂蛋白最近怎么样？\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String indReply = objectMapper.readTree(indChat.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("reply").asText();
        assertThat(indReply).contains("低密度脂蛋白").contains("上升").contains("3.800");

        // 4. Query medication remaining days
        MvcResult medChat = mockMvc.perform(post("/api/butler/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"阿莫西林还能吃几天？\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String medReply = objectMapper.readTree(medChat.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("reply").asText();
        assertThat(medReply).contains("阿莫西林").contains("剩余可用 5 天");
    }
}
