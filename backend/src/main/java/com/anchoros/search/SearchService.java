package com.anchoros.search;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局搜索：逐表 LIKE 查询后按模块分组返回（个人数据量下足够，无需额外依赖）。
 */
@Service
public class SearchService {

    static final int MAX_KEYWORD_LEN = 50;
    static final int MAX_KEYWORDS = 5;
    static final int DEFAULT_LIMIT = 5;
    static final int MAX_LIMIT = 50;
    private static final char ESC = '!';
    private static final int SNIPPET_RADIUS = 24;
    private static final int TITLE_MAX = 60;

    private final JdbcTemplate jdbc;
    private final List<SearchSource> sources = new ArrayList<>();

    public SearchService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        registerDefaults();
    }

    private void registerDefaults() {
        sources.add(new SearchSource("thought", "想法", "thoughts", "content",
                "CAST(created_at AS DATE)", List.of("content", "goal_statement", "mvp_action"), "work/mind"));
        sources.add(new SearchSource("knowledge", "知识卡", "knowledge_notes", "title",
                "CAST(created_at AS DATE)", List.of("title", "content", "tag"), "work/mind"));
        sources.add(new SearchSource("learning", "学习主题", "learning_topics", "title",
                "CAST(created_at AS DATE)", List.of("title", "notes", "next_action"), "work/mind"));
        sources.add(new SearchSource("job", "求职", "job_applications", "company",
                "CAST(created_at AS DATE)", List.of("company", "role", "notes", "next_step"), "work/pipeline"));
        sources.add(new SearchSource("medical", "就诊", "medical_records", "COALESCE(disease_name, hospital)",
                "visit_date", List.of("disease_name", "hospital", "department", "doctor_name", "symptoms",
                "diagnosis", "notes"), "health/medical"));
        sources.add(new SearchSource("case", "病程", "medical_cases", "title",
                "COALESCE(start_date, CAST(created_at AS DATE))",
                List.of("title", "summary", "attention_notes", "primary_hospital"), "health/cases"));
        sources.add(new SearchSource("medication", "用药", "medication_plans", "drug_name",
                "COALESCE(start_date, CAST(created_at AS DATE))", List.of("drug_name", "notes", "timing_note"),
                "health/medications"));
        sources.add(new SearchSource("reminder", "提醒", "personal_reminders", "title",
                "COALESCE(remind_date, CAST(created_at AS DATE))", List.of("title", "content"), "reminders"));
        sources.add(new SearchSource("media", "书影音", "media_items", "title",
                "COALESCE(finish_date, CAST(created_at AS DATE))", List.of("title", "creator", "comment", "tags"),
                "life/media"));
        sources.add(new SearchSource("travel", "旅行", "travel_trips", "destination",
                "COALESCE(start_date, CAST(created_at AS DATE))", List.of("destination", "companions", "highlights"),
                "life/trips"));
        sources.add(new SearchSource("person", "人脉", "important_people", "name",
                "CAST(created_at AS DATE)", List.of("name", "preferences", "gift_notes", "notes"), "life/people"));
        // 证件：刻意不包含 doc_number（证件号不进搜索）
        sources.add(new SearchSource("document", "证件合同", "personal_documents", "title",
                "COALESCE(expiry_date, CAST(created_at AS DATE))", List.of("title", "issuer", "notes"),
                "finance/documents"));
        sources.add(new SearchSource("review", "复盘", "daily_reviews", "progress_note",
                "review_date", List.of("progress_note", "distraction_note"), "review/daily"));
    }

    /** 供后续模块（如记账）追加数据源。 */
    public void register(SearchSource source) {
        sources.removeIf(s -> s.key().equals(source.key()));
        sources.add(source);
    }

    public List<SearchSource> sources() {
        return List.copyOf(sources);
    }

    public SearchResult search(String q, Set<String> modules, Integer limitParam) {
        List<String> keywords = parseKeywords(q);
        int limit = limitParam == null ? DEFAULT_LIMIT : Math.min(Math.max(limitParam, 1), MAX_LIMIT);

        List<SearchGroup> groups = new ArrayList<>();
        int total = 0;
        for (SearchSource src : sources) {
            if (modules != null && !modules.isEmpty() && !modules.contains(src.key())) {
                continue;
            }
            SearchGroup group = queryOne(src, keywords, limit);
            if (group.count() > 0) {
                groups.add(group);
                total += group.count();
            }
        }
        return new SearchResult(total, groups);
    }

    private SearchGroup queryOne(SearchSource src, List<String> keywords, int limit) {
        List<Object> params = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        for (String kw : keywords) {
            String pattern = "%" + escapeLike(kw.toLowerCase(Locale.ROOT)) + "%";
            if (where.length() > 0) {
                where.append(" AND ");
            }
            where.append("(");
            for (int i = 0; i < src.searchCols().size(); i++) {
                if (i > 0) {
                    where.append(" OR ");
                }
                where.append("LOWER(").append(src.searchCols().get(i)).append(") LIKE ? ESCAPE '").append(ESC).append("'");
                params.add(pattern);
            }
            where.append(")");
        }

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + src.table() + " WHERE " + where, Integer.class, params.toArray());
        int cnt = count == null ? 0 : count;
        if (cnt == 0) {
            return new SearchGroup(src.key(), src.label(), 0, List.of());
        }

        String cols = String.join(", ", src.searchCols());
        String sql = "SELECT id, " + src.titleExpr() + " AS s_title, " + src.dateExpr() + " AS s_date, " + cols
                + " FROM " + src.table() + " WHERE " + where + " ORDER BY id DESC LIMIT " + limit;
        List<SearchItem> items = jdbc.query(sql, (rs, rowNum) -> {
            long id = rs.getLong("id");
            String title = rs.getString("s_title");
            Date date = rs.getDate("s_date");
            List<String> texts = new ArrayList<>();
            for (String c : src.searchCols()) {
                String v = rs.getString(c);
                if (v != null && !v.isBlank()) {
                    texts.add(v);
                }
            }
            return new SearchItem(
                    id,
                    truncate(title == null || title.isBlank() ? "(无标题)" : title, TITLE_MAX),
                    snippet(texts, keywords),
                    date == null ? null : date.toLocalDate().toString(),
                    src.linkPrefix() + "/" + id);
        }, params.toArray());
        return new SearchGroup(src.key(), src.label(), cnt, items);
    }

    static List<String> parseKeywords(String q) {
        if (q == null || q.isBlank()) {
            throw new IllegalArgumentException("搜索关键词不能为空");
        }
        List<String> keywords = java.util.Arrays.stream(q.trim().split("\\s+"))
                .filter(s -> !s.isBlank())
                .distinct()
                .collect(Collectors.toList());
        if (keywords.isEmpty()) {
            throw new IllegalArgumentException("搜索关键词不能为空");
        }
        if (keywords.stream().anyMatch(k -> k.length() > MAX_KEYWORD_LEN)) {
            throw new IllegalArgumentException("单个关键词不能超过 " + MAX_KEYWORD_LEN + " 个字符");
        }
        if (keywords.size() > MAX_KEYWORDS) {
            throw new IllegalArgumentException("关键词最多 " + MAX_KEYWORDS + " 个");
        }
        return keywords;
    }

    /** 转义 LIKE 通配符（! % _）。 */
    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    static String snippet(List<String> texts, List<String> keywords) {
        if (texts.isEmpty()) {
            return "";
        }
        for (String text : texts) {
            String lower = text.toLowerCase(Locale.ROOT);
            for (String kw : keywords) {
                int idx = lower.indexOf(kw.toLowerCase(Locale.ROOT));
                if (idx >= 0) {
                    int start = Math.max(0, idx - SNIPPET_RADIUS);
                    int end = Math.min(text.length(), idx + kw.length() + SNIPPET_RADIUS);
                    return (start > 0 ? "…" : "") + text.substring(start, end).replace('\n', ' ')
                            + (end < text.length() ? "…" : "");
                }
            }
        }
        return truncate(texts.get(0).replace('\n', ' '), SNIPPET_RADIUS * 2);
    }

    private static String truncate(String s, int max) {
        String t = s.replace('\n', ' ');
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    public record SearchItem(long id, String title, String snippet, String date, String link) {
    }

    public record SearchGroup(String module, String label, int count, List<SearchItem> items) {
    }

    public record SearchResult(int total, List<SearchGroup> groups) {
    }
}
