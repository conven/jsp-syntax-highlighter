package com.backendlab.jsp;

import com.intellij.lang.Language;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class JspAnnotator implements Annotator {

    // JSP comments: <%-- ... --%>
    private static final Pattern JSP_COMMENT_PATTERN =
            Pattern.compile("<%--[\\s\\S]*?--%>");

    // JSP directives: <%@ page|include|taglib ... %>
    private static final Pattern JSP_DIRECTIVE_PATTERN =
            Pattern.compile("<%@\\s*(page|include|taglib)\\b[^%]*%>");

    // Scriptlet delimiters: <%  <%=  <%!  %>
    private static final Pattern SCRIPTLET_DELIMITER_PATTERN =
            Pattern.compile("<%[!=]?|%>");

    // Tag-library prefixes that are highlighted even without a taglib directive in the file
    // (they are usually declared in an included header .jspf).
    static final Set<String> DEFAULT_TAG_PREFIXES = Set.of(
            "jsp", "c", "fmt", "fn", "sql", "x", "spring", "form", "tiles", "s", "sec");

    // <%@ taglib prefix="ui" ... %>  /  <jsp:directive.taglib prefix="ui" ... />
    private static final Pattern TAGLIB_PREFIX_PATTERN = Pattern.compile(
            "(?:<%@\\s*taglib\\b|<jsp:directive\\.taglib\\b)[^>]*?\\bprefix\\s*=\\s*[\"']([A-Za-z_][\\w.-]*)[\"']");

    // JSPX documents declare tag libraries as XML namespaces: xmlns:ui="..."
    private static final Pattern XMLNS_PREFIX_PATTERN =
            Pattern.compile("\\bxmlns:([A-Za-z_][\\w.-]*)\\s*=");

    // Attribute part of a tag; quoted values may contain '>' (e.g. test="${a > b}")
    private static final String TAG_REST = "((?:[^>\"']|\"[^\"]*\"|'[^']*')*?/?>)";

    // JSTL attribute names inside tags: var="...", test="...", etc.
    // name="value" pairs — the value is consumed so that "a == b" inside ${...} is not taken for an attribute
    private static final Pattern ATTRIBUTE_PATTERN =
            Pattern.compile("([a-zA-Z][\\w:.-]*)\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)");

    // EL expressions: ${...} or #{...}
    private static final Pattern EL_PATTERN =
            Pattern.compile("[#$]\\{[^}]*\\}");

    // <script ...> ... </script> block detection (case-insensitive)
    private static final Pattern SCRIPT_BLOCK_PATTERN =
            Pattern.compile("<script(?:\\s[^>]*)?>([\\s\\S]*?)</script\\s*>", Pattern.CASE_INSENSITIVE);

    // <style ...> ... </style> block detection (case-insensitive)
    private static final Pattern STYLE_BLOCK_PATTERN =
            Pattern.compile("<style(?:\\s[^>]*)?>([\\s\\S]*?)</style\\s*>", Pattern.CASE_INSENSITIVE);

    // --- JavaScript regex patterns ---
    private static final Pattern JS_KEYWORD_PATTERN =
            Pattern.compile("\\b(var|let|const|function|return|if|else|for|while|do|switch|case|break|continue|" +
                    "new|this|typeof|instanceof|try|catch|finally|throw|class|extends|super|" +
                    "import|export|default|async|await|yield|of|in|void|delete|" +
                    "true|false|null|undefined)\\b");

    private static final Pattern JS_STRING_PATTERN =
            Pattern.compile("(\"(?:[^\"\\\\]|\\\\.)*\"|'(?:[^'\\\\]|\\\\.)*'|`(?:[^`\\\\]|\\\\.)*`)");

    private static final Pattern JS_NUMBER_PATTERN =
            Pattern.compile("\\b(0[xX][0-9a-fA-F]+|0[bB][01]+|0[oO][0-7]+|\\d+\\.?\\d*(?:[eE][+-]?\\d+)?)\\b");

    private static final Pattern JS_LINE_COMMENT_PATTERN =
            Pattern.compile("//[^\n]*");

    private static final Pattern JS_BLOCK_COMMENT_PATTERN =
            Pattern.compile("/\\*[\\s\\S]*?\\*/");

    // --- CSS regex patterns ---
    private static final Pattern CSS_BLOCK_COMMENT_PATTERN =
            Pattern.compile("/\\*[\\s\\S]*?\\*/");

    private static final Pattern CSS_AT_RULE_PATTERN =
            Pattern.compile("@(media|import|keyframes|font-face|charset|supports|page|namespace|" +
                    "layer|property|container|scope)\\b");

    private static final Pattern CSS_PROPERTY_PATTERN =
            Pattern.compile("(?<=^|[{;\\n])\\s*([a-zA-Z-][a-zA-Z0-9-]*)\\s*:", Pattern.MULTILINE);

    private static final Pattern CSS_SELECTOR_PATTERN =
            Pattern.compile("(?<=^|\\})\\s*([^{}@/][^{}]*?)\\s*\\{", Pattern.MULTILINE);

    private static final Pattern CSS_STRING_PATTERN =
            Pattern.compile("(\"(?:[^\"\\\\]|\\\\.)*\"|'(?:[^'\\\\]|\\\\.)*')");

    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        // Only process at PsiFile level to avoid duplicate annotations
        if (!(element instanceof PsiFile)) {
            return;
        }

        PsiFile file = (PsiFile) element;
        String fileName = file.getName().toLowerCase();

        // Only process JSP files
        if (!JspFiles.isJspName(fileName)) {
            return;
        }

        String text = file.getText();
        int baseOffset = file.getTextRange().getStartOffset();

        // Order matters: comments first (to avoid highlighting inside comments),
        // then directives, JSTL, EL, and finally standalone scriptlet delimiters.

        // Track comment ranges to skip them in later passes
        boolean[] inComment = new boolean[text.length()];

        // 1. JSP comments
        highlightPattern(text, baseOffset, JSP_COMMENT_PATTERN, JspHighlightColors.JSP_COMMENT, holder, inComment, true);

        // 2. JSP directives
        highlightPattern(text, baseOffset, JSP_DIRECTIVE_PATTERN, JspHighlightColors.JSP_DIRECTIVE, holder, inComment, false);

        // 3. Tag-library tags (JSTL, Spring, jsp:*, and any prefix declared in this file)
        Pattern tagPattern = buildTagPattern(collectTagPrefixes(text));
        highlightJstlTags(text, baseOffset, holder, inComment, tagPattern);

        // 4. EL expressions
        highlightElExpressions(text, baseOffset, holder, inComment);

        // 5. Scriptlet delimiters (excluding those inside directives/comments)
        highlightScriptletDelimiters(text, baseOffset, holder, inComment);

        // 6. Structural problems: unclosed <% ... %>, unbalanced tag-library tags
        checkScriptletBalance(text, baseOffset, holder, inComment);
        if (!fileName.endsWith(".jspf")) {
            // Fragments are often opened in one file and closed in another, so only check full pages
            checkTagBalance(text, baseOffset, holder, inComment, tagPattern);
        }

        // 7. Regex-based JS/CSS highlighting as fallback when language plugins are unavailable
        boolean jsAvailable = Language.findLanguageByID("JavaScript") != null
                || Language.findLanguageByID("ECMAScript 6") != null;
        boolean cssAvailable = Language.findLanguageByID("CSS") != null;

        if (!jsAvailable) {
            highlightScriptBlocks(text, baseOffset, holder, inComment);
        }
        if (!cssAvailable) {
            highlightStyleBlocks(text, baseOffset, holder, inComment);
        }
    }

    // ==================== Script (JavaScript) fallback highlighting ====================

    private void highlightScriptBlocks(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment) {
        Matcher blockMatcher = SCRIPT_BLOCK_PATTERN.matcher(text);
        while (blockMatcher.find()) {
            if (isInComment(inComment, blockMatcher.start(), blockMatcher.end())) {
                continue;
            }
            String content = blockMatcher.group(1);
            int contentOffset = blockMatcher.start(1);
            highlightJavaScript(content, baseOffset + contentOffset, holder);
        }
    }

    private void highlightJavaScript(String code, int baseOffset, AnnotationHolder holder) {
        // Track ranges already highlighted (comments and strings first, to avoid keyword matches inside them)
        boolean[] highlighted = new boolean[code.length()];

        // 1. Block comments
        highlightAndMark(code, baseOffset, JS_BLOCK_COMMENT_PATTERN, JspHighlightColors.JS_COMMENT, holder, highlighted);

        // 2. Line comments
        highlightAndMark(code, baseOffset, JS_LINE_COMMENT_PATTERN, JspHighlightColors.JS_COMMENT, holder, highlighted);

        // 3. Strings
        highlightAndMark(code, baseOffset, JS_STRING_PATTERN, JspHighlightColors.JS_STRING, holder, highlighted);

        // 4. Numbers (skip if inside already highlighted range)
        highlightIfFree(code, baseOffset, JS_NUMBER_PATTERN, JspHighlightColors.JS_NUMBER, holder, highlighted);

        // 5. Keywords (skip if inside already highlighted range)
        highlightIfFree(code, baseOffset, JS_KEYWORD_PATTERN, JspHighlightColors.JS_KEYWORD, holder, highlighted);
    }

    // ==================== Style (CSS) fallback highlighting ====================

    private void highlightStyleBlocks(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment) {
        Matcher blockMatcher = STYLE_BLOCK_PATTERN.matcher(text);
        while (blockMatcher.find()) {
            if (isInComment(inComment, blockMatcher.start(), blockMatcher.end())) {
                continue;
            }
            String content = blockMatcher.group(1);
            int contentOffset = blockMatcher.start(1);
            highlightCss(content, baseOffset + contentOffset, holder);
        }
    }

    private void highlightCss(String code, int baseOffset, AnnotationHolder holder) {
        boolean[] highlighted = new boolean[code.length()];

        // 1. Block comments
        highlightAndMark(code, baseOffset, CSS_BLOCK_COMMENT_PATTERN, JspHighlightColors.CSS_COMMENT, holder, highlighted);

        // 2. Strings
        highlightAndMark(code, baseOffset, CSS_STRING_PATTERN, JspHighlightColors.CSS_VALUE, holder, highlighted);

        // 3. @-rules
        highlightIfFree(code, baseOffset, CSS_AT_RULE_PATTERN, JspHighlightColors.CSS_AT_RULE, holder, highlighted);

        // 4. Selectors (text before {)
        Matcher selMatcher = CSS_SELECTOR_PATTERN.matcher(code);
        while (selMatcher.find()) {
            int start = selMatcher.start(1);
            int end = selMatcher.end(1);
            if (!isInHighlighted(highlighted, start, end)) {
                String selector = selMatcher.group(1).trim();
                if (!selector.isEmpty()) {
                    // Recalculate trimmed positions
                    int trimStart = selMatcher.start(1) + (selMatcher.group(1).length() - selMatcher.group(1).stripLeading().length());
                    int trimEnd = trimStart + selector.length();
                    createAnnotation(holder, baseOffset + trimStart, baseOffset + trimEnd, JspHighlightColors.CSS_SELECTOR);
                }
            }
        }

        // 5. Properties (name before :)
        Matcher propMatcher = CSS_PROPERTY_PATTERN.matcher(code);
        while (propMatcher.find()) {
            int start = propMatcher.start(1);
            int end = propMatcher.end(1);
            if (!isInHighlighted(highlighted, start, end)) {
                createAnnotation(holder, baseOffset + start, baseOffset + end, JspHighlightColors.CSS_PROPERTY);
            }
        }
    }

    // ==================== Utility methods for fallback highlighting ====================

    private void highlightAndMark(String code, int baseOffset, Pattern pattern,
                                  TextAttributesKey key, AnnotationHolder holder, boolean[] highlighted) {
        Matcher matcher = pattern.matcher(code);
        while (matcher.find()) {
            createAnnotation(holder, baseOffset + matcher.start(), baseOffset + matcher.end(), key);
            markRange(highlighted, matcher.start(), matcher.end());
        }
    }

    private void highlightIfFree(String code, int baseOffset, Pattern pattern,
                                 TextAttributesKey key, AnnotationHolder holder, boolean[] highlighted) {
        Matcher matcher = pattern.matcher(code);
        while (matcher.find()) {
            if (!isInHighlighted(highlighted, matcher.start(), matcher.end())) {
                createAnnotation(holder, baseOffset + matcher.start(), baseOffset + matcher.end(), key);
            }
        }
    }

    private static boolean isInHighlighted(boolean[] arr, int start, int end) {
        for (int i = start; i < end && i < arr.length; i++) {
            if (arr[i]) return true;
        }
        return false;
    }

    private void createAnnotation(AnnotationHolder holder, int start, int end, TextAttributesKey key) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                .range(new TextRange(start, end))
                .textAttributes(key)
                .create();
    }

    // ==================== Original JSP highlighting methods ====================

    private void highlightPattern(String text, int baseOffset, Pattern pattern,
                                  TextAttributesKey key, AnnotationHolder holder,
                                  boolean[] inComment, boolean markAsComment) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (!markAsComment && isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }
            TextRange range = new TextRange(baseOffset + matcher.start(), baseOffset + matcher.end());
            holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                    .range(range)
                    .textAttributes(key)
                    .create();
            if (markAsComment) {
                markRange(inComment, matcher.start(), matcher.end());
            }
        }
    }

    static Set<String> collectTagPrefixes(String text) {
        Set<String> prefixes = new TreeSet<>(DEFAULT_TAG_PREFIXES);
        Matcher taglib = TAGLIB_PREFIX_PATTERN.matcher(text);
        while (taglib.find()) {
            prefixes.add(taglib.group(1));
        }
        Matcher xmlns = XMLNS_PREFIX_PATTERN.matcher(text);
        while (xmlns.find()) {
            prefixes.add(xmlns.group(1));
        }
        return prefixes;
    }

    /** group(1) = prefix, group(2) = tag name, group(3) = attributes + closing bracket */
    static Pattern buildTagPattern(Set<String> prefixes) {
        String alternatives = prefixes.stream()
                .sorted((a, b) -> b.length() - a.length())   // longest first: "spring" before "s"
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        return Pattern.compile("</?\\s*(" + alternatives + "):([a-zA-Z][\\w.-]*)" + TAG_REST);
    }

    private void highlightJstlTags(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment,
                                   Pattern tagPattern) {
        Matcher matcher = tagPattern.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }

            // Highlight the tag name portion: <prefix:tagName or </prefix:tagName
            // group(1) = prefix, group(2) = tagName
            // Find the prefix:tagName part after < or </
            int tagStart = matcher.start();
            String fullMatch = matcher.group();
            int colonIdx = fullMatch.indexOf(':');
            int prefixStart = -1;
            for (int i = 0; i < fullMatch.length(); i++) {
                char ch = fullMatch.charAt(i);
                if (ch != '<' && ch != '/' && ch != ' ' && ch != '\t') {
                    prefixStart = i;
                    break;
                }
            }

            if (prefixStart >= 0 && colonIdx >= 0) {
                String tagNamePart = matcher.group(1) + ":" + matcher.group(2);
                int nameStart = tagStart + prefixStart;
                int nameEnd = nameStart + tagNamePart.length();
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + nameStart, baseOffset + nameEnd))
                        .textAttributes(JspHighlightColors.JSTL_TAG)
                        .create();
            }

            // Highlight closing > or />
            if (fullMatch.endsWith("/>")) {
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + matcher.end() - 2, baseOffset + matcher.end()))
                        .textAttributes(JspHighlightColors.JSTL_TAG)
                        .create();
            } else if (fullMatch.endsWith(">")) {
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + matcher.end() - 1, baseOffset + matcher.end()))
                        .textAttributes(JspHighlightColors.JSTL_TAG)
                        .create();
            }

            // Highlight the < or </ at the start
            if (fullMatch.startsWith("</")) {
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + tagStart, baseOffset + tagStart + 2))
                        .textAttributes(JspHighlightColors.JSTL_TAG)
                        .create();
            } else {
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + tagStart, baseOffset + tagStart + 1))
                        .textAttributes(JspHighlightColors.JSTL_TAG)
                        .create();
            }

            // Highlight attributes within the tag body (group 3 = attributes + closing bracket)
            String attrPart = matcher.group(3);
            int attrPartStart = matcher.start(3);
            Matcher attrMatcher = ATTRIBUTE_PATTERN.matcher(attrPart);
            while (attrMatcher.find()) {
                int attrNameStart = attrPartStart + attrMatcher.start(1);
                int attrNameEnd = attrPartStart + attrMatcher.end(1);
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + attrNameStart, baseOffset + attrNameEnd))
                        .textAttributes(JspHighlightColors.JSTL_ATTRIBUTE)
                        .create();
            }
        }
    }

    private void highlightElExpressions(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment) {
        Matcher matcher = EL_PATTERN.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }

            // Highlight delimiter: ${ or #{
            holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                    .range(new TextRange(baseOffset + matcher.start(), baseOffset + matcher.start() + 2))
                    .textAttributes(JspHighlightColors.EL_DELIMITER)
                    .create();

            // Highlight closing }
            holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                    .range(new TextRange(baseOffset + matcher.end() - 1, baseOffset + matcher.end()))
                    .textAttributes(JspHighlightColors.EL_DELIMITER)
                    .create();

            // Highlight inner expression
            if (matcher.end() - matcher.start() > 3) {
                holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                        .range(new TextRange(baseOffset + matcher.start() + 2, baseOffset + matcher.end() - 1))
                        .textAttributes(JspHighlightColors.EL_EXPRESSION)
                        .create();
            }
        }
    }

    private void highlightScriptletDelimiters(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment) {
        Matcher matcher = SCRIPTLET_DELIMITER_PATTERN.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }

            // Skip if this delimiter is part of a directive (<%@)
            String match = matcher.group();
            if (match.startsWith("<%")) {
                int afterMatch = matcher.end();
                if (afterMatch < text.length() && text.charAt(afterMatch) == '@') {
                    continue;
                }
                // Also skip <%-- (comment start)
                if (afterMatch < text.length() && text.charAt(afterMatch) == '-'
                        && afterMatch + 1 < text.length() && text.charAt(afterMatch + 1) == '-') {
                    continue;
                }
            }

            holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                    .range(new TextRange(baseOffset + matcher.start(), baseOffset + matcher.end()))
                    .textAttributes(JspHighlightColors.JSP_SCRIPTLET_DELIMITER)
                    .create();
        }
    }

    // ==================== Structural checks ====================

    static final String MSG_UNCLOSED_SCRIPTLET = "Unclosed JSP element: missing '%>'";
    static final String MSG_NESTED_SCRIPTLET = "'<%' inside a scriptlet: is a '%>' missing before it?";
    static final String MSG_UNCLOSED_TAG = "Tag <%s> is not closed";

    /**
     * Follows JSP parsing rules: once {@code <%} opens, everything up to the next {@code %>} belongs to it.
     * A {@code <%} met inside that region almost always means the previous {@code %>} was forgotten.
     */
    private void checkScriptletBalance(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment) {
        int openAt = -1;
        int i = 0;
        while (i < text.length() - 1) {
            if (inComment[i]) {
                i++;
                continue;
            }
            if (text.startsWith("<%", i)) {
                if (openAt >= 0) {
                    problem(holder, HighlightSeverity.WARNING, MSG_NESTED_SCRIPTLET, baseOffset + i, baseOffset + i + 2);
                } else {
                    openAt = i;
                }
                i += 2;
            } else if (openAt >= 0 && text.startsWith("%>", i)) {
                openAt = -1;
                i += 2;
            } else {
                i++;
            }
        }
        if (openAt >= 0) {
            int end = Math.min(openAt + 3, text.length());
            problem(holder, HighlightSeverity.ERROR, MSG_UNCLOSED_SCRIPTLET, baseOffset + openAt, baseOffset + end);
        }
    }

    private record OpenTag(String name, int nameStart, int nameEnd) {
    }

    private void checkTagBalance(String text, int baseOffset, AnnotationHolder holder, boolean[] inComment,
                                 Pattern tagPattern) {
        Deque<OpenTag> stack = new ArrayDeque<>();
        Matcher matcher = tagPattern.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }
            String name = matcher.group(1) + ":" + matcher.group(2);
            int nameStart = matcher.start(1);
            int nameEnd = matcher.end(2);
            boolean closing = text.startsWith("</", matcher.start());
            boolean selfClosing = matcher.group(3).endsWith("/>");

            if (!closing) {
                if (!selfClosing) {
                    stack.push(new OpenTag(name, nameStart, nameEnd));
                }
                continue;
            }

            if (stack.stream().noneMatch(t -> t.name().equals(name))) {
                // A stray closing tag is already reported by the HTML parser ("Closing tag matches nothing")
                continue;
            }
            // Everything opened after the matching tag was never closed
            while (!stack.isEmpty()) {
                OpenTag open = stack.pop();
                if (open.name().equals(name)) {
                    break;
                }
                reportUnclosed(holder, baseOffset, open);
            }
        }
        for (OpenTag open : stack) {
            reportUnclosed(holder, baseOffset, open);
        }
    }

    private void reportUnclosed(AnnotationHolder holder, int baseOffset, OpenTag open) {
        problem(holder, HighlightSeverity.WARNING, String.format(MSG_UNCLOSED_TAG, open.name()),
                baseOffset + open.nameStart(), baseOffset + open.nameEnd());
    }

    private static void problem(AnnotationHolder holder, HighlightSeverity severity, String message, int start, int end) {
        holder.newAnnotation(severity, message)
                .range(new TextRange(start, end))
                .create();
    }

    private static void markRange(boolean[] arr, int start, int end) {
        for (int i = start; i < end && i < arr.length; i++) {
            arr[i] = true;
        }
    }

    private static boolean isInComment(boolean[] arr, int start, int end) {
        for (int i = start; i < end && i < arr.length; i++) {
            if (arr[i]) return true;
        }
        return false;
    }
}
