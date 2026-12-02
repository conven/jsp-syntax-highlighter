package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;

import java.util.Locale;
import java.util.Set;

/**
 * A small CSS tokenizer for IDEs without the CSS plugin (IntelliJ IDEA Community).
 * <p>
 * Understands rules, at-rules (with nested rule lists for {@code @media}, {@code @supports}, keyframes ...),
 * CSS nesting, and colors selectors (tag / .class / #id / :pseudo / [attribute]), property names,
 * numbers with units, hex colors, functions, {@code url(...)}, strings, {@code !important} and comments.
 * Characters marked in the mask (JSP scriptlets, EL, JSP comments) are skipped.
 */
final class CssHighlighter {

    /** At-rules whose block contains rules rather than declarations. */
    private static final Set<String> RULE_LIST_AT_RULES = Set.of(
            "media", "supports", "container", "layer", "document", "-moz-document", "scope", "starting-style");

    private final CharSequence text;
    private final int end;
    private final boolean[] mask;
    private final HighlightSink sink;
    private int pos;

    private CssHighlighter(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        this.text = text;
        this.pos = start;
        this.end = Math.min(end, text.length());
        this.mask = mask;
        this.sink = sink;
    }

    /** A style sheet: the content of a {@code <style>} element. */
    static void stylesheet(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        CssHighlighter h = new CssHighlighter(text, start, end, mask, sink);
        while (h.pos < h.end) {
            h.ruleList();
            if (h.pos < h.end) {
                h.pos++;                    // stray '}'
            }
        }
    }

    /** A declaration list: the value of a {@code style="..."} attribute. */
    static void declarations(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        CssHighlighter h = new CssHighlighter(text, start, end, mask, sink);
        while (h.pos < h.end) {
            h.declarationList();
            if (h.pos < h.end) {
                h.pos++;
            }
        }
    }

    // ------------------------------------------------------------------ structure

    /** Rules until end of input or an unbalanced '}' (left unconsumed). */
    private void ruleList() {
        while (true) {
            skipBlanksAndComments();
            if (pos >= end || text.charAt(pos) == '}') {
                return;
            }
            rule();
        }
    }

    /** A qualified rule or an at-rule starting at {@code pos}. */
    private void rule() {
        if (text.charAt(pos) == '@') {
            atRule();
            return;
        }
        int stop = findStop(pos);
        selector(pos, stop);
        pos = stop;
        if (pos < end && text.charAt(pos) == '{') {
            pos++;
            declarationList();
            consume('}');
        } else if (pos < end && text.charAt(pos) == ';') {
            pos++;
        }
    }

    private void atRule() {
        int s = pos++;
        while (pos < end && isNameChar(text.charAt(pos))) {
            pos++;
        }
        emit(s, pos, JspHighlightColors.CSS_AT_RULE);
        String name = text.subSequence(s + 1, pos).toString().toLowerCase(Locale.ROOT);
        int stop = findStop(pos);
        values(pos, stop);
        pos = stop;
        if (pos < end && text.charAt(pos) == '{') {
            pos++;
            if (RULE_LIST_AT_RULES.contains(name) || name.endsWith("keyframes")) {
                ruleList();
            } else {
                declarationList();
            }
            consume('}');
        } else if (pos < end && text.charAt(pos) == ';') {
            pos++;
        }
    }

    /** Declarations (and nested rules) until end of input or an unbalanced '}' (left unconsumed). */
    private void declarationList() {
        while (true) {
            skipBlanksAndComments();
            if (pos >= end || text.charAt(pos) == '}') {
                return;
            }
            char c = text.charAt(pos);
            if (c == ';') {
                pos++;
                continue;
            }
            int stop = findStop(pos);
            if (c == '@' || (stop < end && text.charAt(stop) == '{')) {
                rule();                     // nested rule (CSS nesting) or at-rule
                continue;
            }
            declaration(stop);
            pos = stop;
        }
    }

    private void declaration(int stop) {
        int colon = -1;
        for (int i = pos; i < stop; i++) {
            if (text.charAt(i) == ':' && !masked(i)) {
                colon = i;
                break;
            }
        }
        if (colon < 0) {
            values(pos, stop);
            return;
        }
        int nameEnd = colon;
        while (nameEnd > pos && Character.isWhitespace(text.charAt(nameEnd - 1))) {
            nameEnd--;
        }
        emit(pos, nameEnd, JspHighlightColors.CSS_PROPERTY);
        values(colon + 1, stop);
    }

