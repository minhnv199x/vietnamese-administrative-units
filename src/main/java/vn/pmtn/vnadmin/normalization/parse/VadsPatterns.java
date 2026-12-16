package vn.pmtn.vnadmin.normalization.parse;

import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Shape tests for codes and house numbers; punctuation inside them is never altered (VADS 3.2, 5.x). */
public final class VadsPatterns {

    private static final Pattern CODE = Pattern.compile("^[\\p{L}\\p{Nd}]+(?:[/\\-.][\\p{L}\\p{Nd}]*)*$");
    private static final Pattern HOUSE_NUMBER = Pattern.compile("^\\p{Nd}[\\p{L}\\p{Nd}]*(?:[/\\-.][\\p{L}\\p{Nd}]*)*$");
    private static final Pattern MALFORMED = Pattern.compile("//|--|\\.\\.|[/\\-.]$");
    private static final Pattern SHORT_LATIN_CODE = Pattern.compile("^[A-Za-z]+$");
    private static final int SHORT_CODE_LENGTH = 3;

    private VadsPatterns() {}

    /**
     * One token usable as a code: contains a digit ({@code 2515A}, {@code B3}) or is a short Latin-letter code
     * ({@code A}, {@code HH}). Short Vietnamese words ("bà", "ông") have diacritics and are never codes.
     */
    public static boolean isCodeLike(String word) {
        if (word == null || !CODE.matcher(word).matches()) return false;
        if (VadsText.containsDigit(word)) return true;
        return word.length() <= SHORT_CODE_LENGTH && SHORT_LATIN_CODE.matcher(word).matches();
    }

    /** Stricter {@link #isCodeLike}: a digit or at most 2 letters ({@code E}, {@code BT}, {@code 67A}) — not {@code SUN}. */
    public static boolean isShortCode(String word) {
        return isCodeLike(word) && (VadsText.containsDigit(word) || word.length() <= 2);
    }

    /** Starts with a digit: {@code 20A}, {@code 20Bis}, {@code 192/12/223}, {@code 20-1}, {@code 12.5A}. */
    public static boolean isHouseNumberLike(String word) {
        return word != null && HOUSE_NUMBER.matcher(word).matches();
    }

    /**
     * Building/tower code at the start of a free span: starts with a letter and contains a digit
     * ({@code L4}, {@code I1}, {@code CT7B}, {@code S203}, {@code T5}).
     */
    public static boolean isBuildingCodeLike(String word) {
        if (word == null || word.isEmpty() || !isCodeLike(word) || !VadsText.containsDigit(word)) return false;
        return Character.isLetter(word.charAt(0));
    }

    /** Empty parts or trailing separators, e.g. {@code 192//12}: kept verbatim but flagged. */
    public static boolean isMalformedNumber(String word) {
        return word != null && MALFORMED.matcher(word).find();
    }
}
