package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.PlainSyntaxHighlighter;
import com.intellij.openapi.fileTypes.SyntaxHighlighter;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class JspColorSettingsPage implements ColorSettingsPage {

    private static final AttributesDescriptor[] DESCRIPTORS = new AttributesDescriptor[]{
            new AttributesDescriptor("JSP//Directive", JspHighlightColors.JSP_DIRECTIVE),
            new AttributesDescriptor("JSP//Directive attribute", JspHighlightColors.JSP_DIRECTIVE_ATTRIBUTE),
            new AttributesDescriptor("JSP//Directive attribute value", JspHighlightColors.JSP_DIRECTIVE_VALUE),
            new AttributesDescriptor("JSP//Scriptlet delimiter", JspHighlightColors.JSP_SCRIPTLET_DELIMITER),
            new AttributesDescriptor("JSP//Comment", JspHighlightColors.JSP_COMMENT),
            new AttributesDescriptor("JSP//Tag library tag", JspHighlightColors.JSTL_TAG),
            new AttributesDescriptor("JSP//Tag library attribute", JspHighlightColors.JSTL_ATTRIBUTE),
            new AttributesDescriptor("JSP//EL expression", JspHighlightColors.EL_EXPRESSION),
            new AttributesDescriptor("JSP//EL delimiter", JspHighlightColors.EL_DELIMITER),

            new AttributesDescriptor("JavaScript//Keyword", JspHighlightColors.JS_KEYWORD),
            new AttributesDescriptor("JavaScript//String", JspHighlightColors.JS_STRING),
            new AttributesDescriptor("JavaScript//Escape sequence", JspHighlightColors.JS_STRING_ESCAPE),
            new AttributesDescriptor("JavaScript//Template interpolation", JspHighlightColors.JS_INTERPOLATION),
            new AttributesDescriptor("JavaScript//Regular expression", JspHighlightColors.JS_REGEXP),
            new AttributesDescriptor("JavaScript//Number", JspHighlightColors.JS_NUMBER),
            new AttributesDescriptor("JavaScript//Comment", JspHighlightColors.JS_COMMENT),
            new AttributesDescriptor("JavaScript//Function declaration", JspHighlightColors.JS_FUNCTION_DECLARATION),
            new AttributesDescriptor("JavaScript//Function call", JspHighlightColors.JS_FUNCTION_CALL),
            new AttributesDescriptor("JavaScript//Class name", JspHighlightColors.JS_CLASS_NAME),
            new AttributesDescriptor("JavaScript//Property", JspHighlightColors.JS_PROPERTY),
            new AttributesDescriptor("JavaScript//Global object", JspHighlightColors.JS_GLOBAL),

            new AttributesDescriptor("CSS//Tag selector", JspHighlightColors.CSS_SELECTOR),
            new AttributesDescriptor("CSS//Class selector", JspHighlightColors.CSS_CLASS),
            new AttributesDescriptor("CSS//Id selector", JspHighlightColors.CSS_ID),
            new AttributesDescriptor("CSS//Pseudo-class / element", JspHighlightColors.CSS_PSEUDO),
            new AttributesDescriptor("CSS//Attribute selector", JspHighlightColors.CSS_ATTRIBUTE),
            new AttributesDescriptor("CSS//Property", JspHighlightColors.CSS_PROPERTY),
            new AttributesDescriptor("CSS//Keyword value", JspHighlightColors.CSS_VALUE),
            new AttributesDescriptor("CSS//Number and unit", JspHighlightColors.CSS_NUMBER),
            new AttributesDescriptor("CSS//Color", JspHighlightColors.CSS_COLOR),
            new AttributesDescriptor("CSS//String and URL", JspHighlightColors.CSS_STRING),
            new AttributesDescriptor("CSS//Function", JspHighlightColors.CSS_FUNCTION),
            new AttributesDescriptor("CSS//!important", JspHighlightColors.CSS_IMPORTANT),
            new AttributesDescriptor("CSS//At-rule", JspHighlightColors.CSS_AT_RULE),
            new AttributesDescriptor("CSS//Comment", JspHighlightColors.CSS_COMMENT),
    };

    private static final String PLAIN_DEMO = """
            <%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
            <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
            <%@ include file="/WEB-INF/views/common/header.jsp" %>
            <%-- A JSP comment is not sent to the browser --%>
            <%! private int count = 0; %>
            <html>
            <head>
              <style>
                /* Page styles */
                body { font-family: "Noto Sans", sans-serif; color: #333; margin: 0 auto; }
                .card:hover, #main > a[target="_blank"]::after {
                  background: url(/img/bg.png) no-repeat;
                  border: 1px solid rgba(0, 0, 0, .1) !important;
                }
                @media (max-width: 768px) {
                  .container { width: calc(100% - 2rem); }
                }
              </style>
            </head>
            <body>
              <h1>Welcome, ${user.name}!</h1>
              <% String role = request.getParameter("role"); %>
              <p style="color: red; font-weight: bold">Role: <%= role %></p>
              <c:if test="${not empty items}">
                <c:forEach var="item" items="${items}" varStatus="status">
                  <button onclick="select(${status.index}); return false;">${item.name}</button>
                </c:forEach>
              </c:if>
              <script>
                // Initialize page
                const userId = '<%= request.getAttribute("userId") %>';
                class Cart extends Store {}
                function greet(name) {
                  const pattern = /^[a-z]+$/i;
                  return pattern.test(name) ? `Hello, \\${name}\\n` : null;
                }
                const total = items.reduce((sum, item) => sum + item.price * 1.1, 0);
                document.querySelector("#total").textContent = total.toFixed(2);
                console.log({ count: 42, label: "items" });
              </script>
            </body>
            </html>
            """;

    private static final Map<String, TextAttributesKey> TAGS = new LinkedHashMap<>();
    private static final String DEMO_TEXT;

    static {
        for (int i = 0; i < DESCRIPTORS.length; i++) {
            TAGS.put("jsp_hl_" + i, DESCRIPTORS[i].getKey());
        }
        DEMO_TEXT = markup(PLAIN_DEMO);
    }

    static String markup(String text) {
        return markup(text, TAGS, sink -> JspAnnotator.highlight(text,
                JspAnnotator.buildTagPattern(JspAnnotator.collectTagPrefixes(text)), true, true, sink));
    }

    /** Wraps the ranges a highlighter reports in the tags a settings page understands. */
    static String markup(String text, Map<String, TextAttributesKey> tags, Consumer<HighlightSink> highlighter) {
        record Span(int start, int end, TextAttributesKey key) {
        }
        List<Span> spans = new ArrayList<>();
        highlighter.accept((start, end, key) -> spans.add(new Span(start, end, key)));
        spans.sort(Comparator.comparingInt(Span::start).thenComparing(Comparator.comparingInt(Span::end).reversed()));

        Map<TextAttributesKey, String> tagOf = new HashMap<>();
        tags.forEach((tag, key) -> tagOf.put(key, tag));

        StringBuilder out = new StringBuilder();
        int written = 0;
        for (Span span : spans) {
            String tag = tagOf.get(span.key());
            if (tag == null || span.start() < written) {
                continue;               // nested or overlapping ranges cannot be expressed with tags
            }
            out.append(text, written, span.start())
                    .append('<').append(tag).append('>')
                    .append(text, span.start(), span.end())
                    .append("</").append(tag).append('>');
            written = span.end();
        }
        return out.append(text.substring(written)).toString();
    }

    @Nullable
    @Override
    public Icon getIcon() {
        return null;
    }

    @NotNull
    @Override
    public SyntaxHighlighter getHighlighter() {
        return new PlainSyntaxHighlighter();
    }

    @NotNull
    @Override
    public String getDemoText() {
        return DEMO_TEXT;
    }

    @Nullable
    @Override
    public Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap() {
        return TAGS;
    }

    @NotNull
    @Override
    public AttributesDescriptor @NotNull [] getAttributeDescriptors() {
        return DESCRIPTORS;
    }

    @NotNull
    @Override
    public ColorDescriptor @NotNull [] getColorDescriptors() {
        return ColorDescriptor.EMPTY_ARRAY;
    }

    @NotNull
    @Override
    public String getDisplayName() {
        return "JSP";
    }
}
