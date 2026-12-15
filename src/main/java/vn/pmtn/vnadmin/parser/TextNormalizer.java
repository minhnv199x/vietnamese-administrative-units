package vn.pmtn.vnadmin.parser;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class TextNormalizer {

    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{Nd},]+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    private TextNormalizer() {}

    public static String unicodeNormalize(String text) {
        if (text == null) return null;
        String t = Normalizer.normalize(text, Normalizer.Form.NFC);
        t = t.replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"');
        t = t.replace("-", " - ");
        t = MULTI_SPACE.matcher(t).replaceAll(" ");
        t = t.replaceAll("'\\s+", "'");
        return t.trim();
    }

    public static String keyNormalize(String text, boolean decode) {
        if (text == null) return null;
        String t = decode ? removeDiacritics(text) : text;
        t = NON_WORD.matcher(t).replaceAll("");
        t = MULTI_SPACE.matcher(t).replaceAll(" ");
        return t.toLowerCase(Locale.ROOT).trim();
    }

    public static String keyNormalizeKeepComma(String text, boolean decode) {
        if (text == null) return null;
        String t = decode ? removeDiacritics(text) : text;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isLetterOrDigit(c) || c == ',' || c == '_') {
                sb.append(c);
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    public static String removeDiacritics(String text) {
        String n = Normalizer.normalize(text, Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D');
    }

    public static String replaceFromRight(String text, String old, String replacement) {
        if (text == null) return null;
        if (old == null || old.isEmpty()) return text.trim();
        int pos = text.lastIndexOf(old);
        if (pos < 0) return text.trim();
        return (text.substring(0, pos) + replacement + text.substring(pos + old.length())).trim();
    }

    /**
     * Removes {@code old} (matched on a diacritic-stripped view of {@code forText}) from the right,
     * preserving accented characters in {@code forText}. Does not borrow indices from {@code searchText},
     * which may drift in length (e.g. temporary placeholders).
     */
    public static String replaceFromRight(String searchText, String old, String replacement, String forText) {
        if (forText == null) return null;
        if (old == null || old.isEmpty()) return forText.trim();

        String forNorm = removeDiacritics(forText);
        int pos = forNorm.lastIndexOf(old);
        if (pos >= 0 && pos + old.length() <= forText.length()) {
            return (forText.substring(0, pos) + replacement + forText.substring(pos + old.length())).trim();
        }

        // Fallback when forText cannot be aligned by its own normalized form
        if (searchText != null
                && searchText.length() == forText.length()) {
            int aligned = searchText.lastIndexOf(old);
            if (aligned >= 0 && aligned + old.length() <= forText.length()) {
                return (forText.substring(0, aligned) + replacement
                        + forText.substring(aligned + old.length())).trim();
            }
        }
        return forText.trim();
    }

    public static String extractStreet(String address, String addressKey, String highestLevelKeyword) {
        String streetKeyPart;
        if (highestLevelKeyword != null && !highestLevelKeyword.isBlank()) {
            String[] splitByKeyword = addressKey.split(Pattern.quote(highestLevelKeyword), 2);
            String before = splitByKeyword[0];
            // Keep trailing empty segments (limit -1), matching Python str.split(',')
            // so ",ankhanh," → before ends with "," and last empty part is dropped, not the street.
            String[] commaParts = before.split(",", -1);
            if (commaParts.length > 1) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < commaParts.length - 1; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(commaParts[i]);
                }
                streetKeyPart = sb.toString();
            } else {
                streetKeyPart = before;
            }
        } else {
            streetKeyPart = addressKey.split(",", 2)[0].trim();
        }

        String addressNorm = keyNormalize(address, true);
        String streetKeyNorm = keyNormalize(streetKeyPart, true);
        StringBuilder common = new StringBuilder();
        int lim = Math.min(addressNorm.length(), streetKeyNorm.length());
        for (int i = 0; i < lim; i++) {
            if (addressNorm.charAt(i) == streetKeyNorm.charAt(i)) {
                common.append(addressNorm.charAt(i));
            } else {
                break;
            }
        }
        String commonPrefix = common.toString();
        StringBuilder match = new StringBuilder();
        for (int i = 0; i < address.length(); i++) {
            String temp = match.toString() + address.charAt(i);
            String tempKey = keyNormalize(temp, true);
            if (commonPrefix.startsWith(tempKey)) {
                match.append(address.charAt(i));
            } else {
                break;
            }
        }
        String result = match.toString().replaceAll("[\\s,.]+$", "").trim();
        if (result.isEmpty()) return null;
        return toTitleCase(result);
    }

    private static String toTitleCase(String text) {
        String[] words = text.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) sb.append(w.substring(1));
        }
        return sb.toString();
    }
}
