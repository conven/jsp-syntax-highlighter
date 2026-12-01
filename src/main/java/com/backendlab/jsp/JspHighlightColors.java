package com.backendlab.jsp;

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors;
import com.intellij.openapi.editor.colors.TextAttributesKey;

import static com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey;

public final class JspHighlightColors {

    public static final TextAttributesKey JSP_DIRECTIVE =
            createTextAttributesKey("JSP_DIRECTIVE", DefaultLanguageHighlighterColors.METADATA);

    public static final TextAttributesKey JSP_SCRIPTLET_DELIMITER =
            createTextAttributesKey("JSP_SCRIPTLET_DELIMITER", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey JSP_COMMENT =
            createTextAttributesKey("JSP_COMMENT", DefaultLanguageHighlighterColors.BLOCK_COMMENT);

    public static final TextAttributesKey JSTL_TAG =
            createTextAttributesKey("JSTL_TAG", DefaultLanguageHighlighterColors.MARKUP_TAG);

    public static final TextAttributesKey JSTL_ATTRIBUTE =
            createTextAttributesKey("JSTL_ATTRIBUTE", DefaultLanguageHighlighterColors.MARKUP_ATTRIBUTE);

    public static final TextAttributesKey EL_EXPRESSION =
            createTextAttributesKey("EL_EXPRESSION", DefaultLanguageHighlighterColors.TEMPLATE_LANGUAGE_COLOR);

    public static final TextAttributesKey EL_DELIMITER =
            createTextAttributesKey("EL_DELIMITER", DefaultLanguageHighlighterColors.KEYWORD);

    // JavaScript fallback highlighting (used when no JS language plugin is available)
    public static final TextAttributesKey JS_KEYWORD =
            createTextAttributesKey("JS_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey JS_STRING =
            createTextAttributesKey("JS_STRING", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey JS_NUMBER =
            createTextAttributesKey("JS_NUMBER", DefaultLanguageHighlighterColors.NUMBER);

    public static final TextAttributesKey JS_COMMENT =
            createTextAttributesKey("JS_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT);

    // CSS fallback highlighting (used when no CSS language plugin is available)
    public static final TextAttributesKey CSS_PROPERTY =
            createTextAttributesKey("CSS_PROPERTY", DefaultLanguageHighlighterColors.INSTANCE_FIELD);

    public static final TextAttributesKey CSS_VALUE =
            createTextAttributesKey("CSS_VALUE", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey CSS_COMMENT =
            createTextAttributesKey("CSS_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT);

    public static final TextAttributesKey CSS_AT_RULE =
            createTextAttributesKey("CSS_AT_RULE", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey CSS_SELECTOR =
            createTextAttributesKey("CSS_SELECTOR", DefaultLanguageHighlighterColors.MARKUP_TAG);

    private JspHighlightColors() {
    }
}
