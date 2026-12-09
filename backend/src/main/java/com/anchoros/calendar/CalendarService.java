package com.anchoros.calendar;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 统一日历：实时聚合各模块带日期的事项，不新增存储。
 * 周期事件（提醒、订阅、生日）在查询范围内展开。
 */
@Service
public class CalendarService {

    public static final int MAX_RANGE_DAYS = 366;

    public static final String REMINDER = "REMINDER";
    public static final String FOLLOW_UP = "FOLLOW_UP";
    public static final String DOC_EXPIRY = "DOC_EXPIRY";
    public static final String SUBSCRIPTION = "SUBSCRIPTION";
    public static final String BIRTHDAY = "BIRTHDAY";
    public static final String CONTACT_DUE = "CONTACT_DUE";
    public static final String TRAVEL = "TRAVEL";
    public static final String MED_RUNOUT = "MED_RUNOUT";
    public static final String REVIEW = "REVIEW";

    public static final List<String> ALL_TYPES = List.of(
            REMINDER, FOLLOW_UP, DOC_EXPIRY, SUBSCRIPTION, BIRTHDAY, CONTACT_DUE, TRAVEL, MED_RUNOUT, REVIEW);

    private final JdbcTemplate jdbc;

    public CalendarService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record CalendarEvent(
            String sourceType,
            Long sourceId,
            String title,
            LocalDate date,
            LocalDate endDate,
            String time,
            boolean allDay,
            String status,
            String link
    ) {
    }