    // ------------------------------------------------------------------ selectors and values

    private void selector(int from, int stop) {
        int p = from;
        while (p < stop) {
            if (masked(p)) {
                p++;
                continue;
            }
            char c = text.charAt(p);
            char next = charAt(p + 1);
            if (c == '/' && next == '*') {
                p = comment(p, stop);
            } else if (c == '"' || c == '\'') {
                p = string(p, stop);
            } else if ((c == '.' || c == '#') && isNameStart(next)) {
                int e = name(p + 1, stop);
                emit(p, e, c == '.' ? JspHighlightColors.CSS_CLASS : JspHighlightColors.CSS_ID);
                p = e;
            } else if (c == ':') {
                int s = p;
                p += next == ':' ? 2 : 1;
                int e = name(p, stop);
                emit(s, e, JspHighlightColors.CSS_PSEUDO);
                p = e;
            } else if (c == '[') {
                int e = name(skipSpaces(p + 1, stop), stop);
                int s = skipSpaces(p + 1, stop);
                emit(s, e, JspHighlightColors.CSS_ATTRIBUTE);
                p = Math.max(e, p + 1);
            } else if (isDigit(c)) {
                p = number(p, stop);        // keyframe selectors: 50%
            } else if (isNameStart(c)) {
                int e = name(p, stop);
                emit(p, e, JspHighlightColors.CSS_SELECTOR);
                p = e;
            } else {
                p++;
            }
        }
    }

    private void values(int from, int stop) {
        int p = from;
        while (p < stop) {
            if (masked(p)) {
                p++;
                continue;
            }
            char c = text.charAt(p);
            char next = charAt(p + 1);
            if (c == '/' && next == '*') {
                p = comment(p, stop);
            } else if (c == '"' || c == '\'') {
                p = string(p, stop);
            } else if (c == '#' && isHexDigit(next)) {
                int e = p + 1;
                while (e < stop && isNameChar(text.charAt(e))) {
                    e++;
                }
                emit(p, e, JspHighlightColors.CSS_COLOR);
                p = e;
            } else if (c == '!' && startsWithIgnoreCase(skipSpaces(p + 1, stop), "important")) {
                int e = skipSpaces(p + 1, stop) + "important".length();
                emit(p, e, JspHighlightColors.CSS_IMPORTANT);
                p = e;
            } else if (isDigit(c) || (c == '.' && isDigit(next))
                    || ((c == '-' || c == '+') && (isDigit(next) || (next == '.' && isDigit(charAt(p + 2))))
                    && !isNameChar(charAt(p - 1)))) {
                p = number(p, stop);
            } else if (isNameStart(c) || (c == '-' && (isNameStart(next) || next == '-'))) {
                int e = name(p, stop);
                String word = text.subSequence(p, e).toString();
                if (charAt(e) == '(') {
                    emit(p, e, JspHighlightColors.CSS_FUNCTION);
                    p = "url".equalsIgnoreCase(word) ? url(e + 1, stop) : e + 1;
                } else {
                    emit(p, e, word.startsWith("--") ? JspHighlightColors.CSS_PROPERTY : JspHighlightColors.CSS_VALUE);
                    p = e;
                }
            } else {
                p++;
            }
        }
    }

    /** Unquoted {@code url(...)} content is a string. */
    private int url(int from, int stop) {
        int p = skipSpaces(from, stop);
        if (p < stop && (text.charAt(p) == '"' || text.charAt(p) == '\'')) {
            return p;                       // quoted: handled as a normal string
        }
        int e = p;
        while (e < stop && text.charAt(e) != ')') {
            e++;
        }
        emit(p, e, JspHighlightColors.CSS_STRING);
        return e;
    }

