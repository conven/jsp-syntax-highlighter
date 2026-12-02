package com.backendlab.jsp;

import com.intellij.lang.Language;
import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Text-based, needs no index: also runs while the IDE is indexing (DumbAware). */
public class JspAnnotator implements Annotator, DumbAware {

    // JSP comments: <%-- ... --%>
    private static final Pattern JSP_COMMENT_PATTERN =
            Pattern.compile("<%--[\\s\\S]*?--%>");

    // Any JSP element: directive, scriptlet, expression, declaration (unclosed: runs to the end of the file)
    private static final Pattern JSP_ELEMENT_PATTERN =
            Pattern.compile("<%[\\s\\S]*?(?:%>|$)");

    // Directive name right after <%@ : page, include, taglib, tag, attribute, variable
    private static final Pattern DIRECTIVE_NAME_PATTERN =
            Pattern.compile("\\s*([a-zA-Z]+)\\b");

    // Directive attribute: name="value" / name='value'; group 2 includes the quotes
    private static final Pattern DIRECTIVE_ATTRIBUTE_PATTERN =
            Pattern.compile("([a-zA-Z][\\w.-]*)\\s*=\\s*(\"[^\"]*\"|'[^']*')");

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

    // name="value" pairs — the value is consumed so that "a == b" inside ${...} is not taken for an attribute
    private static final Pattern ATTRIBUTE_PATTERN =
            Pattern.compile("([a-zA-Z][\\w:.-]*)\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)");

    // EL expressions: ${...} or #{...}
    private static final Pattern EL_PATTERN =
            Pattern.compile("[#$]\\{[^}]*\\}");

    // Start-tag attributes may hold quoted '>' (e.g. src="<%= ctx %>/a.js")
    private static final String START_TAG_ATTRIBUTES = "((?:\\s(?:[^>\"']|\"[^\"]*\"|'[^']*')*)?)";

    // <script ...> ... </script>: group 1 = attributes, group 2 = content
    private static final Pattern SCRIPT_BLOCK_PATTERN = Pattern.compile(
            "<script" + START_TAG_ATTRIBUTES + ">([\\s\\S]*?)</script\\s*>", Pattern.CASE_INSENSITIVE);

    // <style ...> ... </style>: group 1 = attributes, group 2 = content
    private static final Pattern STYLE_BLOCK_PATTERN = Pattern.compile(
            "<style" + START_TAG_ATTRIBUTES + ">([\\s\\S]*?)</style\\s*>", Pattern.CASE_INSENSITIVE);

    private static final Pattern TYPE_ATTRIBUTE_PATTERN =
            Pattern.compile("\\btype\\s*=\\s*[\"']([^\"']*)[\"']", Pattern.CASE_INSENSITIVE);

    // Start of an HTML / tag-library start tag
    private static final Pattern START_TAG_PATTERN = Pattern.compile("<([a-zA-Z][\\w:.-]*)");

    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        // Only process at PsiFile level to avoid duplicate annotations
        if (!(element instanceof PsiFile file)) {
            return;
        }
        String fileName = file.getName().toLowerCase(Locale.ROOT);
        if (!JspFiles.isJspName(fileName)) {
            return;
        }

        String text = file.getText();
        int baseOffset = file.getTextRange().getStartOffset();
        HighlightSink sink = (start, end, key) -> holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                .range(new TextRange(baseOffset + start, baseOffset + end))
                .textAttributes(key)
                .create();

        boolean jsAvailable = Language.findLanguageByID("JavaScript") != null
                || Language.findLanguageByID("ECMAScript 6") != null;
        boolean cssAvailable = Language.findLanguageByID("CSS") != null;
        Pattern tagPattern = buildTagPattern(collectTagPrefixes(text));

        boolean[] inComment = highlight(text, tagPattern, !jsAvailable, !cssAvailable, sink);

