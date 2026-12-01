package com.backendlab.jsp;

import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.lang.injection.InjectedLanguageManager;
import org.jetbrains.annotations.Nullable;

/** Decides whether a PSI file is a JSP page handled by this plugin (by extension). */
final class JspFiles {

    private JspFiles() {
    }

    static boolean isJsp(@Nullable PsiFile file) {
        if (file == null) return false;
        return isJspName(file.getName());
    }

    static boolean isJspName(@Nullable String name) {
        if (name == null) return false;
        String lower = name.toLowerCase();
        return lower.endsWith(".jsp") || lower.endsWith(".jspf") || lower.endsWith(".jspx");
    }
}
