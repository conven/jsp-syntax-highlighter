package com.backendlab.jsp;

import com.intellij.lang.Commenter;
import com.intellij.lang.Language;
import com.intellij.lang.LanguageCommenters;
import com.intellij.lang.html.HTMLLanguage;
import com.intellij.lang.xml.XMLLanguage;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiFile;
import com.intellij.psi.templateLanguages.MultipleLangCommentProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Ctrl+/ and Ctrl+Shift+/ in the markup part of a JSP page insert a JSP comment {@code <%-- --%>}
 * (not sent to the browser) instead of an HTML comment {@code <!-- -->}.
 * Inside injected JavaScript / CSS / Java the language's own commenter is used.
 */
public class JspCommentProvider implements MultipleLangCommentProvider {

    static final Commenter JSP_COMMENTER = new Commenter() {
        @Override
        public @Nullable String getLineCommentPrefix() {
            return null;
        }

        @Override
        public @Nullable String getBlockCommentPrefix() {
            return "<%--";
        }

        @Override
        public @Nullable String getBlockCommentSuffix() {
            return "--%>";
        }

        @Override
        public @Nullable String getCommentedBlockCommentPrefix() {
            return null;
        }

        @Override
        public @Nullable String getCommentedBlockCommentSuffix() {
            return null;
        }
    };

    @Override
    public boolean canProcess(@NotNull PsiFile file, @NotNull FileViewProvider viewProvider) {
        return JspFiles.isJsp(file);
    }

    @Override
    public @Nullable Commenter getLineCommenter(@NotNull PsiFile file, @NotNull Editor editor,
                                                @NotNull Language lineStartLanguage,
                                                @NotNull Language lineEndLanguage) {
        if (!isMarkup(lineStartLanguage)) {
            return LanguageCommenters.INSTANCE.forLanguage(lineStartLanguage);
        }
        // The indentation of a line inside <% ... %> belongs to the HTML host, not to the injected Java,
        // so look at where the line's code actually starts.
        if (isInsideScriptlet(editor.getDocument().getCharsSequence(), firstCodeOffsetOfCaretLine(editor))) {
            Language java = Language.findLanguageByID("JAVA");
            Commenter javaCommenter = java == null ? null : LanguageCommenters.INSTANCE.forLanguage(java);
            if (javaCommenter != null) {
                return javaCommenter;
            }
        }
        return JSP_COMMENTER;
    }

    private static int firstCodeOffsetOfCaretLine(@NotNull Editor editor) {
        Document document = editor.getDocument();
        int line = document.getLineNumber(editor.getCaretModel().getOffset());
        CharSequence text = document.getCharsSequence();
        int offset = document.getLineStartOffset(line);
        int end = document.getLineEndOffset(line);
        while (offset < end && Character.isWhitespace(text.charAt(offset))) {
            offset++;
        }
        return offset;
    }

    /** True if {@code offset} lies between a scriptlet / declaration opener and its {@code %>}. */
    static boolean isInsideScriptlet(@NotNull CharSequence text, int offset) {
        String before = text.subSequence(0, Math.min(offset, text.length())).toString();
        int open = before.lastIndexOf("<%");
        if (open < 0 || before.lastIndexOf("%>") > open) {
            return false;
        }
        char kind = open + 2 < text.length() ? text.charAt(open + 2) : ' ';
        return kind != '@' && kind != '-' && kind != '=';
    }

    private static boolean isMarkup(Language language) {
        return language.isKindOf(HTMLLanguage.INSTANCE) || language.isKindOf(XMLLanguage.INSTANCE);
    }
}
