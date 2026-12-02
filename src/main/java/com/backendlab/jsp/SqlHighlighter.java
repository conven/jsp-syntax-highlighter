package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;

import java.util.Locale;
import java.util.Set;

/**
 * A small SQL tokenizer for MyBatis / iBatis mapper statements in IDEs without SQL support.
 * <p>
 * Colors keywords, functions, strings, numbers, comments and MyBatis parameters: {@code #{...}} (bound parameter)
 * and {@code ${...}} (text substitution, pasted into the SQL as-is). Masked characters (CDATA markers) are skipped.
 */
final class SqlHighlighter {

    static final Set<String> KEYWORDS = Set.of(
            // statements and clauses
            "select", "from", "where", "and", "or", "not", "insert", "into", "values", "value", "update", "set",
            "delete", "merge", "using", "matched", "join", "inner", "left", "right", "full", "outer", "cross",
            "natural", "on", "group", "by", "order", "having", "limit", "offset", "fetch", "first", "next", "rows",
            "row", "only", "top", "union", "all", "intersect", "except", "minus", "distinct", "as", "asc", "desc",
            "case", "when", "then", "else", "end", "in", "exists", "between", "like", "ilike", "escape", "is", "null",
            "true", "false", "with", "recursive", "returning", "duplicate", "key", "ignore", "replace", "conflict",
            "do", "nothing", "over", "partition", "window", "for", "share", "nowait", "skip", "locked", "lateral",
            "any", "some", "interval", "unknown", "default", "connect", "start", "prior", "nulls", "last",
            // DDL and types
            "create", "alter", "drop", "truncate", "table", "view", "index", "unique", "primary", "foreign",
            "references", "constraint", "check", "column", "add", "modify", "rename", "to", "if", "temporary",
            "sequence", "trigger", "procedure", "function", "begin", "commit", "rollback", "call", "exec", "execute",
            "int", "integer", "bigint", "smallint", "tinyint", "decimal", "numeric", "float", "double", "real",
            "char", "varchar", "varchar2", "nvarchar", "text", "clob", "blob", "date", "time", "timestamp",
            "datetime", "boolean", "binary", "varbinary", "json", "auto_increment", "unsigned");

    private final CharSequence text;
    private final int end;
    private final boolean[] mask;
    private final HighlightSink sink;
    private int pos;

    private SqlHighlighter(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        this.text = text;
        this.pos = start;
        this.end = Math.min(end, text.length());
        this.mask = mask;
        this.sink = sink;
    }

    static void highlight(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        new SqlHighlighter(text, start, end, mask, sink).scan();
    }

    private void scan() {
        while (pos < end) {
            if (masked(pos)) {
                pos++;
                continue;
            }
            char c = text.charAt(pos);
            char next = charAt(pos + 1);
            if ((c == '#' || c == '$') && next == '{') {
                parameter(c);
            } else if (c == '-' && next == '-') {
                int s = pos;
                while (pos < end && text.charAt(pos) != '\n') {
                    pos++;
                }
                emit(s, pos, JspHighlightColors.SQL_COMMENT);
            } else if (c == '/' && next == '*') {
                int s = pos;
                pos += 2;
                while (pos < end && !(text.charAt(pos) == '*' && charAt(pos + 1) == '/')) {
                    pos++;
                }
                pos = Math.min(pos + 2, end);
                emit(s, pos, JspHighlightColors.SQL_COMMENT);
            } else if (c == '\'') {
                string();
            } else if (c == '&') {
                entity();
            } else if (isDigit(c) || (c == '.' && isDigit(next))) {
                number();
            } else if (Character.isLetter(c) || c == '_') {
                word();
            } else {
                pos++;
            }
        }
    }

    /** {@code #{name, jdbcType=VARCHAR}} or {@code ${column}} */
    private void parameter(char kind) {
        int s = pos;
        pos += 2;
        while (pos < end && text.charAt(pos) != '}' && text.charAt(pos) != '\n') {
            pos++;
        }
        if (pos < end && text.charAt(pos) == '}') {
            pos++;
        }
        emit(s, pos, kind == '#' ? JspHighlightColors.SQL_PARAMETER : JspHighlightColors.SQL_SUBSTITUTION);
    }

    /** 'text', with '' as an escaped quote; MyBatis parameters inside keep their own color. */
    private void string() {
        int s = pos++;
        while (pos < end) {
            char c = text.charAt(pos);
            if (c == '\'' && charAt(pos + 1) == '\'') {
                pos += 2;
            } else if (c == '\'') {
                pos++;
                break;
            } else if ((c == '#' || c == '$') && charAt(pos + 1) == '{') {
                emit(s, pos, JspHighlightColors.SQL_STRING);
                parameter(c);
                s = pos;
            } else {
                pos++;
            }
        }
        emit(s, pos, JspHighlightColors.SQL_STRING);
    }

    /** XML entities in SQL: {@code &lt;} {@code &gt;} {@code &amp;} — leave them to the XML highlighter. */
    private void entity() {
        int p = pos + 1;
        while (p < end && p - pos < 10 && (Character.isLetterOrDigit(text.charAt(p)) || text.charAt(p) == '#')) {
            p++;
        }
        pos = p < end && text.charAt(p) == ';' ? p + 1 : pos + 1;
    }

    private void number() {
        int s = pos;
        while (pos < end && (isDigit(text.charAt(pos)) || text.charAt(pos) == '.')) {
            pos++;
        }
        if (pos < end && Character.isLetter(text.charAt(pos))) {
            while (pos < end && Character.isLetterOrDigit(text.charAt(pos))) {
                pos++;                  // part of an identifier like 1st_col: not a number
            }
            return;
        }
        emit(s, pos, JspHighlightColors.SQL_NUMBER);
    }

    private void word() {
        int s = pos;
        while (pos < end && !masked(pos) && (Character.isLetterOrDigit(text.charAt(pos)) || text.charAt(pos) == '_')) {
            pos++;
        }
        boolean qualified = s > 0 && text.charAt(s - 1) == '.';   // alias.column
        String word = text.subSequence(s, pos).toString().toLowerCase(Locale.ROOT);
        int p = pos;
        while (p < end && (text.charAt(p) == ' ' || text.charAt(p) == '\t')) {
            p++;
        }
        boolean call = p < end && text.charAt(p) == '(';
        if (!qualified && KEYWORDS.contains(word) && !(call && isTypeOrFunctionLike(word))) {
            emit(s, pos, JspHighlightColors.SQL_KEYWORD);
        } else if (call && !qualified) {
            emit(s, pos, JspHighlightColors.SQL_FUNCTION);
        }
    }

    /** Words that are keywords on their own but functions when called: {@code date(x)}, {@code replace(a, b, c)} */
    private static boolean isTypeOrFunctionLike(String word) {
        return switch (word) {
            case "date", "time", "timestamp", "replace", "left", "right", "if", "json", "char" -> true;
            default -> false;
        };
    }

    private void emit(int start, int stop, TextAttributesKey key) {
        if (stop > start) {
            HighlightSink.emitUnmasked(sink, mask, start, Math.min(stop, end), key);
        }
    }

    private boolean masked(int i) {
        return mask != null && i < mask.length && mask[i];
    }

    private char charAt(int i) {
        return i >= 0 && i < end ? text.charAt(i) : '\0';
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
