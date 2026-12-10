package com.example.dpd1;

/** Shared archive naming rule. Input/database names are never changed. */
public final class ProcessedFiles {
    private ProcessedFiles() { }

    public static String processedName(String originalName) {
        int dot = originalName.lastIndexOf('.');
        return dot <= 0
                ? originalName + "-processed"
                : originalName.substring(0, dot) + "-processed" + originalName.substring(dot);
    }
}
