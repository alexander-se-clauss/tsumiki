package dev.tsumiki.common;

/** Size limits shared by the commands. */
public final class Limits {

    /** Maximum length of a Markdown text (description, comment, sprint goal), about 200 KB. */
    public static final int MARKDOWN_MAX = 200_000;

    private Limits() {
    }
}
