package com.backendlab.jsp;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

import static com.backendlab.jsp.JspHighlightColors.*;

public class EmbeddedCodeHighlightTest extends BasePlatformTestCase {

    private static String name(TextAttributesKey key) {
        return key.getExternalName();
    }

    private static List<String> js(String code) {
        List<String> out = new ArrayList<>();
        JsHighlighter.highlight(code, 0, code.length(), null, (s, e, k) -> out.add(code.substring(s, e) + " " + name(k)));
        return out;
    }

    private static List<String> css(String code) {
        List<String> out = new ArrayList<>();
        CssHighlighter.stylesheet(code, 0, code.length(), null, (s, e, k) -> out.add(code.substring(s, e) + " " + name(k)));
        return out;
    }

    private static void assertHas(List<String> spans, String... expected) {
        for (String e : expected) {
            assertTrue("missing <" + e + "> in " + spans, spans.contains(e));
        }
    }

    // ---------------------------------------------------------------- JavaScript

    public void testJsDeclarationsCallsAndProperties() {
        List<String> s = js("""
                function greet(name) { return name.trim(); }
                class Cart extends Store {}
                const add = (a, b) => a + b;
                var obj = { count: 1, label: 'x' };
                document.getElementById("x").value = add(1, 2);
                """);
        assertHas(s, "function JS_KEYWORD", "greet JS_FUNCTION_DECLARATION", "return JS_KEYWORD",
                "trim JS_FUNCTION_CALL", "Cart JS_CLASS_NAME", "add JS_FUNCTION_DECLARATION",
                "count JS_PROPERTY", "label JS_PROPERTY", "'x' JS_STRING", "document JS_GLOBAL",
                "getElementById JS_FUNCTION_CALL", "value JS_PROPERTY", "1 JS_NUMBER");
        assertFalse(s.toString(), s.contains("name JS_PROPERTY"));
    }

    public void testJsRegexVersusDivision() {
        List<String> s = js("var r = /a\\/[/]b/gi; var half = total / 2 / 1; if (/x/.test(v)) {}");
        assertHas(s, "/a\\/[/]b/gi JS_REGEXP", "/x/ JS_REGEXP", "2 JS_NUMBER");
        assertEquals(s.toString(), 2, s.stream().filter(x -> x.endsWith("JS_REGEXP")).count());
    }

    public void testJsStringsEscapesTemplatesAndComments() {
        List<String> s = js("""
                // line comment with 'quote'
                /* block
                   comment */
                var a = "tab\\there";
                var b = `sum \\${x + 1} done`;
                """);
        assertHas(s, "// line comment with 'quote' JS_COMMENT", "/* block\n   comment */ JS_COMMENT",
                "\"tab JS_STRING", "\\t JS_STRING_ESCAPE", "here\" JS_STRING",
                "`sum  JS_STRING", "\\${ JS_INTERPOLATION", "1 JS_NUMBER",
                "} JS_INTERPOLATION", " done` JS_STRING");
    }

    public void testJsNumbers() {
        assertHas(js("a = 0xFF + 1_000 + 1.5e-3 + 10n + .5;"),
                "0xFF JS_NUMBER", "1_000 JS_NUMBER", "1.5e-3 JS_NUMBER", "10n JS_NUMBER", ".5 JS_NUMBER");
    }

    // ---------------------------------------------------------------- CSS

    public void testCssSelectorsAndValues() {
        List<String> s = css("""
                /* comment */
                body, .card:hover > a[target="_blank"]::after, #main { color: #fff; margin: 0 -1.5em; }
                .x { background: url(/img/a.png) no-repeat; width: calc(100% - 2px) !important; --gap: 4px; gap: var(--gap); }
                """);
        assertHas(s, "/* comment */ CSS_COMMENT", "body CSS_SELECTOR", ".card CSS_CLASS", ":hover CSS_PSEUDO",
                "a CSS_SELECTOR", "target CSS_ATTRIBUTE", "\"_blank\" CSS_STRING", "::after CSS_PSEUDO",
                "#main CSS_ID", "color CSS_PROPERTY", "#fff CSS_COLOR", "0 CSS_NUMBER", "-1.5em CSS_NUMBER",
                "url CSS_FUNCTION", "/img/a.png CSS_STRING", "no-repeat CSS_VALUE", "calc CSS_FUNCTION",
                "100% CSS_NUMBER", "2px CSS_NUMBER", "!important CSS_IMPORTANT", "--gap CSS_PROPERTY",
                "4px CSS_NUMBER", "var CSS_FUNCTION");
    }

    public void testCssAtRulesNestingAndKeyframes() {
        List<String> s = css("""
                @import url("base.css");
                @media (max-width: 768px) { .container { width: 100%; } }
                @keyframes fade { from { opacity: 0; } 50% { opacity: .5; } }
                .menu { color: red; &:hover { color: blue; } }
                """);
        assertHas(s, "@import CSS_AT_RULE", "\"base.css\" CSS_STRING", "@media CSS_AT_RULE", "max-width CSS_VALUE",
                "768px CSS_NUMBER", ".container CSS_CLASS", "width CSS_PROPERTY", "@keyframes CSS_AT_RULE",
                "from CSS_SELECTOR", "50% CSS_NUMBER", "opacity CSS_PROPERTY", ".5 CSS_NUMBER",
                ".menu CSS_CLASS", ":hover CSS_PSEUDO", "blue CSS_VALUE", "red CSS_VALUE");
    }

