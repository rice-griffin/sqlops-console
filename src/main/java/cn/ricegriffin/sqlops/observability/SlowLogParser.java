package cn.ricegriffin.sqlops.observability;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MySQL Slow Log 解析器。
 * 把日志里的 # Time / # User@Host / # Query_time 头与后续 SQL 正文拼成一条记录，
 * 再把字面量归一化成指纹，供 TopN 聚合使用。
 */
public final class SlowLogParser {

    private static final Pattern NUMBER_AFTER_KEY = Pattern.compile("%s\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern USER_HOST = Pattern.compile("^#\\s*User@Host:\\s*(\\S+)");
    private static final Pattern STRING_LITERAL = Pattern.compile("'(?:[^']|'')*'");
    private static final Pattern NUMBER_LITERAL = Pattern.compile("\\b[0-9]+(?:\\.[0-9]+)?\\b");

    private SlowLogParser() {
    }

    public static List<SlowQuery> parse(String content) {
        List<SlowQuery> queries = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return queries;
        }

        String occurTime = "";
        String user = "";
        double queryTime = 0;
        double lockTime = 0;
        long rowsSent = 0;
        long rowsExamined = 0;
        StringBuilder sql = new StringBuilder();

        for (String rawLine : content.split("\\R")) {
            String line = rawLine.trim();
            if (line.startsWith("# Time:")) {
                addIfValid(queries, occurTime, user, queryTime, lockTime, rowsSent, rowsExamined, sql);
                occurTime = line.substring("# Time:".length()).trim();
                user = "";
                queryTime = 0;
                lockTime = 0;
                rowsSent = 0;
                rowsExamined = 0;
                sql.setLength(0);
            } else if (line.startsWith("# User@Host:")) {
                Matcher matcher = USER_HOST.matcher(line);
                user = matcher.find() ? matcher.group(1) : "";
            } else if (line.startsWith("# Query_time:")) {
                queryTime = readNumber(line, "Query_time");
                lockTime = readNumber(line, "Lock_time");
                rowsSent = (long) readNumber(line, "Rows_sent");
                rowsExamined = (long) readNumber(line, "Rows_examined");
            } else if (line.startsWith("#")) {
                // 其它头部信息（如 # Rows_affected、# Bytes_sent）暂不参与聚合
            } else if (line.toUpperCase(Locale.ROOT).startsWith("SET ")
                    || line.toUpperCase(Locale.ROOT).startsWith("USE ")
                    || line.isEmpty()) {
                // 会话上下文语句不属于查询本身
            } else {
                if (sql.length() > 0) {
                    sql.append(' ');
                }
                sql.append(line);
            }
        }
        addIfValid(queries, occurTime, user, queryTime, lockTime, rowsSent, rowsExamined, sql);
        return queries;
    }

    public static List<SlowQuery> parseFile(Path path) throws java.io.IOException {
        return parse(Files.readString(path));
    }

    /** 去字面量、折叠空白、统一大写，得到可聚合的 SQL 指纹。 */
    public static String fingerprint(String sql) {
        if (sql == null) {
            return "";
        }
        String normalized = STRING_LITERAL.matcher(sql).replaceAll("?");
        normalized = NUMBER_LITERAL.matcher(normalized).replaceAll("?");
        return normalized.replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
    }

    /** 按指纹聚合，按总耗时倒序返回前 limit 条。 */
    public static List<SlowQueryStat> summarize(List<SlowQuery> queries, int limit) {
        Map<String, List<SlowQuery>> grouped = new LinkedHashMap<>();
        for (SlowQuery query : queries) {
            grouped.computeIfAbsent(query.fingerprint(), key -> new ArrayList<>()).add(query);
        }
        List<SlowQueryStat> stats = new ArrayList<>();
        for (Map.Entry<String, List<SlowQuery>> entry : grouped.entrySet()) {
            List<SlowQuery> group = entry.getValue();
            double totalMs = group.stream().mapToDouble(q -> q.queryTimeSec() * 1000).sum();
            long maxExamined = group.stream().mapToLong(SlowQuery::rowsExamined).max().orElse(0L);
            stats.add(new SlowQueryStat(
                    entry.getKey(),
                    group.size(),
                    totalMs,
                    totalMs / group.size(),
                    maxExamined,
                    group.get(0).sqlText()));
        }
        stats.sort(Comparator.comparingDouble(SlowQueryStat::totalTimeMs).reversed());
        return stats.size() <= limit ? stats : stats.subList(0, Math.max(limit, 0));
    }

    private static void addIfValid(List<SlowQuery> target, String occurTime, String user,
                                   double queryTime, double lockTime, long rowsSent,
                                   long rowsExamined, StringBuilder sql) {
        if (sql.toString().isBlank()) {
            return;
        }
        String sqlText = sql.toString().trim();
        target.add(new SlowQuery(occurTime, user, queryTime, lockTime, rowsSent,
                rowsExamined, sqlText, fingerprint(sqlText)));
    }

    private static double readNumber(String line, String key) {
        Pattern pattern = Pattern.compile(String.format(NUMBER_AFTER_KEY.pattern(), Pattern.quote(key)),
                Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(line);
        if (matcher.find()) {
            try {
                return Double.parseDouble(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }
}
