package com.anchoros.health;

import com.anchoros.butler.ButlerAlert;
import com.anchoros.butler.ButlerService;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-medstock;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class MedicationStockApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ButlerService butlerService;

    @BeforeEach
    void clean() {
        for (String t : List.of("butler_alerts", "medication_stock_logs", "medication_logs", "medication_plans")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    @Test
    void stockDeductionRollbackNonNegativeAndCalendarEvent() throws Exception {
        LocalDate today = LocalDate.now();
        MvcResult createRes = mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "drugName":"阿莫西林",
                                  "remindTimes":"08:00,13:00,20:00",
                                  "stockQuantity":10,
                                  "stockUnit":"片",
                                  "dosePerIntake":1,
                                  "refillThresholdDays":7
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long planId = objectMapper.readTree(createRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("id").asLong();

        // 10 / (3 * 1) = 3 days left, runOutDate = today + 3
        mockMvc.perform(get("/api/health/medications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].daysLeft").value(3))
                .andExpect(jsonPath("$.data[0].runOutDate").value(today.plusDays(3).toString()))
                .andExpect(jsonPath("$.data[0].stockStatus").value("LOW"));

        // Calendar MED_RUNOUT event
        mockMvc.perform(get("/api/calendar/events")
                        .param("from", today.toString())
                        .param("to", today.plusDays(10).toString())
                        .param("types", "MED_RUNOUT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].date").value(today.plusDays(3).toString()));

        // Toggle dose -> stock becomes 9
        mockMvc.perform(post("/api/health/medications/" + planId + "/toggle-dose").param("slot", "08:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taken").value(true));

        MvcResult listAfterTake = mockMvc.perform(get("/api/health/medications")).andReturn();
        assertThat(new BigDecimal(objectMapper.readTree(listAfterTake.getResponse().getContentAsString())
                .path("data").get(0).path("stockQuantity").asText())).isEqualByComparingTo("9");

        // Un-toggle dose -> stock returns to 10
        mockMvc.perform(post("/api/health/medications/" + planId + "/toggle-dose").param("slot", "08:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.taken").value(false));

        MvcResult listAfterUndo = mockMvc.perform(get("/api/health/medications")).andReturn();
        assertThat(new BigDecimal(objectMapper.readTree(listAfterUndo.getResponse().getContentAsString())
                .path("data").get(0).path("stockQuantity").asText())).isEqualByComparingTo("10");

        // Adjust to 0 and toggle dose -> remains 0 (no negative)
        mockMvc.perform(post("/api/health/medications/" + planId + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeType\":\"ADJUST\",\"quantity\":0,\"note\":\"清零\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockStatus").value("EMPTY"));

        mockMvc.perform(post("/api/health/medications/" + planId + "/toggle-dose").param("slot", "08:00"))
                .andExpect(status().isOk());

        MvcResult listAtZero = mockMvc.perform(get("/api/health/medications")).andReturn();
        assertThat(new BigDecimal(objectMapper.readTree(listAtZero.getResponse().getContentAsString())
                .path("data").get(0).path("stockQuantity").asText())).isEqualByComparingTo("0");
    }

    @Test
    void refillExpiryAndUnmanagedRulesInButlerPatrol() throws Exception {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        // Plan 1: managed, low stock & expired
        MvcResult r1 = mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "drugName":"维生素D",
                                  "remindTimes":"09:00",
                                  "stockQuantity":2,
                                  "stockUnit":"粒",
                                  "dosePerIntake":1,
                                  "refillThresholdDays":5,
                                  "expiryDate":"%s"
                                }
                                """.formatted(yesterday)))
                .andExpect(status().isOk())
                .andReturn();
        long p1 = objectMapper.readTree(r1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Plan 2: unmanaged (no stockQuantity)
        mockMvc.perform(post("/api/health/medications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drugName\":\"鱼油\",\"remindTimes\":\"20:00\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/health/medications"))
                .andExpect(jsonPath("$.data[?(@.id==" + p1 + ")].expiryStatus").value("EXPIRED"));

        butlerService.runRulePatrol();
        List<ButlerAlert> alerts = butlerService.runRulePatrol();
        long refillCount = alerts.stream().filter(a -> a.getAlertKey().startsWith("MED_REFILL_" + p1 + "_")).count();
        long expiredCount = alerts.stream().filter(a -> a.getAlertKey().startsWith("MED_EXPIRED_" + p1 + "_")).count();
        assertThat(refillCount).isEqualTo(1);
        assertThat(expiredCount).isEqualTo(1);
        assertThat(alerts.stream().noneMatch(a -> a.getTitle().contains("鱼油"))).isTrue();

        // Purchase restock -> resets lastRefillAlertDate
        mockMvc.perform(post("/api/health/medications/" + p1 + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"changeType\":\"PURCHASE\",\"quantity\":30,\"note\":\"买了一瓶\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockStatus").value("OK"));

        mockMvc.perform(get("/api/health/medications/" + p1 + "/stock-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }
}
