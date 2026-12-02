package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;

import java.util.Set;

/**
 * A small JavaScript tokenizer for IDEs without a JavaScript plugin (IntelliJ IDEA Community).
 * <p>
 * Colors comments, strings (with escapes), template literals and their {@code ${...}} parts, regular expressions,
 * numbers, keywords, well-known globals, function / class declarations, calls, properties and object-literal keys.
 * Characters marked in the mask (JSP scriptlets, EL, JSP comments) are skipped and treated as an opaque value.
 */
final class JsHighlighter {

    static final Set<String> KEYWORDS = Set.of(
            "var", "let", "const", "function", "return", "if", "else", "for", "while", "do", "switch", "case",
            "break", "continue", "new", "this", "typeof", "instanceof", "try", "catch", "finally", "throw",
            "class", "extends", "super", "import", "export", "default", "async", "await", "yield", "of", "in",
            "void", "delete", "debugger", "with", "static",
            "true", "false", "null", "undefined", "NaN", "Infinity");

    /** After these keywords a '/' starts a regular expression, not a division. */
    private static final Set<String> EXPRESSION_KEYWORDS = Set.of(
            "return", "typeof", "instanceof", "in", "of", "new", "delete", "void", "throw", "case", "do", "else",
            "yield", "await");

    static final Set<String> GLOBALS = Set.of(
            "window", "document", "console", "JSON", "Math", "Object", "Array", "String", "Number", "Boolean",
            "Promise", "Date", "RegExp", "Error", "Map", "Set", "Symbol", "location", "navigator", "history",
            "localStorage", "sessionStorage", "fetch", "setTimeout", "setInterval", "clearTimeout",
            "clearInterval", "alert", "confirm", "prompt", "parseInt", "parseFloat", "isNaN", "encodeURIComponent",
            "decodeURIComponent", "jQuery", "$", "arguments", "event", "FormData", "URLSearchParams", "XMLHttpRequest");

    private final CharSequence text;
    private final int end;
    private final boolean[] mask;
    private final HighlightSink sink;

    private int pos;
    /** True when a '/' at this point would start a regular expression. */
    private boolean regexAllowed = true;
    /** Last significant punctuation character, 0 if the previous token was not punctuation. */
    private char prevPunct;
    /** "function" or "class" when the next identifier is the declared name. */
    private String pendingDeclaration;

    private JsHighlighter(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        this.text = text;
        this.pos = start;
        this.end = Math.min(end, text.length());
        this.mask = mask;
        this.sink = sink;
    }

    static void highlight(CharSequence text, int start, int end, boolean[] mask, HighlightSink sink) {
        new JsHighlighter(text, start, end, mask, sink).scan(false);
    }

    // ------------------------------------------------------------------ scanning

    /** Scans code; inside a template interpolation it stops at the unbalanced '}' (left unconsumed). */
    private void scan(boolean interpolation) {
        int depth = 0;
        while (pos < end) {
            if (masked(pos)) {
                while (pos < end && masked(pos)) {
                    pos++;
                }
                valueSeen();
                continue;
            }
            char c = text.charAt(pos);
            char next = charAt(pos + 1);
            if (Character.isWhitespace(c)) {
                pos++;
            } else if (c == '/' && next == '/') {
                int s = pos;
                while (pos < end && text.charAt(pos) != '\n') {
                    pos++;
                }
                emit(s, pos, JspHighlightColors.JS_COMMENT);
            } else if (c == '/' && next == '*') {
                int s = pos;
                int close = indexOf("*/", pos + 2);
                pos = close < 0 ? end : close + 2;
                emit(s, pos, JspHighlightColors.JS_COMMENT);
            } else if (c == '\'' || c == '"') {
                string(c);
                valueSeen();
            } else if (c == '`') {
                template();
                valueSeen();
            } else if (isDigit(c) || (c == '.' && isDigit(next))) {
                number();
                valueSeen();
            } else if (isIdentifierStart(c)) {
                identifier();
            } else if (c == '/' && regexAllowed && regex()) {
                valueSeen();
            } else {
                if (interpolation) {
                    if (c == '{') {
                        depth++;
                    } else if (c == '}') {
                        if (depth == 0) {
                            return;
                        }
                        depth--;
                    }
                }
                punctuation(c, next);
            }
        }
    }