    private int number(int p, int stop) {
        int s = p;
        if (text.charAt(p) == '-' || text.charAt(p) == '+') {
            p++;
        }
        while (p < stop && (isDigit(text.charAt(p)) || text.charAt(p) == '.')) {
            p++;
        }
        if (p < stop && (text.charAt(p) == 'e' || text.charAt(p) == 'E') && isDigit(charAt(p + 1))) {
            p++;
            while (p < stop && isDigit(text.charAt(p))) {
                p++;
            }
        }
        if (p < stop && text.charAt(p) == '%') {
            p++;
        } else {
            while (p < stop && Character.isLetter(text.charAt(p))) {
                p++;                        // unit: px, em, rem, vh, s, deg ...
            }
        }
        emit(s, p, JspHighlightColors.CSS_NUMBER);
        return p;
    }

    private int string(int p, int stop) {
        char quote = text.charAt(p);
        int s = p++;
        while (p < stop) {
            char c = text.charAt(p);
            if (c == '\\') {
                p += 2;
                continue;
            }
            p++;
            if (c == quote || c == '\n') {
                break;
            }
        }
        p = Math.min(p, stop);
        emit(s, p, JspHighlightColors.CSS_STRING);
        return p;
    }

    private int comment(int p, int stop) {
        int close = indexOf("*/", p + 2, stop);
        int e = close < 0 ? stop : close + 2;
        emit(p, e, JspHighlightColors.CSS_COMMENT);
        return e;
    }

    private int name(int p, int stop) {
        while (p < stop && !masked(p) && isNameChar(text.charAt(p))) {
            p++;
        }
        return p;
    }

    // ------------------------------------------------------------------ helpers

    /** Position of the first '{', ';' or '}' outside strings, comments, parentheses and masked text. */
    private int findStop(int p) {
        int parens = 0;
        while (p < end) {
            if (masked(p)) {
                p++;
                continue;
            }
            char c = text.charAt(p);
            if (c == '/' && charAt(p + 1) == '*') {
                int close = indexOf("*/", p + 2, end);
                p = close < 0 ? end : close + 2;
                continue;
            }
            if (c == '"' || c == '\'') {
                p++;
                while (p < end && text.charAt(p) != c && text.charAt(p) != '\n') {
                    p += text.charAt(p) == '\\' ? 2 : 1;
                }
                p++;
                continue;
            }
            if (c == '(') {
                parens++;
            } else if (c == ')' && parens > 0) {
                parens--;
            } else if (parens == 0 && (c == '{' || c == ';' || c == '}')) {
                return p;
            }
            p++;
        }
        return end;
    }

    private void skipBlanksAndComments() {
        while (pos < end) {
            char c = text.charAt(pos);
            if (Character.isWhitespace(c) || masked(pos)) {
                pos++;
            } else if (c == '/' && charAt(pos + 1) == '*') {
                pos = comment(pos, end);
            } else if (text.subSequence(pos, Math.min(pos + 4, end)).toString().equals("<!--")) {
                pos += 4;                   // legacy comment hiding inside <style>
            } else if (text.subSequence(pos, Math.min(pos + 3, end)).toString().equals("-->")) {
                pos += 3;
            } else {
                return;
            }
        }
    }

    private void consume(char c) {
        if (pos < end && text.charAt(pos) == c) {
            pos++;
        }
    }

    private void emit(int start, int stop, TextAttributesKey key) {
        if (stop > start) {
            HighlightSink.emitUnmasked(sink, mask, start, Math.min(stop, end), key);
        }
    }

    private boolean masked(int i) {
        return mask != null && i >= 0 && i < mask.length && mask[i];
    }

    private char charAt(int i) {
        return i >= 0 && i < end ? text.charAt(i) : '\0';
    }

    private int skipSpaces(int p, int stop) {
        while (p < stop && Character.isWhitespace(text.charAt(p))) {
            p++;
        }
        return p;
    }

    private int indexOf(String s, int from, int stop) {
        outer:
        for (int i = from; i + s.length() <= stop; i++) {
            for (int k = 0; k < s.length(); k++) {
                if (text.charAt(i + k) != s.charAt(k)) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private boolean startsWithIgnoreCase(int p, String word) {
        return p + word.length() <= end && text.subSequence(p, p + word.length()).toString().equalsIgnoreCase(word);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isHexDigit(char c) {
        return Character.digit(c, 16) >= 0;
    }

    private static boolean isNameStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '-' || c == '_';
    }
}
