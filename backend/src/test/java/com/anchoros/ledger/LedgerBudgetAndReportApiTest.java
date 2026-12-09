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
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-ledger-report;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class LedgerBudgetAndReportApiTest {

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
        for (String t : List.of("butler_alerts", "ledger_budgets", "ledger_entries", "ledger_accounts", "ledger_categories")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private long createAccount(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"accountType\":\"BANK\",\"initialBalance\":10000}".formatted(name)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private long firstCat(String dir) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/ledger/categories").param("direction", dir))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();
    }

    @Test
    void budgetThresholdsCopyAndButlerAlerts() throws Exception {
        long accId = createAccount("招行卡");
        long expCat = firstCat("EXPENSE");
        String month = YearMonth.now().toString();
        String prevMonth = YearMonth.now().minusMonths(1).toString();
        String today = LocalDate.now().toString();

        // Save budget for prevMonth and copy to current month
        mockMvc.perform(put("/api/ledger/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"month":"%s","totalAmount":1000.00,"items":[{"categoryId":%d,"amount":500.00}]}
                                """.formatted(prevMonth, expCat)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/ledger/budgets/copy")
                        .param("from", prevMonth)
                        .param("to", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalBudget.amount").value(1000.0));

        // Spend 420 -> category 84% (WARNING), total 42% (OK)
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":420.00,"entryDate":"%s","accountId":%d,"categoryId":%d,"merchant":"超市"}
                                """.formatted(today, accId, expCat)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/ledger/budgets").param("month", month))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalBudget.status").value("OK"))
                .andExpect(jsonPath("$.data.categories[0].status").value("WARNING"));

        // Butler patrol twice -> only 1 alert for category 80%
        butlerService.runRulePatrol();
        List<ButlerAlert> alerts = butlerService.runRulePatrol();
        long catWarnCount = alerts.stream()
                .filter(a -> a.getAlertKey().equals("BUDGET_80_" + month + "_" + expCat))
                .count();
        assertThat(catWarnCount).isEqualTo(1);
    }

    @Test
    void monthlyReportTrendAndCsvExportExcludeTransfers() throws Exception {
        long acc1 = createAccount("卡1");
        long acc2 = createAccount("卡2");
        long expCat = firstCat("EXPENSE");
        long incCat = firstCat("INCOME");
        String today = LocalDate.now().toString();
        String month = YearMonth.now().toString();

        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"INCOME","amount":2000.00,"entryDate":"%s","accountId":%d,"categoryId":%d,"merchant":"公司"}
                                """.formatted(today, acc1, incCat)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":500.00,"entryDate":"%s","accountId":%d,"categoryId":%d,"merchant":"瑞幸"}
                                """.formatted(today, acc1, expCat)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"TRANSFER","amount":300.00,"entryDate":"%s","accountId":%d,"toAccountId":%d}
                                """.formatted(today, acc1, acc2)))
                .andExpect(status().isOk());

        MvcResult mRes = mockMvc.perform(get("/api/ledger/reports/monthly").param("month", month))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mData = objectMapper.readTree(mRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertThat(new BigDecimal(mData.path("totalIncome").asText())).isEqualByComparingTo("2000.00");
        assertThat(new BigDecimal(mData.path("totalExpense").asText())).isEqualByComparingTo("500.00");
        assertThat(new BigDecimal(mData.path("savingsRate").asText())).isEqualByComparingTo("75.0");
        assertThat(mData.path("topMerchants").get(0).path("merchant").asText()).isEqualTo("瑞幸");

        mockMvc.perform(get("/api/ledger/reports/trend").param("months", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(6));

        MvcResult csvRes = mockMvc.perform(get("/api/ledger/reports/export").param("year", String.valueOf(LocalDate.now().getYear())))
                .andExpect(status().isOk())
                .andReturn();
        String csv = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFF日期,时间,类型");
        assertThat(csv).contains("瑞幸");
    }
}
