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
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-indicators;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class HealthIndicatorApiTest {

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
        for (String t : List.of("butler_alerts", "health_indicators", "indicator_definitions", "medical_records")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    @Test
    void definitionsTrendOverwriteCompareAndUnlinkOnDelete() throws Exception {
        mockMvc.perform(get("/api/health/indicators/definitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(24));

        // Create medical record
        jdbc.update("INSERT INTO medical_records (visit_date, record_type, disease_name, hospital, created_at, updated_at)"
                + " VALUES ('2026-10-01', 'CHECKUP', '年度体检', '市一医院', NOW(), NOW())");
        Long recId = jdbc.queryForObject("SELECT id FROM medical_records LIMIT 1", Long.class);

        // Save 3 dates of LDL_C + WEIGHT (no ref range)
        mockMvc.perform(post("/api/health/indicators/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measureDate":"2026-06-01",
                                  "source":"CHECKUP",
                                  "items":[{"code":"LDL_C","value":3.10},{"code":"WEIGHT","value":68.5}]
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/health/indicators/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measureDate":"2026-09-01",
                                  "source":"CHECKUP",
                                  "items":[{"code":"LDL_C","value":3.80}]
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/health/indicators/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measureDate":"2026-10-01",
                                  "recordId":%d,
                                  "source":"MEDICAL_RECORD",
                                  "items":[{"code":"LDL_C","value":4.10}]
                                }
                                """.formatted(recId)))
                .andExpect(status().isOk());

        // Duplicate save on 2026-10-01 overwrites 4.10 -> 3.95
        mockMvc.perform(post("/api/health/indicators/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measureDate":"2026-10-01",
                                  "recordId":%d,
                                  "source":"MEDICAL_RECORD",
                                  "items":[{"code":"LDL_C","value":3.95}]
                                }
                                """.formatted(recId)))
                .andExpect(status().isOk());

        // Trend has 3 points, last is HIGH
        mockMvc.perform(get("/api/health/indicators/trend").param("codes", "LDL_C").param("range", "all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].points.length()").value(3))
                .andExpect(jsonPath("$.data[0].points[2].value").value(3.95))
                .andExpect(jsonPath("$.data[0].points[2].abnormalStatus").value("HIGH"));

        // WEIGHT has UNKNOWN abnormalStatus
        mockMvc.perform(get("/api/health/indicators").param("code", "WEIGHT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].abnormalStatus").value("UNKNOWN"));

        // Compare 2026-06-01 vs 2026-09-01: LDL_C has diff +0.70, WEIGHT has null valueB
        MvcResult cmpRes = mockMvc.perform(get("/api/health/indicators/compare")
                        .param("dateA", "2026-06-01").param("dateB", "2026-09-01"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode cmpRows = objectMapper.readTree(cmpRes.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("rows");
        assertThat(cmpRows.size()).isEqualTo(2);

        // Delete medical record -> indicator preserved with recordId = null
        mockMvc.perform(delete("/api/health/medical/" + recId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/health/indicators").param("code", "LDL_C"))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].recordId").isEmpty());
    }

    @Test
    void parseTextAndButlerRecheckAlert() throws Exception {
        mockMvc.perform(post("/api/health/indicators/parse-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"LDL 3.8 mmol/L\\n空腹血糖 5.4 mmol/L\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(post("/api/health/indicators/parse-text")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"无法识别的一段话\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Abnormal indicator 35 days ago -> butler emits 1 recheck alert
        String oldDate = LocalDate.now().minusDays(35).toString();
        mockMvc.perform(post("/api/health/indicators/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "measureDate":"%s",
                                  "source":"MANUAL",
                                  "items":[{"code":"UA","value":520}]
                                }
                                """.formatted(oldDate)))
                .andExpect(status().isOk());

        butlerService.runRulePatrol();
        List<ButlerAlert> alerts = butlerService.runRulePatrol();
        long count = alerts.stream().filter(a -> a.getAlertKey().equals("IND_RECHECK_UA_" + oldDate)).count();
        assertThat(count).isEqualTo(1);
    }
}
