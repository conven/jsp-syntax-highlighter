package com.backendlab.jsp;

import com.intellij.lang.ASTNode;
import com.intellij.lang.folding.FoldingBuilderEx;
import com.intellij.lang.folding.FoldingDescriptor;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Folds multi-line JSP comments {@code <%-- --%>} and multi-line scriptlets / declarations
 * {@code <% %>}, {@code <%! %>}. Registered for HTML; does nothing outside .jsp/.jspf/.jspx files.
 */
public class JspFoldingBuilder extends FoldingBuilderEx implements DumbAware {

    private static final Pattern COMMENT = Pattern.compile("<%--[\\s\\S]*?--%>");
    private static final Pattern SCRIPTLET = Pattern.compile("<%(!?)(?![-@=])[\\s\\S]*?%>");

    @Override
    public FoldingDescriptor @NotNull [] buildFoldRegions(@NotNull PsiElement root, @NotNull Document document,
                                                           boolean quick) {
        PsiFile file = root.getContainingFile();
        if (!JspFiles.isJsp(file) || root != file) {
            return FoldingDescriptor.EMPTY_ARRAY;
        }
        ASTNode node = root.getNode();
        if (node == null) {
            return FoldingDescriptor.EMPTY_ARRAY;
        }
        CharSequence text = document.getCharsSequence();
        List<FoldingDescriptor> result = new ArrayList<>();
        List<TextRange> comments = new ArrayList<>();

        Matcher comment = COMMENT.matcher(text);
        while (comment.find()) {
            TextRange range = new TextRange(comment.start(), comment.end());
            comments.add(range);
            if (spansLines(text, range)) {
                result.add(new FoldingDescriptor(node, range, null, "<%-- ... --%>"));
            }
        }

        Matcher scriptlet = SCRIPTLET.matcher(text);
        while (scriptlet.find()) {
            TextRange range = new TextRange(scriptlet.start(), scriptlet.end());
            if (insideAny(comments, range) || !spansLines(text, range)) {
                continue;
            }
            String placeholder = scriptlet.group(1).isEmpty() ? "<% ... %>" : "<%! ... %>";
            result.add(new FoldingDescriptor(node, range, null, placeholder));
        }
        return result.toArray(FoldingDescriptor.EMPTY_ARRAY);
    }

    private static boolean spansLines(CharSequence text, TextRange range) {
        for (int i = range.getStartOffset(); i < range.getEndOffset(); i++) {
            if (text.charAt(i) == '\n') return true;
        }
        return false;
    }

    private static boolean insideAny(List<TextRange> ranges, TextRange range) {
        for (TextRange r : ranges) {
            if (r.intersects(range)) return true;
        }
        return false;
    }

    @Nullable
    @Override
    public String getPlaceholderText(@NotNull ASTNode node) {
        return "...";
    }

    @Override
    public boolean isCollapsedByDefault(@NotNull ASTNode node) {
        return false;
    }
}