    private void punctuation(char c, char next) {
        if (c == '.' && next == '.' && charAt(pos + 2) == '.') {
            pos += 3;                       // spread: what follows is a value, not a property
            prevPunct = ',';
            regexAllowed = true;
            return;
        }
        if (c == '?' && next == '.' && !isDigit(charAt(pos + 2))) {
            pos += 2;                       // optional chaining behaves like '.'
            prevPunct = '.';
            regexAllowed = false;
            return;
        }
        pos++;
        prevPunct = c;
        regexAllowed = c != ')' && c != ']' && c != '}';
        if (c != '*') {                     // function* name()
            pendingDeclaration = null;
        }
    }

    private void valueSeen() {
        regexAllowed = false;
        prevPunct = 0;
        pendingDeclaration = null;
    }

    private void string(char quote) {
        int s = pos++;
        while (pos < end) {
            if (masked(pos)) {
                pos++;
                continue;
            }
            char c = text.charAt(pos);
            if (c == '\\') {
                emit(s, pos, JspHighlightColors.JS_STRING);
                s = escape();
                continue;
            }
            if (c == quote) {
                pos++;
                break;
            }
            if (c == '\n') {
                break;
            }
            pos++;
        }
        emit(s, pos, JspHighlightColors.JS_STRING);
    }

    private void template() {
        int s = pos++;
        while (pos < end) {
            if (masked(pos)) {
                pos++;
                continue;
            }
            char c = text.charAt(pos);
            // In JSP, `${x}` would be evaluated on the server as EL (and is masked);
            // `\${x}` is how a page sends a real JavaScript interpolation to the browser.
            int open = c == '$' && charAt(pos + 1) == '{' ? 2
                    : c == '\\' && charAt(pos + 1) == '$' && charAt(pos + 2) == '{' ? 3 : 0;
            if (open > 0) {
                emit(s, pos, JspHighlightColors.JS_STRING);
                emit(pos, pos + open, JspHighlightColors.JS_INTERPOLATION);
                pos += open;
                regexAllowed = true;
                prevPunct = '{';
                scan(true);
                if (pos < end && text.charAt(pos) == '}') {
                    emit(pos, pos + 1, JspHighlightColors.JS_INTERPOLATION);
                    pos++;
                }
                s = pos;
                continue;
            }
            if (c == '\\') {
                emit(s, pos, JspHighlightColors.JS_STRING);
                s = escape();
                continue;
            }
            if (c == '`') {
                pos++;
                break;
            }
            pos++;
        }
        emit(s, pos, JspHighlightColors.JS_STRING);
    }

    /** Consumes an escape sequence at {@code pos} (a backslash) and returns the new position. */
    private int escape() {
        int s = pos;
        pos += 2;
        char kind = charAt(s + 1);
        if (kind == 'u' && charAt(pos) == '{') {
            int close = indexOf("}", pos);
            pos = close < 0 ? pos : close + 1;
        } else if (kind == 'u') {
            pos = hexRun(pos, 4);
        } else if (kind == 'x') {
            pos = hexRun(pos, 2);
        }
        pos = Math.min(pos, end);
        emit(s, pos, JspHighlightColors.JS_STRING_ESCAPE);
        return pos;
    }

    private int hexRun(int from, int max) {
        int p = from;
        while (p < end && p - from < max && Character.digit(text.charAt(p), 16) >= 0) {
            p++;
        }
        return p;
    }

    private void number() {
        int s = pos;
        boolean hex = text.charAt(pos) == '0' && "xXbBoO".indexOf(charAt(pos + 1)) >= 0;
        boolean dot = false;
        while (pos < end) {
            char c = text.charAt(pos);
            char prev = text.charAt(pos - 1 < s ? s : pos - 1);
            if (Character.isLetterOrDigit(c) || c == '_') {
                pos++;
            } else if (c == '.' && !dot && !hex && isDigit(charAt(pos + 1))) {
                dot = true;
                pos++;
            } else if ((c == '+' || c == '-') && !hex && (prev == 'e' || prev == 'E') && pos > s + 1) {
                pos++;
            } else {
                break;
            }
        }
        emit(s, pos, JspHighlightColors.JS_NUMBER);
    }

