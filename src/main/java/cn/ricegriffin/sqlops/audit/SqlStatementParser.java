package cn.ricegriffin.sqlops.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL 语句解析工具。只做审核所需的轻量词法分析：
 * 去注释、拆多语句、识别类型、提取目标表与新增列名。
 * 不依赖任何第三方 Parser，也不依赖 Spring 容器，便于单独测试。
 */
public final class SqlStatementParser {

    private static final Pattern LINE_COMMENT = Pattern.compile("(?m)--[^\\n]*");
    private static final Pattern BLOCK_COMMENT = Pattern.compile("(?s)/\\*.*?\\*/");
    private static final Pattern WHERE = Pattern.compile("(?i)\\bWHERE\\b");
    private static final Pattern LIMIT = Pattern.compile("(?i)\\bLIMIT\\b");
    private static final Pattern COMMENT_HINT = Pattern.compile("(?i)\\bCOMMENT\\b");
    private static final Pattern ADD_COLUMN = Pattern.compile(
            "(?i)\\bADD\\s+(?:COLUMN\\s+)?[`\"]?([A-Za-z_][A-Za-z0-9_$]*)");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_$]*");
    private static final Pattern SNAKE_CASE = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Set<String> SKIP_TOKENS = Set.of("IF", "NOT", "EXISTS", "ONLY");

    private SqlStatementParser() {
    }

    /** 去掉行注释、块注释、结尾分号，并把连续空白折叠为单个空格。 */
    public static String normalize(String sql) {
        if (sql == null) {
            return "";
        }
        String cleaned = LINE_COMMENT.matcher(sql).replaceAll("");
        cleaned = BLOCK_COMMENT.matcher(cleaned).replaceAll("");
        cleaned = cleaned.trim();
        while (cleaned.endsWith(";")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        return cleaned.replaceAll("\\s+", " ").trim();
    }

    /** 按分号拆分语句，跳过字符串字面量与反引号内的分号。 */
    public static List<String> splitStatements(String sql) {
        String cleaned = normalize(sql);
        if (cleaned.isEmpty()) {
            return List.of();
        }
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean inBacktick = false;
        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (c == '\'' && !inDoubleQuote && !inBacktick) {
                inSingleQuote = !inSingleQuote;
            } else if (c == '"' && !inSingleQuote && !inBacktick) {
                inDoubleQuote = !inDoubleQuote;
            } else if (c == '`' && !inSingleQuote && !inDoubleQuote) {
                inBacktick = !inBacktick;
            }
            if (c == ';' && !inSingleQuote && !inDoubleQuote && !inBacktick) {
                String part = current.toString().trim();
                if (!part.isEmpty()) {
                    parts.add(part);
                }
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            parts.add(tail);
        }
        return parts;
    }

    public static SqlType detect(String statement) {
        String normalized = normalize(statement);
        Matcher matcher = IDENTIFIER.matcher(normalized);
        if (!matcher.find()) {
            return SqlType.OTHER;
        }
        String verb = matcher.group().toUpperCase(Locale.ROOT);
        return switch (verb) {
            case "SELECT", "WITH", "SHOW", "EXPLAIN" -> SqlType.SELECT;
            case "INSERT", "REPLACE" -> SqlType.INSERT;
            case "UPDATE" -> SqlType.UPDATE;
            case "DELETE" -> SqlType.DELETE;
            case "CREATE", "ALTER", "DROP", "TRUNCATE", "RENAME" -> SqlType.DDL;
            default -> SqlType.OTHER;
        };
    }

    /** 提取语句操作的目标表名，支持 db.table 与反引号写法。 */
    public static String extractTable(String statement) {
        String normalized = normalize(statement);
        String[] tokens = normalized.split("\\s+");
        return switch (detect(normalized)) {
            case UPDATE -> cleanIdentifier(tokenAt(tokens, 1));
            case INSERT -> cleanIdentifier(nextNonKeyword(tokens, "INTO"));
            case DELETE, SELECT -> cleanIdentifier(nextNonKeyword(tokens, "FROM"));
            case DDL -> cleanIdentifier(nextNonKeyword(tokens, "TABLE"));
            default -> "";
        };
    }

    /** ALTER TABLE ... ADD COLUMN 中新列的名字，非 ADD 语句返回空串。 */
    public static String extractAddedColumn(String statement) {
        Matcher matcher = ADD_COLUMN.matcher(normalize(statement));
        return matcher.find() ? matcher.group(1) : "";
    }

    public static boolean hasWhere(String statement) {
        return WHERE.matcher(normalize(statement)).find();
    }

    public static boolean hasLimit(String statement) {
        return LIMIT.matcher(normalize(statement)).find();
    }

    public static boolean hasComment(String statement) {
        return COMMENT_HINT.matcher(normalize(statement)).find();
    }

    public static boolean isSnakeCase(String identifier) {
        return identifier != null && SNAKE_CASE.matcher(identifier).matches();
    }

    private static String tokenAt(String[] tokens, int index) {
        return index >= 0 && index < tokens.length ? tokens[index] : "";
    }

    private static String nextNonKeyword(String[] tokens, String keyword) {
        for (int i = 0; i < tokens.length - 1; i++) {
            if (tokens[i].equalsIgnoreCase(keyword)) {
                for (int j = i + 1; j < tokens.length; j++) {
                    if (!SKIP_TOKENS.contains(tokens[j].toUpperCase(Locale.ROOT))) {
                        return tokens[j];
                    }
                }
                return "";
            }
        }
        return "";
    }

    private static String cleanIdentifier(String token) {
        if (token == null || token.isBlank()) {
            return "";
        }
        String value = token.replace("`", "").replace("\"", "").replace("'", "").trim();
        int dot = value.lastIndexOf('.');
        if (dot >= 0) {
            value = value.substring(dot + 1);
        }
        int paren = value.indexOf('(');
        if (paren >= 0) {
            value = value.substring(0, paren);
        }
        Matcher matcher = IDENTIFIER.matcher(value);
        return matcher.find() ? matcher.group() : "";
    }
}
