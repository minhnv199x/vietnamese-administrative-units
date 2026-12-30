package vn.pmtn.vnadmin.normalization.text;

import java.util.ArrayList;
import java.util.List;

/**
 * When an address uses {@code -}/{@code _}/{@code .} as field separators more than three times,
 * rewrite those marks to commas before VADS parsing. Code hyphens ({@code B6-04}, {@code 121-123})
 * and abbreviation dots ({@code P.}, {@code TP.}) stay intact and do not count toward the threshold.
 */
public final class SeparatorRewrite {

    static final int SEPARATOR_THRESHOLD = 3;

    private SeparatorRewrite() {
    }

    public static String rewriteIfNeeded(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        List<int[]> separators = findSeparators(raw);
        if (separators.size() <= SEPARATOR_THRESHOLD) {
            return raw;
        }
        StringBuilder out = new StringBuilder(raw.length() + separators.size());
        int cursor = 0;
        for (int[] sep : separators) {
            out.append(raw, cursor, sep[0]);
            out.append(',');
            cursor = sep[1];
            if (cursor < raw.length()) {
                char next = raw.charAt(cursor);
                if (next != ' ' && next != ',') {
                    out.append(' ');
                }
            }
        }
        out.append(raw, cursor, raw.length());
        return out.toString();
    }

    private static List<int[]> findSeparators(String raw) {
        List<int[]> separators = new ArrayList<>();
        int i = 0;
        int n = raw.length();
        while (i < n) {
            char c = raw.charAt(i);
            if (c == '.') {
                if (isKeptDot(raw, i)) {
                    i++;
                    continue;
                }
                int j = i + 1;
                while (j < n && raw.charAt(j) == '.') {
                    j++;
                }
                separators.add(new int[] {i, j});
                i = j;
                continue;
            }
            if (c == '-' || c == '_') {
                if (!isKeptCodeMark(raw, i)) {
                    separators.add(new int[] {i, i + 1});
                }
                i++;
                continue;
            }
            i++;
        }
        return separators;
    }

    /** {@code 121-123}, {@code B6-04}, {@code BT06-15} stay one code token. */
    private static boolean isKeptCodeMark(String raw, int index) {
        String left = tokenLeft(raw, index);
        String right = tokenRight(raw, index);
        return isCodeToken(left) && isCodeToken(right);
    }

    private static boolean isKeptDot(String raw, int index) {
        if (index > 0 && index + 1 < raw.length()
                && Character.isDigit(raw.charAt(index - 1))
                && Character.isDigit(raw.charAt(index + 1))) {
            return true;
        }
        int start = index;
        while (start > 0 && Character.isLetter(raw.charAt(start - 1))) {
            start--;
        }
        int letters = index - start;
        if (letters < 1 || letters > 3) {
            return false;
        }
        if (start > 0 && Character.isLetterOrDigit(raw.charAt(start - 1))) {
            return false;
        }
        return true;
    }

    private static String tokenLeft(String raw, int index) {
        int i = index;
        while (i > 0 && isCodeChar(raw.charAt(i - 1))) {
            i--;
        }
        return raw.substring(i, index);
    }

    private static String tokenRight(String raw, int index) {
        int i = index + 1;
        int n = raw.length();
        while (i < n && isCodeChar(raw.charAt(i))) {
            i++;
        }
        return raw.substring(index + 1, i);
    }

    private static boolean isCodeChar(char c) {
        return Character.isLetterOrDigit(c);
    }

    private static boolean isCodeToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        boolean digit = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (!isCodeChar(c)) {
                return false;
            }
            if (Character.isDigit(c)) {
                digit = true;
            }
        }
        return digit;
    }
}
