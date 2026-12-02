package com.backendlab.jsp;

import com.intellij.codeInsight.highlighting.HighlightErrorFilter;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * The HTML parser sees the JSP directives above {@code <!DOCTYPE html>} as page text and reports the doctype as
 * "Unexpected tokens". Directives produce no output, so in a JSP page the doctype is in the right place.
 */
public class JspHighlightErrorFilter extends HighlightErrorFilter {

    @Override
    public boolean shouldHighlightErrorElement(@NotNull PsiErrorElement element) {
        PsiFile file = element.getContainingFile();
        if (file == null || !JspFiles.isJsp(file)) {
            return true;
        }
        return !isDoctype(element.getText());
    }

    static boolean isDoctype(String text) {
        return text.stripLeading().toLowerCase(Locale.ROOT).startsWith("<!doctype");
    }
}
