package com.anchoros.search;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-search;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class SearchApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM personal_reminders");
        jdbc.update("DELETE FROM medical_records");
        jdbc.update("DELETE FROM personal_documents");
        jdbc.update("DELETE FROM daily_reviews");
        jdbc.update("DELETE FROM thoughts");

        jdbc.update("INSERT INTO personal_reminders (title, content, category, remind_date, repeat_rule, priority, status, pinned, created_at, updated_at)"
                + " VALUES ('带医保卡复查', '明天上午去医院', 'MEDICAL', '2026-12-10', 'NONE', 'NORMAL', 'PENDING', FALSE, NOW(), NOW())");
        jdbc.update("INSERT INTO medical_records (visit_date, record_type, disease_name, hospital, notes, created_at, updated_at)"
                + " VALUES ('2026-12-01', 'OUTPATIENT', '甲状腺结节', '市一医院', '三个月后复查彩超', NOW(), NOW())");
        jdbc.update("INSERT INTO daily_reviews (review_date, energy_level, progress_note, created_at, updated_at)"
                + " VALUES ('2026-12-02', 3, '今天安排了复查预约', NOW(), NOW())");
        jdbc.update("INSERT INTO personal_documents (doc_type, title, doc_number, issuer, expiry_date, remind_days_before, created_at, updated_at)"
                + " VALUES ('PASSPORT', '护照', 'E12345678', '公安局', '2030-01-01', 60, NOW(), NOW())");
        jdbc.update("INSERT INTO thoughts (content, category, status, created_at, updated_at)"
                + " VALUES ('完成度 100% 的方案', 'IDEA', 'PARKED', NOW(), NOW())");
        jdbc.update("INSERT INTO thoughts (content, category, status, created_at, updated_at)"
                + " VALUES ('普通想法 abc', 'IDEA', 'PARKED', NOW(), NOW())");
    }

    @Test
    void searchHitsMultipleModules() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "复查"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.groups[?(@.module=='reminder')].count").value(1))
                .andExpect(jsonPath("$.data.groups[?(@.module=='medical')].count").value(1))
                .andExpect(jsonPath("$.data.groups[?(@.module=='review')].count").value(1))
                .andExpect(jsonPath("$.data.groups[?(@.module=='medical')].items[0].link").value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.startsWith("health/medical/"))));
    }

    @Test
    void multipleKeywordsUseAnd() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "复查 彩超"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.groups[0].module").value("medical"));
    }

    @Test
    void percentAndUnderscoreAreEscaped() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "%"))
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/search").param("q", "_"))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void documentNumberIsNotSearchable() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "E12345678"))
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/search").param("q", "护照"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.groups[0].items[0].snippet").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("E1234"))));
    }

    @Test
    void emptyResultAndModuleFilter() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "不存在的词汇xyz"))
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.groups").isEmpty());
        mockMvc.perform(get("/api/search").param("q", "复查").param("modules", "reminder"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void caseInsensitiveAndLimit() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "ABC"))
                .andExpect(jsonPath("$.data.total").value(1));
        for (int i = 0; i < 8; i++) {
            jdbc.update("INSERT INTO thoughts (content, category, status, created_at, updated_at)"
                    + " VALUES ('批量想法 " + i + "', 'IDEA', 'PARKED', NOW(), NOW())");
        }
        mockMvc.perform(get("/api/search").param("q", "批量").param("limit", "3"))
                .andExpect(jsonPath("$.data.groups[0].count").value(8))
                .andExpect(jsonPath("$.data.groups[0].items.length()").value(3));
    }

    @Test
    void invalidKeywordsReturn400() throws Exception {
        mockMvc.perform(get("/api/search").param("q", "   "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/search").param("q", "a".repeat(51)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void helpers() {
        assertThat(SearchService.escapeLike("a%b_c!")).isEqualTo("a!%b!_c!!");
        assertThat(SearchService.snippet(List.of("这是一段很长很长的文字用来测试命中片段的截取效果abcdefghijklmnopqrstuvwxyz"), List.of("命中")))
                .contains("命中");
    }
}
