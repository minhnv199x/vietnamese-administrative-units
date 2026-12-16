package vn.pmtn.vnadmin.normalization.text;

import java.text.Normalizer;
import java.util.Arrays;

/**
 * VADS step 2: Unicode NFC, whitespace collapsing and trimming. Unlike the legacy {@code TextNormalizer} it never
 * touches {@code /}, {@code -} or {@code .}, which are part of house numbers and building codes.
 */
public class VadsTextPreprocessor {

    public PreprocessedText process(String raw) {
        String input = raw == null ? "" : raw;
        StringBuilder out = new StringBuilder(input.length());
        int[] starts = new int[input.length() * 2 + 1];
        int[] ends = new int[input.length() * 2 + 1];

        int i = 0;
        int n = input.length();
        while (i < n) {
            char c = input.charAt(i);
            if (isSpace(c)) {
                int j = i;
                while (j < n && isSpace(input.charAt(j))) j++;
                if (!out.isEmpty() && out.charAt(out.length() - 1) != ' ') {
                    starts[out.length()] = i;
                    ends[out.length()] = j;
                    out.append(' ');
                }
                i = j;
                continue;
            }
            int j = i + Character.charCount(input.codePointAt(i));
            while (j < n && isCombining(input.charAt(j))) j++;
            String run = mapPunctuation(Normalizer.normalize(input.substring(i, j), Normalizer.Form.NFC));
            for (int k = 0; k < run.length(); k++) {
                if (out.length() >= starts.length) {
                    starts = Arrays.copyOf(starts, starts.length * 2);
                    ends = Arrays.copyOf(ends, ends.length * 2);
                }
                starts[out.length()] = i;
                ends[out.length()] = j;
                out.append(run.charAt(k));
            }
            i = j;
        }

        int begin = 0;
        int end = out.length();
        while (begin < end && isTrimmable(out.charAt(begin))) begin++;
        while (end > begin && isTrimmable(out.charAt(end - 1))) end--;
        if (end - begin > 1 && out.charAt(end - 1) == '.' && Character.isLetter(out.charAt(end - 2))
                && !isShortAbbreviationBefore(out, end - 1)) {
            end--;
            while (end > begin && isTrimmable(out.charAt(end - 1))) end--;
        }

        String text = out.substring(begin, end);
        return new PreprocessedText(input, text,
                Arrays.copyOfRange(starts, begin, end), Arrays.copyOfRange(ends, begin, end));
    }

    /** Keeps the dot of a trailing abbreviation such as "TP." so the tokenizer still sees it. */
    private static boolean isShortAbbreviationBefore(CharSequence s, int dotIndex) {
        int k = dotIndex - 1;
        while (k >= 0 && Character.isLetter(s.charAt(k))) k--;
        return dotIndex - 1 - k <= 3;
    }

    private static boolean isTrimmable(char c) {
        return c == ' ' || c == ',' || c == ';' || c == '|';
    }

    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || c == '\u00A0' || c == '\u2007' || c == '\u202F';
    }

    private static boolean isCombining(char c) {
        int type = Character.getType(c);
        return type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    private static String mapPunctuation(String s) {
        return s.replace('\u2019', '\'').replace('\u2018', '\'')
                .replace('\u201C', '"').replace('\u201D', '"')
                .replace('\uFF0C', ',').replace('\uFF1B', ';')
                .replace('\uFF08', '(').replace('\uFF09', ')');
    }
}
