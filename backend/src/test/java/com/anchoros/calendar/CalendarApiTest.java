package com.anchoros.calendar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:anchoros-test-calendar;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always"
})
class CalendarApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        for (String t : List.of("personal_reminders", "medical_records", "personal_documents",
                "recurring_subscriptions", "important_people", "travel_trips", "daily_reviews")) {
            jdbc.update("DELETE FROM " + t);
        }
    }

    private void reminder(String title, String date, String rule, String status) {
        jdbc.update("INSERT INTO personal_reminders (title, category, remind_date, repeat_rule, priority, status, pinned, created_at, updated_at)"
                + " VALUES (?, 'GENERAL', ?, ?, 'NORMAL', ?, FALSE, NOW(), NOW())", title, date, rule, status);
    }

    private void document(String title, String expiry) {
        jdbc.update("INSERT INTO personal_documents (doc_type, title, expiry_date, remind_days_before, created_at, updated_at)"
                + " VALUES ('PASSPORT', ?, ?, 60, NOW(), NOW())", title, expiry);
    }

    @Test
    void sameDayShowsReminderFollowUpAndDocument() throws Exception {
        reminder("带医保卡", "2026-12-10", "NONE", "PENDING");
        jdbc.update("INSERT INTO medical_records (visit_date, record_type, disease_name, hospital, follow_up_date, created_at, updated_at)"
                + " VALUES ('2026-11-01', 'OUTPATIENT', '甲状腺结节', '市一医院', '2026-12-10', NOW(), NOW())");
        document("护照", "2026-12-10");

        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[?(@.sourceType=='REMINDER')].title").value("带医保卡"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='FOLLOW_UP')].title").value("复诊：甲状腺结节"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='DOC_EXPIRY')].title").value("到期：护照"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='FOLLOW_UP')].link").value(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.startsWith("health/medical/"))));
    }

    @Test
    void weeklyReminderExpandsFourToFiveTimesInMonth() throws Exception {
        reminder("周会", "2026-12-02", "WEEKLY", "PENDING");
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(jsonPath("$.data.length()").value(5));
        mockMvc.perform(get("/api/calendar/events").param("from", "2027-01-01").param("to", "2027-01-31"))
                .andExpect(jsonPath("$.data.length()").value(4));
    }

    @Test
    void typesFilterExcludesOthers() throws Exception {
        reminder("提醒A", "2026-12-10", "NONE", "PENDING");
        document("护照", "2026-12-10");
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31")
                        .param("types", "REMINDER"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].sourceType").value("REMINDER"));
    }

    @Test
    void invalidRangesRejected() throws Exception {
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-01-01").param("to", "2027-01-02"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-01-01").param("to", "2027-01-01"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-02-01").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/calendar/events").param("from", "bad").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-01-01").param("to", "2026-01-02")
                        .param("types", "NOPE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingSourceRemovesEvent() throws Exception {
        document("护照", "2026-12-10");
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(jsonPath("$.data.length()").value(1));
        jdbc.update("DELETE FROM personal_documents");
        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void birthdayBothFormatsContactSubscriptionAndTrip() throws Exception {
        jdbc.update("INSERT INTO important_people (name, relationship, birthday, last_contact_date, contact_interval_days, created_at, updated_at)"
                + " VALUES ('小王', 'FRIEND', '12-15', '2026-11-20', 30, NOW(), NOW())");
        jdbc.update("INSERT INTO important_people (name, relationship, birthday, created_at, updated_at)"
                + " VALUES ('小李', 'FRIEND', '1990-12-20', NOW(), NOW())");
        jdbc.update("INSERT INTO recurring_subscriptions (name, amount, billing_cycle, next_billing_date, active, created_at, updated_at)"
                + " VALUES ('视频会员', 25, 'MONTHLY', '2026-11-25', TRUE, NOW(), NOW())");
        jdbc.update("INSERT INTO travel_trips (destination, status, start_date, end_date, created_at, updated_at)"
                + " VALUES ('杭州', 'PLANNED', '2026-12-28', '2027-01-02', NOW(), NOW())");

        mockMvc.perform(get("/api/calendar/events").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='BIRTHDAY')].title")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("生日：小王", "生日：小李")))
                .andExpect(jsonPath("$.data[?(@.sourceType=='CONTACT_DUE')].date").value("2026-12-20"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='SUBSCRIPTION')].date").value("2026-12-25"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='SUBSCRIPTION')].title").value("续费：视频会员 ¥25"))
                .andExpect(jsonPath("$.data[?(@.sourceType=='TRAVEL')].endDate").value("2027-01-02"));
    }

    @Test
    void expandHelpers() {
        LocalDate base = LocalDate.of(2026, 1, 31);
        List<LocalDate> monthly = CalendarService.expand(base, "MONTHLY", LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31));
        assertThat(monthly).containsExactly(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31));
        assertThat(CalendarService.parseBirthday("02-30")).isNull();
        assertThat(CalendarService.parseBirthday("abc")).isNull();
    }
}
