package com.backendlab.jsp;

import com.intellij.ide.highlighter.HtmlFileType;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JspFileTypeMappingStartup implements ProjectActivity {

    @Nullable
    @Override
    public Object execute(@NotNull Project project, @NotNull Continuation<? super Unit> continuation) {
        ApplicationManager.getApplication().invokeLater(() ->
            ApplicationManager.getApplication().runWriteAction(() -> {
                FileTypeManager fileTypeManager = FileTypeManager.getInstance();
                fileTypeManager.associateExtension(HtmlFileType.INSTANCE, "jsp");
                fileTypeManager.associateExtension(HtmlFileType.INSTANCE, "jspf");
                fileTypeManager.associateExtension(HtmlFileType.INSTANCE, "jspx");
            })
        );
        return Unit.INSTANCE;
    }
}