    private void identifier() {
        int s = pos;
        while (pos < end && !masked(pos) && isIdentifierPart(text.charAt(pos))) {
            pos++;
        }
        String word = text.subSequence(s, pos).toString();
        boolean afterDot = prevPunct == '.';
        char prev = prevPunct;

        if (!afterDot && KEYWORDS.contains(word)) {
            emit(s, pos, JspHighlightColors.JS_KEYWORD);
            regexAllowed = EXPRESSION_KEYWORDS.contains(word);
            prevPunct = 0;
            pendingDeclaration = "function".equals(word) || "class".equals(word) ? word : null;
            return;
        }

        int next = skipBlanks(pos);
        char nextChar = charAt(next);
        TextAttributesKey key = null;
        if (pendingDeclaration != null) {
            key = "class".equals(pendingDeclaration) ? JspHighlightColors.JS_CLASS_NAME
                    : JspHighlightColors.JS_FUNCTION_DECLARATION;
        } else if (!afterDot && GLOBALS.contains(word)) {
            key = JspHighlightColors.JS_GLOBAL;
        } else if (nextChar == '(') {
            key = JspHighlightColors.JS_FUNCTION_CALL;
        } else if (!afterDot && isFunctionAssignment(next)) {
            key = JspHighlightColors.JS_FUNCTION_DECLARATION;
        } else if (afterDot || (nextChar == ':' && (prev == '{' || prev == ','))) {
            key = JspHighlightColors.JS_PROPERTY;
        }
        if (key != null) {
            emit(s, pos, key);
        }
        valueSeen();
    }

    /** {@code name = function}, {@code name: async (a, b) =>}, {@code name = x =>} */
    private boolean isFunctionAssignment(int p) {
        char c = charAt(p);
        if (c == '=' && (charAt(p + 1) == '=' || charAt(p + 1) == '>')) {
            return false;
        }
        if (c != '=' && c != ':') {
            return false;
        }
        p = skipBlanks(p + 1);
        if (startsWithWord(p, "async")) {
            p = skipBlanks(p + 5);
        }
        if (startsWithWord(p, "function")) {
            return true;
        }
        if (charAt(p) == '(') {
            int depth = 0;
            for (; p < end; p++) {
                char ch = text.charAt(p);
                if (ch == '(') {
                    depth++;
                } else if (ch == ')' && --depth == 0) {
                    break;
                } else if (ch == '\n' || ch == ';' || ch == '{') {
                    return false;
                }
            }
            p = skipBlanks(p + 1);
        } else if (isIdentifierStart(charAt(p))) {
            while (p < end && isIdentifierPart(text.charAt(p))) {
                p++;
            }
            p = skipBlanks(p);
        } else {
            return false;
        }
        return charAt(p) == '=' && charAt(p + 1) == '>';
    }

    /** Returns true and consumes the literal if a regular expression starts at {@code pos}. */
    private boolean regex() {
        int p = pos + 1;
        boolean inClass = false;
        while (p < end) {
            char c = text.charAt(p);
            if (c == '\n') {
                return false;
            }
            if (c == '\\') {
                p += 2;
                continue;
            }
            if (c == '[') {
                inClass = true;
            } else if (c == ']') {
                inClass = false;
            } else if (c == '/' && !inClass) {
                p++;
                while (p < end && Character.isLetter(text.charAt(p))) {
                    p++;
                }
                emit(pos, p, JspHighlightColors.JS_REGEXP);
                pos = p;
                return true;
            }
            p++;
        }
        return false;
    }

    // ------------------------------------------------------------------ helpers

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

    private int skipBlanks(int p) {
        while (p < end && (text.charAt(p) == ' ' || text.charAt(p) == '\t')) {
            p++;
        }
        return p;
    }

    private int indexOf(String s, int from) {
        outer:
        for (int i = from; i + s.length() <= end; i++) {
            for (int k = 0; k < s.length(); k++) {
                if (text.charAt(i + k) != s.charAt(k)) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private boolean startsWithWord(int p, String word) {
        int e = p + word.length();
        return e <= end && text.subSequence(p, e).toString().equals(word) && !isIdentifierPart(charAt(e));
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isIdentifierStart(char c) {
        return Character.isLetter(c) || c == '_' || c == '$';
    }

    private static boolean isIdentifierPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }
}
