package com.backendlab.jsp;

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors;
import com.intellij.openapi.editor.colors.TextAttributesKey;

import static com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey;

public final class JspHighlightColors {

    public static final TextAttributesKey JSP_DIRECTIVE =
            createTextAttributesKey("JSP_DIRECTIVE", DefaultLanguageHighlighterColors.METADATA);

    public static final TextAttributesKey JSP_DIRECTIVE_ATTRIBUTE =
            createTextAttributesKey("JSP_DIRECTIVE_ATTRIBUTE", DefaultLanguageHighlighterColors.MARKUP_ATTRIBUTE);

    public static final TextAttributesKey JSP_DIRECTIVE_VALUE =
            createTextAttributesKey("JSP_DIRECTIVE_VALUE", DefaultLanguageHighlighterColors.STRING);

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

    // JavaScript (used when no JavaScript plugin is available, e.g. IntelliJ IDEA Community)
    public static final TextAttributesKey JS_KEYWORD =
            createTextAttributesKey("JS_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey JS_STRING =
            createTextAttributesKey("JS_STRING", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey JS_STRING_ESCAPE =
            createTextAttributesKey("JS_STRING_ESCAPE", DefaultLanguageHighlighterColors.VALID_STRING_ESCAPE);

    public static final TextAttributesKey JS_INTERPOLATION =
            createTextAttributesKey("JS_INTERPOLATION", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey JS_REGEXP =
            createTextAttributesKey("JS_REGEXP", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey JS_NUMBER =
            createTextAttributesKey("JS_NUMBER", DefaultLanguageHighlighterColors.NUMBER);

    public static final TextAttributesKey JS_COMMENT =
            createTextAttributesKey("JS_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT);

    public static final TextAttributesKey JS_FUNCTION_DECLARATION =
            createTextAttributesKey("JS_FUNCTION_DECLARATION", DefaultLanguageHighlighterColors.FUNCTION_DECLARATION);

    public static final TextAttributesKey JS_FUNCTION_CALL =
            createTextAttributesKey("JS_FUNCTION_CALL", DefaultLanguageHighlighterColors.FUNCTION_CALL);

    public static final TextAttributesKey JS_CLASS_NAME =
            createTextAttributesKey("JS_CLASS_NAME", DefaultLanguageHighlighterColors.CLASS_NAME);

    public static final TextAttributesKey JS_PROPERTY =
            createTextAttributesKey("JS_PROPERTY", DefaultLanguageHighlighterColors.INSTANCE_FIELD);

    public static final TextAttributesKey JS_GLOBAL =
            createTextAttributesKey("JS_GLOBAL", DefaultLanguageHighlighterColors.PREDEFINED_SYMBOL);

    // CSS (used when no CSS plugin is available, e.g. IntelliJ IDEA Community)
    public static final TextAttributesKey CSS_SELECTOR =
            createTextAttributesKey("CSS_SELECTOR", DefaultLanguageHighlighterColors.MARKUP_TAG);

    public static final TextAttributesKey CSS_CLASS =
            createTextAttributesKey("CSS_CLASS", DefaultLanguageHighlighterColors.CLASS_NAME);

    public static final TextAttributesKey CSS_ID =
            createTextAttributesKey("CSS_ID", DefaultLanguageHighlighterColors.STATIC_FIELD);

    public static final TextAttributesKey CSS_PSEUDO =
            createTextAttributesKey("CSS_PSEUDO", DefaultLanguageHighlighterColors.METADATA);

    public static final TextAttributesKey CSS_ATTRIBUTE =
            createTextAttributesKey("CSS_ATTRIBUTE", DefaultLanguageHighlighterColors.MARKUP_ATTRIBUTE);

    public static final TextAttributesKey CSS_PROPERTY =
            createTextAttributesKey("CSS_PROPERTY", DefaultLanguageHighlighterColors.INSTANCE_FIELD);

    public static final TextAttributesKey CSS_VALUE =
            createTextAttributesKey("CSS_VALUE", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey CSS_NUMBER =
            createTextAttributesKey("CSS_NUMBER", DefaultLanguageHighlighterColors.NUMBER);

    public static final TextAttributesKey CSS_COLOR =
            createTextAttributesKey("CSS_COLOR", DefaultLanguageHighlighterColors.NUMBER);

    public static final TextAttributesKey CSS_STRING =
            createTextAttributesKey("CSS_STRING", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey CSS_FUNCTION =
            createTextAttributesKey("CSS_FUNCTION", DefaultLanguageHighlighterColors.FUNCTION_CALL);

    public static final TextAttributesKey CSS_IMPORTANT =
            createTextAttributesKey("CSS_IMPORTANT", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey CSS_COMMENT =
            createTextAttributesKey("CSS_COMMENT", DefaultLanguageHighlighterColors.BLOCK_COMMENT);

    public static final TextAttributesKey CSS_AT_RULE =
            createTextAttributesKey("CSS_AT_RULE", DefaultLanguageHighlighterColors.KEYWORD);
    // SQL in MyBatis / iBatis mapper XML
    public static final TextAttributesKey SQL_KEYWORD =
            createTextAttributesKey("MYBATIS_SQL_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD);

    public static final TextAttributesKey SQL_FUNCTION =
            createTextAttributesKey("MYBATIS_SQL_FUNCTION", DefaultLanguageHighlighterColors.FUNCTION_CALL);

    public static final TextAttributesKey SQL_STRING =
            createTextAttributesKey("MYBATIS_SQL_STRING", DefaultLanguageHighlighterColors.STRING);

    public static final TextAttributesKey SQL_NUMBER =
            createTextAttributesKey("MYBATIS_SQL_NUMBER", DefaultLanguageHighlighterColors.NUMBER);

    public static final TextAttributesKey SQL_COMMENT =
            createTextAttributesKey("MYBATIS_SQL_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT);

    public static final TextAttributesKey SQL_PARAMETER =
            createTextAttributesKey("MYBATIS_PARAMETER", DefaultLanguageHighlighterColors.INSTANCE_FIELD);

    public static final TextAttributesKey SQL_SUBSTITUTION =
            createTextAttributesKey("MYBATIS_SUBSTITUTION", DefaultLanguageHighlighterColors.METADATA);

    private JspHighlightColors() {
    }
}
