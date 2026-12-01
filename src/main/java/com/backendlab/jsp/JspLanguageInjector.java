package com.backendlab.jsp;

import com.intellij.lang.Language;
import com.intellij.lang.injection.MultiHostInjector;
import com.intellij.lang.injection.MultiHostRegistrar;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiLanguageInjectionHost;
import com.intellij.psi.xml.XmlTag;
import com.intellij.psi.xml.XmlText;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Injects languages into JSP file regions:
 * - {@code <script>} tags → JavaScript
 * - {@code <style>} tags → CSS
 * - {@code <% %>, <%= %>, <%! %>} scriptlets → Java
 */
public class JspLanguageInjector implements MultiHostInjector {

    private static final Pattern SCRIPTLET_PATTERN =
            Pattern.compile("(<%=|<%!|<%)([\\s\\S]*?)(%>)");

    private static boolean isJspFile(@NotNull PsiElement element) {
        PsiFile file = element.getContainingFile();
        if (file == null) return false;
        String name = file.getName().toLowerCase();
        return name.endsWith(".jsp") || name.endsWith(".jspf") || name.endsWith(".jspx");
    }

    @Override
    public void getLanguagesToInject(@NotNull MultiHostRegistrar registrar,
                                     @NotNull PsiElement context) {
        if (!isJspFile(context)) return;

        if (context instanceof XmlTag) {
            injectIntoTag(registrar, (XmlTag) context);
        } else if (context instanceof XmlText) {
            injectJavaIntoScriptlets(registrar, (XmlText) context);
        }
    }

    private void injectIntoTag(@NotNull MultiHostRegistrar registrar, @NotNull XmlTag tag) {
        String tagName = tag.getName().toLowerCase();

        Language language;
        if ("script".equals(tagName)) {
            String type = tag.getAttributeValue("type");
            if (type != null && !type.isEmpty()
                    && !type.contains("javascript") && !type.contains("ecmascript")) {
                return;
            }
            // Try JavaScript first, then ECMAScript 6 (Community Edition fallback)
            language = Language.findLanguageByID("JavaScript");
            if (language == null) {
                language = Language.findLanguageByID("ECMAScript 6");
            }
        } else if ("style".equals(tagName)) {
            language = Language.findLanguageByID("CSS");
        } else {
            return;
        }

        // If no language plugin is available, skip injection.
        // The JspAnnotator will provide regex-based highlighting as fallback.
        if (language == null) return;

        XmlText[] textElements = tag.getValue().getTextElements();
        if (textElements.length == 0) return;

        boolean hasContent = false;
        for (XmlText textElement : textElements) {
            if (textElement instanceof PsiLanguageInjectionHost && textElement.getTextLength() > 0) {
                hasContent = true;
                break;
            }
        }
        if (!hasContent) return;

        registrar.startInjecting(language);
        for (XmlText textElement : textElements) {
            if (textElement instanceof PsiLanguageInjectionHost && textElement.getTextLength() > 0) {
                registrar.addPlace(null, null,
                        (PsiLanguageInjectionHost) textElement,
                        new TextRange(0, textElement.getTextLength()));
            }
        }
        registrar.doneInjecting();
    }

    private void injectJavaIntoScriptlets(@NotNull MultiHostRegistrar registrar,
                                          @NotNull XmlText textElement) {
        if (!(textElement instanceof PsiLanguageInjectionHost)) return;

        Language java = Language.findLanguageByID("JAVA");
        if (java == null) return;

        String text = textElement.getText();
        Matcher matcher = SCRIPTLET_PATTERN.matcher(text);

        boolean started = false;
        while (matcher.find()) {
            // Skip directives <%@ and comments <%--
            if (text.startsWith("<%@", matcher.start()) || text.startsWith("<%--", matcher.start())) {
                continue;
            }

            String opener = matcher.group(1);
            int contentStart = matcher.start(2);
            int contentEnd = matcher.end(2);

            if (contentEnd <= contentStart) continue;

            if (!started) {
                registrar.startInjecting(java);
                started = true;
            }

            String prefix;
            String suffix;
            switch (opener) {
                case "<%=":
                    prefix = "class _Jsp{Object _expr=";
                    suffix = ";}";
                    break;
                case "<%!":
                    prefix = "class _Jsp{";
                    suffix = "}";
                    break;
                default:
                    prefix = "class _Jsp{void _service()throws Exception{";
                    suffix = "}}";
                    break;
            }

            registrar.addPlace(prefix, suffix,
                    (PsiLanguageInjectionHost) textElement,
                    new TextRange(contentStart, contentEnd));
        }

        if (started) {
            registrar.doneInjecting();
        }
    }

    @Override
    public @NotNull List<? extends Class<? extends PsiElement>> elementsToInjectIn() {
        return Arrays.asList(XmlTag.class, XmlText.class);
    }
}
