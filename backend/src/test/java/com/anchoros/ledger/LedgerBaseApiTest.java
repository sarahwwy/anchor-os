package com.anchoros.ledger;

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
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-ledger;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class LedgerBaseApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clean() {
        for (String t : List.of("ledger_entries", "ledger_accounts", "ledger_categories")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private long createAccount(String name, String type, String initialBalance) throws Exception {
        String body = """
                {"name":"%s","accountType":"%s","initialBalance":%s}
                """.formatted(name, type, initialBalance);
        MvcResult res = mockMvc.perform(post("/api/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private long firstCategoryId(String direction) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/ledger/categories").param("direction", direction))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        assertThat(data.size()).isGreaterThan(0);
        return data.get(0).path("id").asLong();
    }

    @Test
    void builtinCategoriesSeededAndCustomCategoryWorks() throws Exception {
        mockMvc.perform(get("/api/ledger/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(16));

        mockMvc.perform(post("/api/ledger/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"咖啡","direction":"EXPENSE","icon":"☕"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.builtin").value(false));
    }

    @Test
    void expenseIncomeTransferAndBigDecimalPrecision() throws Exception {
        long cashId = createAccount("现金", "CASH", "100.00");
        long cardId = createAccount("招行卡", "BANK", "1000.00");
        long expenseCat = firstCategoryId("EXPENSE");
        long incomeCat = firstCategoryId("INCOME");
        String today = LocalDate.now().toString();
        String month = today.substring(0, 7);

        // 0.10 * 10 = 1.00 precision check
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/ledger/entries")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"entryType":"EXPENSE","amount":0.10,"entryDate":"%s","accountId":%d,"categoryId":%d,"merchant":"便利店"}
                                    """.formatted(today, cashId, expenseCat)))
                    .andExpect(status().isOk());
        }

        // Income 500.00 to card
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"INCOME","amount":500.00,"entryDate":"%s","accountId":%d,"categoryId":%d,"note":"奖金"}
                                """.formatted(today, cardId, incomeCat)))
                .andExpect(status().isOk());

        // Transfer 200.00 from card to cash (must not affect totalIncome / totalExpense)
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"TRANSFER","amount":200.00,"entryDate":"%s","accountId":%d,"toAccountId":%d,"note":"取现"}
                                """.formatted(today, cardId, cashId)))
                .andExpect(status().isOk());

        // Check balances: cash = 100 - 1 + 200 = 299.00; card = 1000 + 500 - 200 = 1300.00
        MvcResult accRes = mockMvc.perform(get("/api/ledger/accounts"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode accData = objectMapper.readTree(accRes.getResponse().getContentAsString()).path("data");
        assertThat(new BigDecimal(accData.path("totalBalance").asText())).isEqualByComparingTo("1599.00");
        assertThat(new BigDecimal(accData.path("items").get(0).path("currentBalance").asText()))
                .isEqualByComparingTo("299.00");
        assertThat(new BigDecimal(accData.path("items").get(1).path("currentBalance").asText()))
                .isEqualByComparingTo("1300.00");

        // Check monthly totals: income = 500.00, expense = 1.00, balance = 499.00
        MvcResult listRes = mockMvc.perform(get("/api/ledger/entries").param("month", month))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listData = objectMapper.readTree(listRes.getResponse().getContentAsString()).path("data");
        assertThat(listData.path("total").asInt()).isEqualTo(12);
        assertThat(new BigDecimal(listData.path("totalIncome").asText())).isEqualByComparingTo("500.00");
        assertThat(new BigDecimal(listData.path("totalExpense").asText())).isEqualByComparingTo("1.00");
        assertThat(new BigDecimal(listData.path("balance").asText())).isEqualByComparingTo("499.00");
    }

    @Test
    void accountWithEntriesCannotBeDeletedReturns409AndCanBeDeactivated() throws Exception {
        long cashId = createAccount("零钱包", "CASH", "50.00");
        long expenseCat = firstCategoryId("EXPENSE");
        String today = LocalDate.now().toString();

        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":12.50,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(today, cashId, expenseCat)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/ledger/accounts/" + cashId))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/ledger/accounts/" + cashId + "/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // Deactivated account cannot be used for new entries
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":5.00,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(today, cashId, expenseCat)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validationRulesEnforced() throws Exception {
        long accA = createAccount("账户A", "BANK", "100.00");
        long expCat = firstCategoryId("EXPENSE");
        long incCat = firstCategoryId("INCOME");
        String today = LocalDate.now().toString();

        // Same account transfer -> 400
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"TRANSFER","amount":10.00,"entryDate":"%s","accountId":%d,"toAccountId":%d}
                                """.formatted(today, accA, accA)))
                .andExpect(status().isBadRequest());

        // Amount <= 0 -> 400
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":0,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(today, accA, expCat)))
                .andExpect(status().isBadRequest());

        // Amount > 2 decimals -> 400
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":1.234,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(today, accA, expCat)))
                .andExpect(status().isBadRequest());

        // Mismatched category direction -> 400
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":10.00,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(today, accA, incCat)))
                .andExpect(status().isBadRequest());

        // Date > today + 365 days -> 400
        String tooFar = LocalDate.now().plusDays(366).toString();
        mockMvc.perform(post("/api/ledger/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"entryType":"EXPENSE","amount":10.00,"entryDate":"%s","accountId":%d,"categoryId":%d}
                                """.formatted(tooFar, accA, expCat)))
                .andExpect(status().isBadRequest());
    }
}
