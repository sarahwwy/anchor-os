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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-wechat;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class WechatImportApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void clean() {
        for (String t : List.of("ledger_import_rules", "ledger_entries", "ledger_accounts", "ledger_categories")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private long createWechatAccount() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/ledger/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"微信零钱\",\"accountType\":\"EWALLET\",\"initialBalance\":1000}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private long firstCat(String dir) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/ledger/categories").param("direction", dir))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();
    }

    private static final String SAMPLE_CSV = """
            微信支付账单明细
            起始时间：[2026-12-01 00:00:00] 终止时间：[2026-12-09 23:59:59]
            ----------------------微信支付账单明细列表--------------------
            交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,商户单号,备注
            2026-12-08 12:10:00,商户消费,瑞幸咖啡,"生椰拿铁,冰",支出,¥18.50,零钱,支付成功,TX001,M001,/
            2026-12-08 15:00:00,商户消费,某网店,退款商品,支出,¥99.00,零钱,已全额退款,TX002,M002,/
            2026-12-08 16:00:00,转账,零钱通,转入,/,¥500.00,零钱,支付成功,TX003,M003,/
            2026-12-08 18:00:00,微信红包,老王,红包,收入,¥88.00,零钱,已存入零钱,TX004,M004,/
            """;

    @Test
    void previewCommitDeduplicateRememberRuleAndRollback() throws Exception {
        long accId = createWechatAccount();
        long expCat = firstCat("EXPENSE");
        long incCat = firstCat("INCOME");

        MockMultipartFile file = new MockMultipartFile(
                "file", "wechat.csv", "text/csv",
                ("\uFEFF" + SAMPLE_CSV).getBytes(StandardCharsets.UTF_8));

        MvcResult p1 = mockMvc.perform(multipart("/api/ledger/import/wechat/preview").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.importable").value(2))
                .andExpect(jsonPath("$.data.skipped").value(2))
                .andReturn();

        JsonNode d1 = objectMapper.readTree(p1.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        String token = d1.path("batchToken").asText();
        int row1 = d1.path("rows").get(0).path("rowNo").asInt();
        int row4 = d1.path("rows").get(3).path("rowNo").asInt();

        // Commit row1 (with rememberRule=true) & row4
        MvcResult c1 = mockMvc.perform(post("/api/ledger/import/wechat/commit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "batchToken":"%s",
                                  "accountId":%d,
                                  "rows":[
                                    {"rowNo":%d,"include":true,"entryType":"EXPENSE","categoryId":%d,"rememberRule":true,"ruleKeyword":"瑞幸"},
                                    {"rowNo":%d,"include":true,"entryType":"INCOME","categoryId":%d,"rememberRule":false}
                                  ]
                                }
                                """.formatted(token, accId, row1, expCat, row4, incCat)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(2))
                .andReturn();
        String batchNo = objectMapper.readTree(c1.getResponse().getContentAsString()).path("data").path("batchNo").asText();

        // Rule saved
        mockMvc.perform(get("/api/ledger/import/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // Second upload of same CSV -> 2 duplicates, 0 importable
        mockMvc.perform(multipart("/api/ledger/import/wechat/preview").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicates").value(2))
                .andExpect(jsonPath("$.data.importable").value(0));

        // Rollback batch -> 2 deleted
        mockMvc.perform(delete("/api/ledger/import/batches/" + batchNo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedCount").value(2));

        mockMvc.perform(get("/api/ledger/entries"))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void gbkCsvSupported() throws Exception {
        createWechatAccount();
        MockMultipartFile gbkFile = new MockMultipartFile(
                "file", "wechat_gbk.csv", "text/csv",
                SAMPLE_CSV.replace("¥", "￥").getBytes(Charset.forName("GBK")));
        mockMvc.perform(multipart("/api/ledger/import/wechat/preview").file(gbkFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importable").value(2));
    }
}