    // ---------------------------------------------------------------- inside a JSP page

    private List<String> pageSpans(String text) {
        List<String> out = new ArrayList<>();
        JspAnnotator.highlight(text, JspAnnotator.buildTagPattern(JspAnnotator.collectTagPrefixes(text)), true, true,
                (s, e, k) -> out.add(text.substring(s, e) + " " + name(k)));
        return out;
    }

    public void testJspInsideScriptIsLeftToJsp() {
        String text = """
                <script>
                  <%-- not JS --%>
                  var u = '<%= user %>', n = ${count};
                  function f() { return 1; }
                </script>
                """;
        List<String> s = pageSpans(text);
        assertHas(s, "' JS_STRING", "<%= JSP_SCRIPTLET_DELIMITER", "count EL_EXPRESSION",
                "f JS_FUNCTION_DECLARATION", "<%-- not JS --%> JSP_COMMENT");
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.contains("user") && x.startsWith("'")));
        assertFalse("JS colors must not cover JSP parts: " + s,
                s.stream().anyMatch(x -> x.startsWith("not") || x.startsWith("count JS")));
    }

    public void testStyleAndEventAttributes() {
        String text = """
                <p style="color: red; margin: 0 <%= gap %>px">x</p>
                <button onclick="save(${id}); return false;" class="btn">ok</button>
                <script src="<%= ctx %>/app.js"></script>
                """;
        List<String> s = pageSpans(text);
        assertHas(s, "color CSS_PROPERTY", "red CSS_VALUE", "save JS_FUNCTION_CALL", "return JS_KEYWORD",
                "false JS_KEYWORD");
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.contains("app") && x.contains("JS_")));
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.startsWith("btn")));
    }

    public void testEscapedElIsAJavaScriptInterpolation() {
        List<String> s = pageSpans("<script>\nvar t = `of \\${total}`;\nvar n = 1;\n</script>\n");
        assertHas(s, "`of  JS_STRING", "\\${ JS_INTERPOLATION", "} JS_INTERPOLATION", "` JS_STRING", "1 JS_NUMBER");
        assertEquals(s.toString(), 2, s.stream().filter(x -> x.equals("var JS_KEYWORD")).count());
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.startsWith("${") || x.contains("EL_")));
    }

    public void testScriptTemplatesAreNotJavaScript() {
        List<String> s = pageSpans("<script type=\"text/template\">var x = 1;</script>\n");
        assertFalse(s.toString(), s.contains("var JS_KEYWORD"));
    }

    public void testCommentInsideScriptNoLongerDisablesTheBlock() {
        List<String> s = pageSpans("<script>\n<%-- note --%>\nvar a = 1;\n</script>\n");
        assertHas(s, "var JS_KEYWORD", "1 JS_NUMBER");
    }

    public void testEditorShowsFallbackHighlighting() {
        ApplicationManager.getApplication().runWriteAction(() ->
                FileTypeManager.getInstance().associateExtension(HtmlFileType.INSTANCE, "jsp"));
        String text = "<style>.a { color: red; }</style>\n<script>function go() {}</script>\n";
        myFixture.configureByText("page.jsp", text);
        List<String> keys = new ArrayList<>();
        for (HighlightInfo info : myFixture.doHighlighting()) {
            if (info.forcedTextAttributesKey != null) {
                keys.add(text.substring(info.getStartOffset(), info.getEndOffset()) + " " + name(info.forcedTextAttributesKey));
            }
        }
        assertHas(keys, ".a CSS_CLASS", "color CSS_PROPERTY", "go JS_FUNCTION_DECLARATION");
    }

    public void testHighlightingWorksWhileIndexing() {
        ApplicationManager.getApplication().runWriteAction(() ->
                FileTypeManager.getInstance().associateExtension(HtmlFileType.INSTANCE, "jsp"));
        String text = "<%@ page language=\"java\" %>\n<style>.a { color: red; }</style>\n<p>${x}</p>\n";
        myFixture.configureByText("page.jsp", text);
        List<String> keys = new ArrayList<>();
        ((com.intellij.codeInsight.daemon.impl.DaemonCodeAnalyzerImpl)
                com.intellij.codeInsight.daemon.DaemonCodeAnalyzer.getInstance(getProject()))
                .mustWaitForSmartMode(false, getTestRootDisposable());
        com.intellij.testFramework.DumbModeTestUtils.runInDumbModeSynchronously(getProject(), () -> {
            for (HighlightInfo info : myFixture.doHighlighting()) {
                if (info.forcedTextAttributesKey != null) {
                    keys.add(text.substring(info.getStartOffset(), info.getEndOffset()) + " "
                            + name(info.forcedTextAttributesKey));
                }
            }
        });
        assertHas(keys, "<%@ JSP_DIRECTIVE", ".a CSS_CLASS", "x EL_EXPRESSION");
    }

    public void testColorSettingsDemoIsMarkedUp() {
        String demo = new JspColorSettingsPage().getDemoText();
        for (String tag : new JspColorSettingsPage().getAdditionalHighlightingTagToDescriptorMap().keySet()) {
            int open = demo.split("<" + tag + ">", -1).length - 1;
            int close = demo.split("</" + tag + ">", -1).length - 1;
            assertEquals(tag, open, close);
        }
        assertTrue(demo.contains(">greet</"));
        assertTrue(demo.contains(">.card</"));
    }
}