    public List<CalendarEvent> events(LocalDate from, LocalDate to, Set<String> typesParam) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("from 和 to 不能为空");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            throw new IllegalArgumentException("查询范围不能超过 " + MAX_RANGE_DAYS + " 天");
        }
        Set<String> types = new LinkedHashSet<>();
        if (typesParam == null || typesParam.isEmpty()) {
            types.addAll(ALL_TYPES);
        } else {
            for (String t : typesParam) {
                if (!ALL_TYPES.contains(t)) {
                    throw new IllegalArgumentException("未知的事件类型: " + t);
                }
                types.add(t);
            }
        }

        List<CalendarEvent> out = new ArrayList<>();
        if (types.contains(REMINDER)) reminders(from, to, out);
        if (types.contains(FOLLOW_UP)) followUps(from, to, out);
        if (types.contains(DOC_EXPIRY)) documents(from, to, out);
        if (types.contains(SUBSCRIPTION)) subscriptions(from, to, out);
        if (types.contains(BIRTHDAY) || types.contains(CONTACT_DUE)) {
            people(from, to, types.contains(BIRTHDAY), types.contains(CONTACT_DUE), out);
        }
        if (types.contains(TRAVEL)) trips(from, to, out);
        if (types.contains(REVIEW)) reviews(from, to, out);
        extraSources(from, to, types, out);

        out.sort(Comparator.comparing(CalendarEvent::date)
                .thenComparing(e -> e.time() == null ? "99:99" : e.time())
                .thenComparing(CalendarEvent::sourceType));
        return out;
    }

    /** 扩展点：药品库存预计耗尽日 MED_RUNOUT。 */
    protected void extraSources(LocalDate from, LocalDate to, Set<String> types, List<CalendarEvent> out) {
        if (!types.contains(MED_RUNOUT)) return;
        LocalDate today = LocalDate.now();
        jdbc.query("SELECT id, drug_name, remind_times, stock_quantity, dose_per_intake, end_date"
                        + " FROM medication_plans WHERE active = TRUE AND stock_quantity IS NOT NULL",
                rs -> {
                    long id = rs.getLong("id");
                    String drugName = rs.getString("drug_name");
                    Date endD = rs.getDate("end_date");
                    if (endD != null && endD.toLocalDate().isBefore(today)) return;
                    java.math.BigDecimal qty = rs.getBigDecimal("stock_quantity");
                    java.math.BigDecimal dose = rs.getBigDecimal("dose_per_intake");
                    if (qty == null) return;
                    if (dose == null || dose.compareTo(java.math.BigDecimal.ZERO) <= 0) dose = java.math.BigDecimal.ONE;
                    String times = rs.getString("remind_times");
                    int slots = com.anchoros.health.HealthService.parseSlots(times).size();
                    java.math.BigDecimal daily = dose.multiply(java.math.BigDecimal.valueOf(Math.max(1, slots)));
                    int daysLeft = qty.compareTo(java.math.BigDecimal.ZERO) <= 0 ? 0
                            : qty.divide(daily, 0, java.math.RoundingMode.FLOOR).intValue();
                    LocalDate runOut = today.plusDays(daysLeft);
                    if (!runOut.isBefore(from) && !runOut.isAfter(to)) {
                        out.add(new CalendarEvent(MED_RUNOUT, id, "药将用完：" + drugName,
                                runOut, null, null, true, daysLeft == 0 ? "EMPTY" : "LOW",
                                "health/medications/" + id));
                    }
                });
    }

    // ==================== 各来源 ====================

    private void reminders(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, title, remind_date, remind_time, repeat_rule, status FROM personal_reminders"
                        + " WHERE remind_date IS NOT NULL AND remind_date <= ?"
                        + " AND (remind_date >= ? OR (repeat_rule IS NOT NULL AND repeat_rule <> 'NONE'))",
                rs -> {
                    long id = rs.getLong("id");
                    String title = rs.getString("title");
                    LocalDate base = rs.getDate("remind_date").toLocalDate();
                    String time = rs.getString("remind_time");
                    String rule = rs.getString("repeat_rule");
                    String status = rs.getString("status");
                    for (LocalDate d : expand(base, rule, from, to)) {
                        out.add(new CalendarEvent(REMINDER, id, title, d, null, blankToNull(time),
                                blankToNull(time) == null, status, "reminders/" + id));
                    }
                }, Date.valueOf(to), Date.valueOf(from));
    }

    private void followUps(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, disease_name, hospital, follow_up_date FROM medical_records"
                        + " WHERE follow_up_date BETWEEN ? AND ?",
                rs -> {
                    long id = rs.getLong("id");
                    String name = firstNonBlank(rs.getString("disease_name"), rs.getString("hospital"));
                    out.add(new CalendarEvent(FOLLOW_UP, id, "复诊：" + name,
                            rs.getDate("follow_up_date").toLocalDate(), null, null, true, null,
                            "health/medical/" + id));
                }, Date.valueOf(from), Date.valueOf(to));
    }

    private void documents(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, title, expiry_date FROM personal_documents WHERE expiry_date BETWEEN ? AND ?",
                rs -> {
                    long id = rs.getLong("id");
                    out.add(new CalendarEvent(DOC_EXPIRY, id, "到期：" + rs.getString("title"),
                            rs.getDate("expiry_date").toLocalDate(), null, null, true, null,
                            "finance/documents/" + id));
                }, Date.valueOf(from), Date.valueOf(to));
    }

    private void subscriptions(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, name, amount, billing_cycle, next_billing_date FROM recurring_subscriptions"
                        + " WHERE active = TRUE AND next_billing_date IS NOT NULL AND next_billing_date <= ?",
                rs -> {
                    long id = rs.getLong("id");
                    String cycle = "YEARLY".equalsIgnoreCase(rs.getString("billing_cycle")) ? "YEARLY" : "MONTHLY";
                    String title = "续费：" + rs.getString("name") + " ¥" + formatAmount(rs.getDouble("amount"));
                    for (LocalDate d : expand(rs.getDate("next_billing_date").toLocalDate(), cycle, from, to)) {
                        out.add(new CalendarEvent(SUBSCRIPTION, id, title, d, null, null, true, null,
                                "finance/subscriptions/" + id));
                    }
                }, Date.valueOf(to));
    }

    private void people(LocalDate from, LocalDate to, boolean birthdays, boolean contacts, List<CalendarEvent> out) {
        jdbc.query("SELECT id, name, birthday, last_contact_date, contact_interval_days FROM important_people",
                rs -> {
                    long id = rs.getLong("id");
                    String name = rs.getString("name");
                    if (birthdays) {
                        MonthDay md = parseBirthday(rs.getString("birthday"));
                        if (md != null) {
                            for (int y = from.getYear(); y <= to.getYear(); y++) {
                                LocalDate d = (md.equals(MonthDay.of(2, 29)) && !java.time.Year.isLeap(y))
                                        ? LocalDate.of(y, 2, 28) : md.atYear(y);
                                if (!d.isBefore(from) && !d.isAfter(to)) {
                                    out.add(new CalendarEvent(BIRTHDAY, id, "生日：" + name, d, null, null, true,
                                            null, "life/people/" + id));
                                }
                            }
                        }
                    }
                    if (contacts) {
                        Date last = rs.getDate("last_contact_date");
                        int interval = rs.getInt("contact_interval_days");
                        if (last != null && interval > 0) {
                            LocalDate d = last.toLocalDate().plusDays(interval);
                            if (!d.isBefore(from) && !d.isAfter(to)) {
                                out.add(new CalendarEvent(CONTACT_DUE, id, "该联系：" + name, d, null, null, true,
                                        null, "life/people/" + id));
                            }
                        }
                    }
                });
    }

    private void trips(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, destination, status, start_date, end_date FROM travel_trips"
                        + " WHERE start_date IS NOT NULL AND start_date <= ? AND COALESCE(end_date, start_date) >= ?",
                rs -> {
                    long id = rs.getLong("id");
                    LocalDate start = rs.getDate("start_date").toLocalDate();
                    Date endRaw = rs.getDate("end_date");
                    LocalDate end = endRaw == null ? start : endRaw.toLocalDate();
                    out.add(new CalendarEvent(TRAVEL, id, "旅行：" + rs.getString("destination"), start,
                            end.isAfter(start) ? end : null, null, true, rs.getString("status"),
                            "life/trips/" + id));
                }, Date.valueOf(to), Date.valueOf(from));
    }

    private void reviews(LocalDate from, LocalDate to, List<CalendarEvent> out) {
        jdbc.query("SELECT id, review_date FROM daily_reviews WHERE review_date BETWEEN ? AND ?",
                rs -> {
                    long id = rs.getLong("id");
                    out.add(new CalendarEvent(REVIEW, id, "已复盘", rs.getDate("review_date").toLocalDate(), null,
                            null, true, null, "review/daily/" + id));
                }, Date.valueOf(from), Date.valueOf(to));
    }

    // ==================== 工具 ====================

    /** 在 [from, to] 内展开以 base 为起点的周期日期；rule 为 NONE/空时仅返回 base（若在范围内）。 */
    static List<LocalDate> expand(LocalDate base, String rule, LocalDate from, LocalDate to) {
        List<LocalDate> dates = new ArrayList<>();
        String r = rule == null ? "NONE" : rule.toUpperCase();
        switch (r) {
            case "DAILY" -> {
                LocalDate d = base.isBefore(from) ? from : base;
                for (; !d.isAfter(to); d = d.plusDays(1)) dates.add(d);
            }
            case "WEEKLY" -> {
                long k = base.isBefore(from) ? (long) Math.ceil(ChronoUnit.DAYS.between(base, from) / 7.0) : 0;
                for (LocalDate d = base.plusWeeks(k); !d.isAfter(to); d = d.plusWeeks(1)) {
                    if (!d.isBefore(from)) dates.add(d);
                }
            }
            case "MONTHLY" -> {
                long n = Math.max(0, ChronoUnit.MONTHS.between(base, from) - 1);
                for (LocalDate d = base.plusMonths(n); !d.isAfter(to); d = base.plusMonths(++n)) {
                    if (!d.isBefore(from)) dates.add(d);
                }
            }
            case "YEARLY" -> {
                long n = Math.max(0, ChronoUnit.YEARS.between(base, from) - 1);
                for (LocalDate d = base.plusYears(n); !d.isAfter(to); d = base.plusYears(++n)) {
                    if (!d.isBefore(from)) dates.add(d);
                }
            }
            default -> {
                if (!base.isBefore(from) && !base.isAfter(to)) dates.add(base);
            }
        }
        return dates;
    }

    /** 兼容 MM-dd 与 yyyy-MM-dd。 */
    static MonthDay parseBirthday(String b) {
        if (b == null || b.isBlank()) return null;
        String s = b.trim();
        try {
            if (s.matches("\\d{4}-\\d{2}-\\d{2}")) {
                LocalDate d = LocalDate.parse(s);
                return MonthDay.of(d.getMonth(), d.getDayOfMonth());
            }
            if (s.matches("\\d{2}-\\d{2}")) {
                String[] p = s.split("-");
                return MonthDay.of(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
            }
        } catch (Exception ignored) {
            // 非法日期（如 02-30）视为无效
        }
        return null;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : (b == null ? "" : b);
    }

    private static String formatAmount(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v);
    }
}