        // Structural problems: unclosed <% ... %>, unbalanced tag-library tags
        checkScriptletBalance(text, baseOffset, holder, inComment);
        if (!fileName.endsWith(".jspf")) {
            // Fragments are often opened in one file and closed in another, so only check full pages
            checkTagBalance(text, baseOffset, holder, inComment, tagPattern);
        }
    }

    /**
     * Highlights a JSP page. Offsets given to the sink are offsets into {@code text}.
     *
     * @param highlightJs  color JavaScript ourselves ({@code <script>}, {@code on*="..."}): no JavaScript plugin
     * @param highlightCss color CSS ourselves ({@code <style>}, {@code style="..."}): no CSS plugin
     * @return which characters are inside JSP comments
     */
    static boolean[] highlight(String text, Pattern tagPattern, boolean highlightJs, boolean highlightCss,
                               HighlightSink sink) {
        // Order matters: comments first (to avoid highlighting inside comments),
        // then directives, tags, EL, and finally standalone scriptlet delimiters.
        boolean[] inComment = new boolean[text.length()];

        // 1. JSP comments
        Matcher comment = JSP_COMMENT_PATTERN.matcher(text);
        while (comment.find()) {
            sink.add(comment.start(), comment.end(), JspHighlightColors.JSP_COMMENT);
            markRange(inComment, comment.start(), comment.end());
        }

        // 2. Directives <%@ ... %> and the delimiters of <% %>, <%= %>, <%! %>
        highlightJspElements(text, sink, inComment);

        // 3. Tag-library tags (JSTL, Spring, jsp:*, and any prefix declared in this file)
        highlightJstlTags(text, sink, inComment, tagPattern);

        // 4. EL expressions
        highlightElExpressions(text, sink, inComment);

        // 6. JavaScript / CSS when the IDE has no plugin for them (IntelliJ IDEA Community)
        if (highlightJs || highlightCss) {
            highlightEmbeddedCode(text, inComment, highlightJs, highlightCss, sink);
        }
        return inComment;
    }

    // ==================== JavaScript / CSS ====================

    /** JSP comments, JSP elements and EL: text the browser never sees as written. */
    static boolean[] jspMask(String text, boolean[] inComment) {
        boolean[] mask = inComment.clone();
        Matcher element = JSP_ELEMENT_PATTERN.matcher(text);
        while (element.find()) {
            if (!inComment[element.start()]) {
                markRange(mask, element.start(), element.end());
            }
        }
        Matcher el = EL_PATTERN.matcher(text);
        while (el.find()) {
            if (!mask[el.start()] && !isEscapedEl(text, el.start())) {
                markRange(mask, el.start(), el.end());
            }
        }
        return mask;
    }

    private static void highlightEmbeddedCode(String text, boolean[] inComment, boolean js, boolean css,
                                              HighlightSink sink) {
        boolean[] mask = jspMask(text, inComment);
        boolean[] embedded = new boolean[text.length()];

        Matcher script = SCRIPT_BLOCK_PATTERN.matcher(text);
        while (script.find()) {
            if (mask[script.start()]) {
                continue;
            }
            markRange(embedded, script.start(2), script.end(2));
            if (js && isJavaScriptType(script.group(1))) {
                JsHighlighter.highlight(text, script.start(2), script.end(2), mask, sink);
            }
        }

        Matcher style = STYLE_BLOCK_PATTERN.matcher(text);
        while (style.find()) {
            if (mask[style.start()]) {
                continue;
            }
            markRange(embedded, style.start(2), style.end(2));
            String type = typeOf(style.group(1));
            if (css && (type.isEmpty() || type.contains("css"))) {
                CssHighlighter.stylesheet(text, style.start(2), style.end(2), mask, sink);
            }
        }

        highlightCodeAttributes(text, mask, embedded, js, css, sink);
    }

    private static boolean isJavaScriptType(String attributes) {
        String type = typeOf(attributes);
        return type.isEmpty() || type.equals("module") || type.contains("javascript") || type.contains("ecmascript")
                || type.contains("json") || type.contains("jsx") || type.contains("babel");
    }

    private static String typeOf(String attributes) {
        if (attributes == null) {
            return "";
        }
        Matcher type = TYPE_ATTRIBUTE_PATTERN.matcher(attributes);
        return type.find() ? type.group(1).trim().toLowerCase(Locale.ROOT) : "";
    }

    /** {@code style="..."} holds CSS declarations, {@code onclick="..."} and friends hold JavaScript. */
    private static void highlightCodeAttributes(String text, boolean[] mask, boolean[] embedded,
                                                boolean js, boolean css, HighlightSink sink) {
        int n = text.length();
        Matcher tag = START_TAG_PATTERN.matcher(text);
        int from = 0;
        while (from < n && tag.find(from)) {
            int p = tag.end();
            if (mask[tag.start()] || embedded[tag.start()]) {
                from = p;
                continue;
            }
            while (p < n) {
                if (mask[p]) {
                    p++;
                    continue;
                }
                char c = text.charAt(p);
                if (c == '>' || c == '<') {
                    break;
                }
                if (!Character.isLetter(c)) {
                    p++;
                    continue;
                }
                int nameStart = p;
                while (p < n && !mask[p] && isAttributeNameChar(text.charAt(p))) {
                    p++;
                }
                String name = text.substring(nameStart, p).toLowerCase(Locale.ROOT);
                int q = skipWhitespace(text, p);
                if (q >= n || text.charAt(q) != '=') {
                    continue;
                }
                q = skipWhitespace(text, q + 1);
                if (q >= n || (text.charAt(q) != '"' && text.charAt(q) != '\'')) {
                    p = q;
                    continue;
                }
                char quote = text.charAt(q);
                int valueStart = q + 1;
                int valueEnd = valueStart;
                while (valueEnd < n && (mask[valueEnd] || text.charAt(valueEnd) != quote)) {
                    valueEnd++;
                }
                if (css && name.equals("style")) {
                    CssHighlighter.declarations(text, valueStart, valueEnd, mask, sink);
                } else if (js && name.length() > 2 && name.startsWith("on")) {
                    JsHighlighter.highlight(text, valueStart, valueEnd, mask, sink);
                }
                p = valueEnd + 1;
            }
            from = Math.max(p, tag.end());
        }
    }

    private static boolean isAttributeNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == ':' || c == '.';
    }

    private static int skipWhitespace(String text, int p) {
        while (p < text.length() && Character.isWhitespace(text.charAt(p))) {
            p++;
        }
        return p;
    }

    // ==================== JSP highlighting ====================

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

    private static void highlightJstlTags(String text, HighlightSink sink, boolean[] inComment, Pattern tagPattern) {
        Matcher matcher = tagPattern.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end())) {
                continue;
            }
            int tagStart = matcher.start();
            String fullMatch = matcher.group();

            // < or </
            sink.add(tagStart, tagStart + (fullMatch.startsWith("</") ? 2 : 1), JspHighlightColors.JSTL_TAG);
            // prefix:tagName
            sink.add(matcher.start(1), matcher.end(2), JspHighlightColors.JSTL_TAG);
            // > or />
            int closeLength = fullMatch.endsWith("/>") ? 2 : 1;
            sink.add(matcher.end() - closeLength, matcher.end(), JspHighlightColors.JSTL_TAG);

            // Attribute names (group 3 = attributes + closing bracket)
            String attrPart = matcher.group(3);
            int attrPartStart = matcher.start(3);
            Matcher attrMatcher = ATTRIBUTE_PATTERN.matcher(attrPart);
            while (attrMatcher.find()) {
                sink.add(attrPartStart + attrMatcher.start(1), attrPartStart + attrMatcher.end(1),
                        JspHighlightColors.JSTL_ATTRIBUTE);
            }
        }
    }

    /** {@code \${x}} is sent to the browser as the literal text {@code ${x}}: not EL. */
    static boolean isEscapedEl(String text, int start) {
        return start > 0 && text.charAt(start - 1) == '\\';
    }

    private static void highlightElExpressions(String text, HighlightSink sink, boolean[] inComment) {
        Matcher matcher = EL_PATTERN.matcher(text);
        while (matcher.find()) {
            if (isInComment(inComment, matcher.start(), matcher.end()) || isEscapedEl(text, matcher.start())) {
                continue;
            }
            sink.add(matcher.start(), matcher.start() + 2, JspHighlightColors.EL_DELIMITER);
            if (matcher.end() - matcher.start() > 3) {
                sink.add(matcher.start() + 2, matcher.end() - 1, JspHighlightColors.EL_EXPRESSION);
            }
            sink.add(matcher.end() - 1, matcher.end(), JspHighlightColors.EL_DELIMITER);
        }
    }

    /**
     * A directive gets one color for {@code <%@}, its name and {@code %>}, plus attribute names and values;
     * a scriptlet, expression or declaration gets the same color for its opener and its own {@code %>}.
     */
    private static void highlightJspElements(String text, HighlightSink sink, boolean[] inComment) {
        Matcher element = JSP_ELEMENT_PATTERN.matcher(text);
        while (element.find()) {
            int start = element.start();
            if (inComment[start]) {
                continue;
            }
            int end = element.end();
            boolean closed = end - 2 >= start + 2 && text.startsWith("%>", end - 2);
            if (text.startsWith("<%@", start)) {
                highlightDirective(text, start, end, closed, sink);
                continue;
            }
            int openerLength = text.startsWith("<%=", start) || text.startsWith("<%!", start) ? 3 : 2;
            sink.add(start, start + openerLength, JspHighlightColors.JSP_SCRIPTLET_DELIMITER);
            if (closed) {
                sink.add(end - 2, end, JspHighlightColors.JSP_SCRIPTLET_DELIMITER);
            }
        }
    }

    private static void highlightDirective(String text, int start, int end, boolean closed, HighlightSink sink) {
        sink.add(start, start + 3, JspHighlightColors.JSP_DIRECTIVE);
        int bodyEnd = closed ? end - 2 : end;
        int attributesFrom = start + 3;
        Matcher name = DIRECTIVE_NAME_PATTERN.matcher(text).region(attributesFrom, bodyEnd);
        if (name.lookingAt()) {
            sink.add(name.start(1), name.end(1), JspHighlightColors.JSP_DIRECTIVE);
            attributesFrom = name.end();
        }
        Matcher attribute = DIRECTIVE_ATTRIBUTE_PATTERN.matcher(text).region(attributesFrom, bodyEnd);
        while (attribute.find()) {
            sink.add(attribute.start(1), attribute.end(1), JspHighlightColors.JSP_DIRECTIVE_ATTRIBUTE);
            sink.add(attribute.start(2), attribute.end(2), JspHighlightColors.JSP_DIRECTIVE_VALUE);
        }
        if (closed) {
            sink.add(end - 2, end, JspHighlightColors.JSP_DIRECTIVE);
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
