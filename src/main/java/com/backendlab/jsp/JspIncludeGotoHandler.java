package com.backendlab.jsp;

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleUtilCore;
import com.intellij.openapi.roots.ModuleRootManager;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ctrl+Click / Ctrl+B on the path of an include jumps to the included file:
 * <pre>
 *   &lt;%@ include file="/WEB-INF/views/common/header.jsp" %&gt;
 *   &lt;jsp:include page="menu.jsp" /&gt;
 *   &lt;jsp:forward page="/login.jsp" /&gt;
 *   &lt;c:import url="/WEB-INF/views/footer.jsp" /&gt;
 *   &lt;jsp:directive.include file="header.jspf" /&gt;
 * </pre>
 * Absolute paths ("/...") are resolved against the web application root: the directory that holds
 * WEB-INF above the current file, then the usual Maven/Gradle web roots of the module.
 */
public class JspIncludeGotoHandler implements GotoDeclarationHandler {

    // group(1) = path inside the quotes
    static final Pattern INCLUDE_PATH = Pattern.compile(
            "(?:<%@\\s*include\\b[^%]*?\\bfile"
                    + "|<jsp:directive\\.include\\b[^>]*?\\bfile"
                    + "|<jsp:(?:include|forward)\\b[^>]*?\\bpage"
                    + "|<c:import\\b[^>]*?\\burl"
                    + ")\\s*=\\s*[\"']([^\"'<>${}?#]+)[\"']");

    private static final String[] WEB_ROOTS = {"src/main/webapp", "web", "WebContent", "WebRoot", "webapp"};

    @Override
    public PsiElement @Nullable [] getGotoDeclarationTargets(@Nullable PsiElement sourceElement, int offset,
                                                             Editor editor) {
        if (sourceElement == null) return null;
        PsiFile file = sourceElement.getContainingFile();
        if (!JspFiles.isJsp(file)) return null;

        String path = includePathAt(file.getText(), offset);
        if (path == null) return null;

        VirtualFile target = resolve(file, path);
        if (target == null) return null;
        PsiFile psi = PsiManager.getInstance(file.getProject()).findFile(target);
        return psi == null ? null : new PsiElement[]{psi};
    }

    /** The include path whose text covers {@code offset}, or null. */
    @Nullable
    static String includePathAt(@NotNull String text, int offset) {
        // Only scan the neighbourhood of the caret; include tags are short
        int from = Math.max(0, offset - 300);
        int to = Math.min(text.length(), offset + 300);
        Matcher matcher = INCLUDE_PATH.matcher(text);
        matcher.region(from, to);
        while (matcher.find()) {
            if (offset >= matcher.start(1) && offset <= matcher.end(1)) {
                return matcher.group(1).trim();
            }
        }
        return null;
    }

    @Nullable
    static VirtualFile resolve(@NotNull PsiFile file, @NotNull String path) {
        VirtualFile current = file.getOriginalFile().getVirtualFile();
        if (current == null) return null;

        if (!path.startsWith("/")) {
            VirtualFile dir = current.getParent();
            return dir == null ? null : dir.findFileByRelativePath(path);
        }

        String relative = path.substring(1);
        for (VirtualFile root : webRoots(file, current)) {
            VirtualFile found = root.findFileByRelativePath(relative);
            if (found != null && !found.isDirectory()) {
                return found;
            }
        }
        return null;
    }

    private static List<VirtualFile> webRoots(@NotNull PsiFile file, @NotNull VirtualFile current) {
        Set<VirtualFile> roots = new LinkedHashSet<>();

        // 1. Directory that contains WEB-INF, walking up from the current file
        for (VirtualFile dir = current.getParent(); dir != null; dir = dir.getParent()) {
            if (dir.findChild("WEB-INF") != null) {
                roots.add(dir);
                break;
            }
        }

        // 2. Conventional web roots under the module / project content roots
        List<VirtualFile> contentRoots = new ArrayList<>();
        Module module = ModuleUtilCore.findModuleForFile(current, file.getProject());
        if (module != null) {
            contentRoots.addAll(List.of(ModuleRootManager.getInstance(module).getContentRoots()));
        }
        contentRoots.addAll(List.of(ProjectRootManager.getInstance(file.getProject()).getContentRoots()));
        for (VirtualFile contentRoot : contentRoots) {
            for (String webRoot : WEB_ROOTS) {
                VirtualFile candidate = contentRoot.findFileByRelativePath(webRoot);
                if (candidate != null && candidate.isDirectory()) {
                    roots.add(candidate);
                }
            }
            roots.add(contentRoot);
        }
        return new ArrayList<>(roots);
    }
}
