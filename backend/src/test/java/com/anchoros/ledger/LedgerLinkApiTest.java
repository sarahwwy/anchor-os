package com.anchoros.ledger;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-ledger-link;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class LedgerLinkApiTest {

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
        for (String t : List.of("butler_alerts", "ledger_entries", "ledger_accounts", "ledger_categories",
                "medical_records", "recurring_subscriptions")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private long createAccount() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"招行卡\",\"accountType\":\"BANK\",\"initialBalance\":5000}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    @Test
    void medicalSyncIdempotentAndUpdatable() throws Exception {
        long accId = createAccount();
        jdbc.update("INSERT INTO medical_records (visit_date, record_type, disease_name, hospital, cost_amount, created_at, updated_at)"
                + " VALUES (?, 'OUTPATIENT', '牙周炎', '口腔医院', 320.50, NOW(), NOW())", LocalDate.now().toString());
        Long recId = jdbc.queryForObject("SELECT id FROM medical_records LIMIT 1", Long.class);

        mockMvc.perform(post("/api/ledger/entries/from-medical/" + recId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadySynced").value(false));

        // Second sync -> idempotent
        mockMvc.perform(post("/api/ledger/entries/from-medical/" + recId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadySynced").value(true))
                .andExpect(jsonPath("$.data.updated").value(false));

        mockMvc.perform(get("/api/ledger/entries"))
                .andExpect(jsonPath("$.data.total").value(1));

        // Update medical cost and sync with updateIfExists=true
        jdbc.update("UPDATE medical_records SET cost_amount = 400.00 WHERE id = ?", recId);
        mockMvc.perform(post("/api/ledger/entries/from-medical/" + recId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accId + ",\"updateIfExists\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(true));

        mockMvc.perform(get("/api/ledger/entries"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.totalExpense").value(400.0));
    }

    @Test
    void subscriptionConfirmButlerAlertRunwayAndAlmanac() throws Exception {
        long accId = createAccount();
        LocalDate today = LocalDate.now();
        jdbc.update("INSERT INTO recurring_subscriptions (name, category, amount, billing_cycle, next_billing_date, active, created_at, updated_at)"
                + " VALUES ('iCloud+', '云服务', 21.00, 'MONTHLY', ?, TRUE, NOW(), NOW())", today.toString());
        Long subId = jdbc.queryForObject("SELECT id FROM recurring_subscriptions LIMIT 1", Long.class);

        // Butler patrol alerts for due subscription
        List<ButlerAlert> alerts = butlerService.runRulePatrol();
        assertThat(alerts.stream().anyMatch(a -> a.getAlertKey().equals("SUB_DUE_LEDGER_" + subId + "_" + today)))
                .isTrue();

        // Confirm subscription -> creates 1 entry & advances nextBillingDate by 1 month
        mockMvc.perform(post("/api/ledger/entries/from-subscription/" + subId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadySynced").value(false))
                .andExpect(jsonPath("$.data.nextBillingDate").value(today.plusMonths(1).toString()));

        // Runway & Almanac reflect the 21.00 expense
        MvcResult rw = mockMvc.perform(get("/api/ledger/reports/runway-expense"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasLedgerData").value(true))
                .andReturn();
        assertThat(new BigDecimal(objectMapper.readTree(rw.getResponse().getContentAsString())
                .path("data").path("avgMonthlyExpense").asText())).isEqualByComparingTo("21.00");

        MvcResult alm = mockMvc.perform(get("/api/reviews/almanac").param("year", String.valueOf(today.getYear())))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode almData = objectMapper.readTree(alm.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertThat(new BigDecimal(almData.path("ledgerExpense").asText())).isEqualByComparingTo("21.00");
    }
}
