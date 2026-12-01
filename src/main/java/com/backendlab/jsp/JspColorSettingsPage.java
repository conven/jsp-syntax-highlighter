package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.util.Map;

public class JspColorSettingsPage implements ColorSettingsPage {

    private static final AttributesDescriptor[] DESCRIPTORS = new AttributesDescriptor[]{
            new AttributesDescriptor("JSP Directive", JspHighlightColors.JSP_DIRECTIVE),
            new AttributesDescriptor("Scriptlet Delimiter", JspHighlightColors.JSP_SCRIPTLET_DELIMITER),
            new AttributesDescriptor("JSP Comment", JspHighlightColors.JSP_COMMENT),
            new AttributesDescriptor("JSTL Tag", JspHighlightColors.JSTL_TAG),
            new AttributesDescriptor("JSTL Attribute", JspHighlightColors.JSTL_ATTRIBUTE),
            new AttributesDescriptor("EL Expression", JspHighlightColors.EL_EXPRESSION),
            new AttributesDescriptor("EL Delimiter", JspHighlightColors.EL_DELIMITER),
            // JavaScript fallback
            new AttributesDescriptor("JavaScript Keyword", JspHighlightColors.JS_KEYWORD),
            new AttributesDescriptor("JavaScript String", JspHighlightColors.JS_STRING),
            new AttributesDescriptor("JavaScript Number", JspHighlightColors.JS_NUMBER),
            new AttributesDescriptor("JavaScript Comment", JspHighlightColors.JS_COMMENT),
            // CSS fallback
            new AttributesDescriptor("CSS Property", JspHighlightColors.CSS_PROPERTY),
            new AttributesDescriptor("CSS Value", JspHighlightColors.CSS_VALUE),
            new AttributesDescriptor("CSS Comment", JspHighlightColors.CSS_COMMENT),
            new AttributesDescriptor("CSS At-Rule", JspHighlightColors.CSS_AT_RULE),
            new AttributesDescriptor("CSS Selector", JspHighlightColors.CSS_SELECTOR),
    };

    private static final String DEMO_TEXT =
            "<%@ page language=\"java\" contentType=\"text/html; charset=UTF-8\" pageEncoding=\"UTF-8\" %>\n" +
            "<%@ taglib prefix=\"c\" uri=\"http://java.sun.com/jsp/jstl/core\" %>\n" +
            "<%@ include file=\"/common/header.jsp\" %>\n" +
            "\n" +
            "<%-- This is a JSP comment --%>\n" +
            "\n" +
            "<%! private int count = 0; %>\n" +
            "\n" +
            "<html>\n" +
            "<body>\n" +
            "  <h1>Welcome, ${user.name}!</h1>\n" +
            "\n" +
            "  <% String role = request.getParameter(\"role\"); %>\n" +
            "  <p>Role: <%= role %></p>\n" +
            "\n" +
            "  <c:if test=\"${not empty items}\">\n" +
            "    <c:forEach var=\"item\" items=\"${items}\" varStatus=\"status\">\n" +
            "      <p>${status.index}: ${item.name} - ${item.price}</p>\n" +
            "    </c:forEach>\n" +
            "  </c:if>\n" +
            "\n" +
            "  <fmt:formatDate value=\"${now}\" pattern=\"yyyy-MM-dd HH:mm\"/>\n" +
            "  <spring:message code=\"msg.hello\"/>\n" +
            "\n" +
            "  <p>Length: ${fn:length(items)}</p>\n" +
            "  <p>Deferred: #{bean.property}</p>\n" +
            "\n" +
            "  <script>\n" +
            "    // Initialize page\n" +
            "    var count = 0;\n" +
            "    function greet(name) {\n" +
            "      if (name !== null) {\n" +
            "        return \"Hello, \" + name;\n" +
            "      }\n" +
            "    }\n" +
            "    /* multi-line comment */\n" +
            "  </script>\n" +
            "\n" +
            "  <style>\n" +
            "    /* Page styles */\n" +
            "    body {\n" +
            "      font-family: Arial, sans-serif;\n" +
            "      color: #333;\n" +
            "    }\n" +
            "    @media (max-width: 768px) {\n" +
            "      .container { width: 100%; }\n" +
            "    }\n" +
            "  </style>\n" +
            "</body>\n" +
            "</html>\n";

    @Nullable
    @Override
    public Icon getIcon() {
        return null;
    }

    @NotNull
    @Override
    public com.intellij.openapi.fileTypes.SyntaxHighlighter getHighlighter() {
        // Return a plain-text highlighter; actual highlighting is done by the annotator
        return new com.intellij.openapi.fileTypes.PlainSyntaxHighlighter();
    }

    @NotNull
    @Override
    public String getDemoText() {
        return DEMO_TEXT;
    }

    @Nullable
    @Override
    public Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap() {
        return null;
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
