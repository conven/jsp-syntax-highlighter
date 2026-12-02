package com.backendlab.jsp;

import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.fileTypes.UnknownFileType;
import com.intellij.openapi.fileTypes.impl.AbstractFileType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Maps .jsp/.jspf/.jspx to the HTML file type so the annotator and injector can work on them.
 * <p>
 * Only touches an extension that no real file type has claimed
 * (Community Edition's "JSP (syntax highlighting only)" placeholder does not count):
 * <ul>
 *   <li>IDEs with native JSP support (IntelliJ IDEA Ultimate) keep their own JSP file type.</li>
 *   <li>If the user re-assigned the extension to something else, that choice is respected on every restart.</li>
 * </ul>
 * Versions up to 1.0.1 forced the HTML mapping even in Ultimate; that is undone once.
 */
public class JspFileTypeMappingStartup implements ProjectActivity {

    static final String[] JSP_EXTENSIONS = {"jsp", "jspf", "jspx"};

    private static final String ULTIMATE_REPAIR_DONE = "com.backendlab.jsp-highlighter.ultimateMappingRepaired";

    @Nullable
    @Override
    public Object execute(@NotNull Project project, @NotNull Continuation<? super Unit> continuation) {
        ApplicationManager.getApplication().invokeLater(() ->
                ApplicationManager.getApplication().runWriteAction(() -> apply(FileTypeManager.getInstance())));
        return Unit.INSTANCE;
    }

    static void apply(@NotNull FileTypeManager fileTypeManager) {
        FileType nativeJsp = nativeFileType(fileTypeManager, "JSP");
        if (nativeJsp != null) {
            repairUltimateMappingOnce(fileTypeManager, nativeJsp);
            return;
        }
        for (String extension : JSP_EXTENSIONS) {
            if (isUnclaimed(fileTypeManager.getFileTypeByExtension(extension))) {
                fileTypeManager.associateExtension(HtmlFileType.INSTANCE, extension);
            }
        }
    }

    private static void repairUltimateMappingOnce(@NotNull FileTypeManager fileTypeManager, @NotNull FileType nativeJsp) {
        PropertiesComponent properties = PropertiesComponent.getInstance();
        if (properties.getBoolean(ULTIMATE_REPAIR_DONE)) {
            return;
        }
        FileType nativeJspx = nativeFileType(fileTypeManager, "JSPX");
        for (String extension : JSP_EXTENSIONS) {
            if (fileTypeManager.getFileTypeByExtension(extension) != HtmlFileType.INSTANCE) {
                continue;
            }
            FileType owner = "jspx".equals(extension) && nativeJspx != null ? nativeJspx : nativeJsp;
            fileTypeManager.removeAssociatedExtension(HtmlFileType.INSTANCE, extension);
            fileTypeManager.associateExtension(owner, extension);
        }
        properties.setValue(ULTIMATE_REPAIR_DONE, true);
    }

    /**
     * A real language file type (IntelliJ IDEA Ultimate's JSP support), or null.
     * Community Edition ships a "JSP (syntax highlighting only)" custom file type with no extensions;
     * that one does not count.
     */
    @Nullable
    static FileType nativeFileType(@NotNull FileTypeManager fileTypeManager, @NotNull String name) {
        FileType type = fileTypeManager.findFileTypeByName(name);
        if (type == null || type instanceof UnknownFileType || type instanceof AbstractFileType) {
            return null;
        }
        return type;
    }

    /**
     * No file type, or Community Edition's built-in "JSP (syntax highlighting only)" placeholder,
     * which claims .jsp / .jspf by default but only colors keywords and strings.
     */
    static boolean isUnclaimed(@NotNull FileType current) {
        return current instanceof UnknownFileType || isSyntaxOnlyPlaceholder(current);
    }

    static boolean isSyntaxOnlyPlaceholder(@NotNull FileType type) {
        return type instanceof AbstractFileType
                && ("JSP".equalsIgnoreCase(type.getName()) || "JSPX".equalsIgnoreCase(type.getName()));
    }
}
