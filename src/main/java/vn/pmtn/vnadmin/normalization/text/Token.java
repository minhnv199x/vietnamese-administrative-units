package vn.pmtn.vnadmin.normalization.text;

/**
 * A word or separator of the preprocessed text.
 *
 * @param start  start index in {@link PreprocessedText#text()}
 * @param end    exclusive end index in {@link PreprocessedText#text()}
 * @param bare   text without trailing dots ("P." → "P")
 * @param dotted the word ended with a dot
 * @param form   folded form of {@code bare}
 */
public record Token(String text, int start, int end, boolean separator, String bare, boolean dotted, TextForm form) {

    public static Token separator(String text, int start, int end) {
        return new Token(text, start, end, true, text, false, new TextForm("", ""));
    }

    public static Token word(String text, int start, int end) {
        String bare = text;
        while (bare.length() > 1 && bare.endsWith(".")) bare = bare.substring(0, bare.length() - 1);
        return new Token(text, start, end, false, bare, bare.length() != text.length(), VadsText.form(bare));
    }
}
