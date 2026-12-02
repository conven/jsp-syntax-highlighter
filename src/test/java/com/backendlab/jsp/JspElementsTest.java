package com.backendlab.jsp;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

/** JSP elements: directive and scriptlet coloring, and HTML parser errors JSP makes meaningless. */
public class JspElementsTest extends BasePlatformTestCase {

    private List<String> spans(String text) {
        List<String> out = new ArrayList<>();
        JspAnnotator.highlight(text, JspAnnotator.buildTagPattern(JspAnnotator.collectTagPrefixes(text)), false, false,
                (s, e, k) -> out.add(text.substring(s, e) + " " + k.getExternalName()));
        return out;
    }

    public void testDirectiveDelimitersShareOneColor() {
        List<String> s = spans("<%@ taglib prefix=\"c\" uri=\"http://java.sun.com/jsp/jstl/core\" %>\n");
        assertEquals(List.of(
                "<%@ JSP_DIRECTIVE", "taglib JSP_DIRECTIVE",
                "prefix JSP_DIRECTIVE_ATTRIBUTE", "\"c\" JSP_DIRECTIVE_VALUE",
                "uri JSP_DIRECTIVE_ATTRIBUTE", "\"http://java.sun.com/jsp/jstl/core\" JSP_DIRECTIVE_VALUE",
                "%> JSP_DIRECTIVE"), s);
    }

    public void testScriptletDelimitersShareOneColor() {
        List<String> s = spans("<% int a = 1; %><%= a %><%! int b; %><%-- <% x %> --%>");
        assertEquals(List.of(
                "<%-- <% x %> --%> JSP_COMMENT",
                "<% JSP_SCRIPTLET_DELIMITER", "%> JSP_SCRIPTLET_DELIMITER",
                "<%= JSP_SCRIPTLET_DELIMITER", "%> JSP_SCRIPTLET_DELIMITER",
                "<%! JSP_SCRIPTLET_DELIMITER", "%> JSP_SCRIPTLET_DELIMITER"), s);
    }

    public void testDoctypeAfterDirectivesIsNotAnError() {
        ApplicationManager.getApplication().runWriteAction(() ->
                FileTypeManager.getInstance().associateExtension(HtmlFileType.INSTANCE, "jsp"));
        String text = """
                <%@ page contentType="text/html;charset=UTF-8" language="java" %>
                <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
                <!DOCTYPE html>
                <html lang="ko"><head><title>x</title></head></html>
                """;
        myFixture.configureByText("page.jsp", text);
        assertEmpty(errors());

        myFixture.configureByText("page.html", text);
        assertFalse("HTML files keep the parser's error", errors().isEmpty());
    }

    private List<String> errors() {
        List<String> out = new ArrayList<>();
        for (HighlightInfo i : myFixture.doHighlighting()) {
            if (i.getSeverity() == HighlightSeverity.ERROR) {
                out.add(i.getDescription());
            }
        }
        return out;
    }
}
