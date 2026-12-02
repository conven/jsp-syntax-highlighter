package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;

/** Receives highlighted ranges (offsets into the scanned text). */
@FunctionalInterface
interface HighlightSink {

    void add(int start, int end, TextAttributesKey key);

    /**
     * Emits {@code [start, end)} but leaves out the characters marked in {@code mask}
     * (JSP scriptlets, EL expressions and JSP comments embedded in JavaScript / CSS).
     */
    static void emitUnmasked(HighlightSink sink, boolean[] mask, int start, int end, TextAttributesKey key) {
        int s = -1;
        for (int i = start; i < end; i++) {
            boolean masked = mask != null && i < mask.length && mask[i];
            if (!masked && s < 0) {
                s = i;
            } else if (masked && s >= 0) {
                sink.add(s, i, key);
                s = -1;
            }
        }
        if (s >= 0 && s < end) {
            sink.add(s, end, key);
        }
    }
}
