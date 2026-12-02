package com.backendlab.jsp;

import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.psi.xml.XmlAttribute;
import com.intellij.psi.xml.XmlAttributeValue;
import com.intellij.psi.xml.XmlDocument;
import com.intellij.psi.xml.XmlFile;
import com.intellij.psi.xml.XmlTag;
import com.intellij.psi.xml.XmlText;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL highlighting in MyBatis ({@code <mapper>}) and iBatis ({@code <sqlMap>}) XML files:
 * statement bodies, including the text inside dynamic tags ({@code <if>}, {@code <where>}, {@code <foreach>} ...),
 * and the OGNL conditions in {@code test="..."}.
 * Steps aside where another plugin has already injected a language (e.g. SQL support in IntelliJ IDEA Ultimate).
 */
public class MyBatisAnnotator implements Annotator, DumbAware {

    static final Set<String> MAPPER_ROOTS = Set.of("mapper", "sqlMap");

    static final Set<String> STATEMENT_TAGS = Set.of(
            "select", "insert", "update", "delete", "sql", "selectKey", "statement", "procedure");

    private static final Pattern CDATA_MARKER = Pattern.compile("<!\\[CDATA\\[|]]>");

    // test="name != null and name != ''": keywords, strings, numbers
    private static final Pattern OGNL_TOKEN = Pattern.compile(
            "('(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\")"
                    + "|\\b(and|or|not|null|true|false|eq|neq|lt|lte|gt|gte|instanceof|in)\\b"
                    + "|\\b(\\d+(?:\\.\\d+)?)\\b"
                    + "|\\b([A-Za-z_]\\w*)\\s*(?=\\()");

    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        if (element instanceof XmlText xmlText) {
            if (isInsideStatement(xmlText) && !hasInjection(xmlText)) {
                highlightSql(xmlText, holder);
            }
        } else if (element instanceof XmlAttributeValue value) {
            if (value.getParent() instanceof XmlAttribute attribute && "test".equals(attribute.getName())
                    && isMapperFile(value.getContainingFile())) {
                highlightCondition(value, holder);
            }
        }
    }

    static boolean isMapperFile(PsiFile file) {
        if (!(file instanceof XmlFile xmlFile)) {
            return false;
        }
        XmlDocument document = xmlFile.getDocument();
        XmlTag root = document == null ? null : document.getRootTag();
        return root != null && MAPPER_ROOTS.contains(root.getName());
    }

    private static boolean isInsideStatement(XmlText text) {
        for (XmlTag tag = text.getParentTag(); tag != null; tag = tag.getParentTag()) {
            if (STATEMENT_TAGS.contains(tag.getName())) {
                return tag.getParentTag() != null && isMapperFile(text.getContainingFile());
            }
        }
        return false;
    }

    private static boolean hasInjection(XmlText text) {
        if (!(text instanceof PsiLanguageInjectionHost host)) {
            return false;
        }
        return InjectedLanguageManager.getInstance(text.getProject()).getInjectedPsiFiles(host) != null;
    }

    private static void highlightSql(XmlText xmlText, AnnotationHolder holder) {
        String text = xmlText.getText();
        int base = xmlText.getTextRange().getStartOffset();
        boolean[] mask = new boolean[text.length()];
        Matcher cdata = CDATA_MARKER.matcher(text);
        while (cdata.find()) {
            for (int i = cdata.start(); i < cdata.end(); i++) {
                mask[i] = true;
            }
        }
        SqlHighlighter.highlight(text, 0, text.length(), mask, sink(holder, base));
    }

    private static void highlightCondition(XmlAttributeValue value, AnnotationHolder holder) {
        String text = value.getText();
        int base = value.getTextRange().getStartOffset();
        TextRange range = value.getValueTextRange().shiftLeft(base);
        HighlightSink sink = sink(holder, base);
        Matcher m = OGNL_TOKEN.matcher(text).region(range.getStartOffset(), range.getEndOffset());
        while (m.find()) {
            if (m.group(1) != null) {
                sink.add(m.start(1), m.end(1), JspHighlightColors.SQL_STRING);
            } else if (m.group(2) != null) {
                sink.add(m.start(2), m.end(2), JspHighlightColors.SQL_KEYWORD);
            } else if (m.group(3) != null) {
                sink.add(m.start(3), m.end(3), JspHighlightColors.SQL_NUMBER);
            } else if (m.group(4) != null) {
                sink.add(m.start(4), m.end(4), JspHighlightColors.SQL_FUNCTION);
            }
        }
    }

    private static HighlightSink sink(AnnotationHolder holder, int base) {
        return (start, end, key) -> holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
                .range(new TextRange(base + start, base + end))
                .textAttributes(key)
                .create();
    }
}
