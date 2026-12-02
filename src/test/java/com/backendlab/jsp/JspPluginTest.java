package com.backendlab.jsp;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.lang.folding.FoldingDescriptor;
import com.intellij.lang.folding.LanguageFolding;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.fileTypes.PlainTextFileType;
import com.intellij.openapi.fileTypes.UnknownFileType;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class JspPluginTest extends BasePlatformTestCase {

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        mapJspToHtml();
    }

    private static void mapJspToHtml() {
        ApplicationManager.getApplication().runWriteAction(() -> {
            for (String ext : JspFileTypeMappingStartup.JSP_EXTENSIONS) {
                FileTypeManager.getInstance().associateExtension(HtmlFileType.INSTANCE, ext);
            }
        });
    }

    // ---------------------------------------------------------------- file type mapping

    public void testStartupMapsUnclaimedExtensionsAndRespectsUserChoice() {
        FileTypeManager ftm = FileTypeManager.getInstance();
        ApplicationManager.getApplication().runWriteAction(() -> {
            for (String ext : JspFileTypeMappingStartup.JSP_EXTENSIONS) {
                ftm.removeAssociatedExtension(HtmlFileType.INSTANCE, ext);
            }
            // A real Community install maps .jsp to its "JSP (syntax highlighting only)" placeholder
            ftm.associateExtension(ftm.findFileTypeByName("JSP"), "jsp");
            ftm.associateExtension(PlainTextFileType.INSTANCE, "jspx");   // user's own choice
        });
        try {
            assertTrue(JspFileTypeMappingStartup.isSyntaxOnlyPlaceholder(ftm.getFileTypeByExtension("jsp")));
            assertInstanceOf(ftm.getFileTypeByExtension("jspf"), UnknownFileType.class);
            assertNull("Community's 'JSP (syntax highlighting only)' type is not native JSP support",
                    JspFileTypeMappingStartup.nativeFileType(ftm, "JSP"));

            ApplicationManager.getApplication().runWriteAction(() -> JspFileTypeMappingStartup.apply(ftm));

            assertSame(HtmlFileType.INSTANCE, ftm.getFileTypeByExtension("jsp"));
            assertSame(HtmlFileType.INSTANCE, ftm.getFileTypeByExtension("jspf"));
            assertSame("A type the user picked is kept", PlainTextFileType.INSTANCE, ftm.getFileTypeByExtension("jspx"));
        } finally {
            ApplicationManager.getApplication().runWriteAction(() -> {
                ftm.removeAssociatedExtension(PlainTextFileType.INSTANCE, "jspx");
                ftm.removeAssociatedExtension(ftm.findFileTypeByName("JSP"), "jsp");
            });
            mapJspToHtml();
        }
    }

    // ---------------------------------------------------------------- highlighting

    private List<String> highlightedTexts(String fileName, String text) {
        myFixture.configureByText(fileName, text);
        List<HighlightInfo> infos = myFixture.doHighlighting();
        return infos.stream()
                .filter(i -> i.forcedTextAttributesKey == JspHighlightColors.JSTL_TAG)
                .map(i -> text.substring(i.getStartOffset(), i.getEndOffset()))
                .collect(Collectors.toList());
    }

    public void testStandardActionsAndCustomTaglibPrefixesAreHighlighted() {
        String text = """
                <%@ taglib prefix="ui" tagdir="/WEB-INF/tags/ui" %>
                <jsp:include page="menu.jsp"/>
                <ui:button label="Save"/>
                <unknown:tag/>
                """;
        List<String> tags = highlightedTexts("page.jsp", text);
        assertTrue(tags.toString(), tags.contains("jsp:include"));
        assertTrue(tags.toString(), tags.contains("ui:button"));
        assertFalse(tags.toString(), tags.contains("unknown:tag"));
    }

    public void testAttributeValueWithGreaterThanDoesNotCutTheTag() {
        String text = "<c:if test=\"${a > b}\" var=\"x\"></c:if>\n";
        myFixture.configureByText("page.jsp", text);
        List<String> attrs = myFixture.doHighlighting().stream()
                .filter(i -> i.forcedTextAttributesKey == JspHighlightColors.JSTL_ATTRIBUTE)
                .map(i -> text.substring(i.getStartOffset(), i.getEndOffset()))
                .collect(Collectors.toList());
        assertEquals(List.of("test", "var"), attrs);
    }

    public void testHtmlFilesAreNotTouched() {
        List<String> tags = highlightedTexts("page.html", "<c:if test=\"x\"></c:if>\n");
        assertEmpty(tags);
    }

    // ---------------------------------------------------------------- structural checks

    private List<String> problems(String fileName, String text) {
        myFixture.configureByText(fileName, text);
        return myFixture.doHighlighting().stream()
                .filter(i -> i.getDescription() != null
                        && (i.getDescription().equals(JspAnnotator.MSG_UNCLOSED_SCRIPTLET)
                        || i.getDescription().equals(JspAnnotator.MSG_NESTED_SCRIPTLET)
                        || i.getDescription().startsWith("Tag <")))
                .map(i -> i.getSeverity().getName() + ": " + i.getDescription())
                .collect(Collectors.toList());
    }

    public void testWellFormedPageHasNoProblems() {
        String text = """
                <%@ page contentType="text/html" %>
                <%-- a <% comment --%>
                <% int a = 1; %>
                <c:if test="${a > 0}">
                  <c:forEach var="i" items="${list}"><%= i %></c:forEach>
                  <c:out value="x"/>
                </c:if>
                """;
        assertEmpty(problems("page.jsp", text));
    }

    public void testUnclosedScriptletIsAnError() {
        List<String> p = problems("page.jsp", "<p>a</p>\n<% int a = 1;\n<p>b</p>\n");
        assertEquals(List.of("ERROR: " + JspAnnotator.MSG_UNCLOSED_SCRIPTLET), p);
    }

    public void testForgottenCloseBeforeNextScriptletIsAWarning() {
        List<String> p = problems("page.jsp", "<% int a = 1;\n<p/>\n<% int b = 2; %>\n");
        assertEquals(List.of("WARNING: " + JspAnnotator.MSG_NESTED_SCRIPTLET), p);
    }

    public void testUnclosedAndUnmatchedTags() {
        String text = """
                <c:if test="x">
                  <c:forEach items="y">
                </c:if>
                </c:choose>
                """;
        // </c:choose> is reported by the HTML parser itself; we only add the unclosed <c:forEach>
        List<String> p = problems("page.jsp", text);
        assertEquals(List.of("WARNING: " + String.format(JspAnnotator.MSG_UNCLOSED_TAG, "c:forEach")), p);
    }

    public void testFragmentsSkipTagBalance() {
        assertEmpty(problems("header.jspf", "<c:if test=\"x\">\n<p>open in header</p>\n"));
    }

    // ---------------------------------------------------------------- folding

    public void testMultiLineScriptletsAndCommentsFold() {
        myFixture.configureByText("page.jsp", """
                <%--
                  long comment
                --%>
                <%
                  int a = 1;
                %>
                <%! int f() {
                  return 1; } %>
                <% int oneLine = 1; %>
                """);
        // Goes through the HTML language's registered builders, so this also checks the plugin.xml registration
        FoldingDescriptor[] descriptors = LanguageFolding.buildFoldingDescriptors(
                LanguageFolding.INSTANCE.forLanguage(HTMLLanguage.INSTANCE),
                myFixture.getFile(), myFixture.getEditor().getDocument(), false);
        List<String> placeholders = Arrays.stream(descriptors)
                .map(FoldingDescriptor::getPlaceholderText)
                .filter(t -> t != null && t.startsWith("<%"))
                .collect(Collectors.toList());
        assertSameElements(placeholders, "<%-- ... --%>", "<% ... %>", "<%! ... %>");
    }

    // ---------------------------------------------------------------- commenting

    public void testLineCommentUsesJspComment() {
        myFixture.configureByText("page.jsp", "<div>\n  <p><caret>hello</p>\n</div>\n");
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE);
        String result = myFixture.getEditor().getDocument().getText();
        assertTrue(result, result.contains("<%--") && result.contains("--%>"));
        assertFalse(result, result.contains("<!--"));
    }

    public void testJavaInsideScriptletUsesJavaComment() {
        myFixture.configureByText("page.jsp", "<p>x</p>\n<%\n  int <caret>a = 1;\n%>\n");
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE);
        String result = myFixture.getEditor().getDocument().getText();
        assertTrue(result, result.contains("//") && !result.contains("<%--"));
    }

    public void testHtmlFileStillUsesHtmlComment() {
        myFixture.configureByText("page.html", "<p><caret>hello</p>\n");
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE);
        assertTrue(myFixture.getEditor().getDocument().getText().contains("<!--"));
    }

    // ---------------------------------------------------------------- include navigation

    private PsiElement[] gotoTargetsAt(PsiFile page, String marker) {
        myFixture.configureFromExistingVirtualFile(page.getVirtualFile());
        int offset = page.getText().indexOf(marker) + 2;
        PsiElement[] targets = new JspIncludeGotoHandler()
                .getGotoDeclarationTargets(page.findElementAt(offset), offset, myFixture.getEditor());
        return targets == null ? PsiElement.EMPTY_ARRAY : targets;
    }

    public void testIncludePathsNavigateToFiles() {
        myFixture.addFileToProject("src/main/webapp/WEB-INF/web.xml", "<web-app/>");
        PsiFile header = myFixture.addFileToProject("src/main/webapp/WEB-INF/views/common/header.jsp", "<p>h</p>");
        PsiFile menu = myFixture.addFileToProject("src/main/webapp/WEB-INF/views/menu.jsp", "<p>m</p>");
        PsiFile page = myFixture.addFileToProject("src/main/webapp/WEB-INF/views/page.jsp", """
                <%@ include file="/WEB-INF/views/common/header.jsp" %>
                <jsp:include page="menu.jsp"/>
                <c:import url="common/header.jsp"/>
                <jsp:include page="missing.jsp"/>
                """);

        assertSame(header, gotoTargetsAt(page, "/WEB-INF/views/common")[0]);
        assertSame(menu, gotoTargetsAt(page, "menu.jsp")[0]);
        assertSame(header, gotoTargetsAt(page, "common/header.jsp\"/>")[0]);
        assertEmpty(gotoTargetsAt(page, "missing.jsp"));
    }

    public void testIncludePathAtOnlyMatchesInsideThePath() {
        String text = "<%@ include file=\"/a/b.jsp\" %>";
        assertEquals("/a/b.jsp", JspIncludeGotoHandler.includePathAt(text, text.indexOf("b.jsp")));
        assertNull(JspIncludeGotoHandler.includePathAt(text, text.indexOf("include")));
    }
}
