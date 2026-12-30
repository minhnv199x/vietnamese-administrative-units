package vn.pmtn.vnadmin.normalization.text;

import java.text.Normalizer;
import java.util.Locale;

/** Text helpers for VADS matching: diacritic-insensitive folding and tone-placement-insensitive mark signatures. */
public final class VadsText {

    private VadsText() {}

    public static TextForm form(String text) {
        return new TextForm(fold(text), marks(text));
    }

    /** Lowercase, diacritics removed, {@code đ} → {@code d}. */
    public static String fold(String text) {
        if (text == null) return "";
        String n = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
            sb.append(c == 'đ' ? 'd' : c);
        }
        return sb.toString();
    }

    /**
     * Sorted multiset of the combining marks (plus {@code đ}) of a word. Comparing signatures instead of
     * composed strings makes "toà" equal "tòa" while keeping "Ngô" different from "ngõ".
     */
    public static String marks(String text) {
        if (text == null) return "";
        String n = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK || c == 'đ') sb.append(c);
        }
        char[] chars = sb.toString().toCharArray();
        java.util.Arrays.sort(chars);
        return new String(chars);
    }

    /**
     * Canonical BUILDING/TOWER labels, including the older tone placement still accepted on input.
     * {@code equalsIgnoreCase} does not treat {@code Toà} and {@code Tòa} as equal.
     */
    public static boolean isToaBuildingLabel(String label) {
        return "Toà".equalsIgnoreCase(label) || "Tòa".equalsIgnoreCase(label)
                || "Toà nhà".equalsIgnoreCase(label) || "Tòa nhà".equalsIgnoreCase(label);
    }

    /**
     * When typed text has the same letters and marks as the dictionary form but a different
     * tone placement ({@code hóa}/{@code hoá}, {@code ủy}/{@code uỷ}), emit the dictionary spelling.
     */
    public static String canonicalizeTonePlacement(String typed, String canonical) {
        if (typed == null || canonical == null || canonical.isBlank()) return typed;
        if (typed.equalsIgnoreCase(canonical)) return typed;
        TextForm typedForm = form(typed);
        TextForm canonicalForm = form(canonical);
        if (typedForm.fold().equals(canonicalForm.fold()) && typedForm.marks().equals(canonicalForm.marks())) {
            return canonical;
        }
        return typed;
    }

    public static boolean containsDigit(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isDigit(text.charAt(i))) return true;
        }
        return false;
    }

    public static boolean startsWithDigit(String text) {
        return text != null && !text.isEmpty() && Character.isDigit(text.charAt(0));
    }

    public static boolean hasLowercase(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLowerCase(text.charAt(i))) return true;
        }
        return false;
    }

    public static boolean hasUppercase(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isUpperCase(text.charAt(i))) return true;
        }
        return false;
    }

    public static String capitalize(String word) {
        if (word == null || word.isEmpty()) return word;
        int first = word.codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(first))) + word.substring(Character.charCount(first));
    }

    /** Folded tokens joined by single spaces, used as lookup keys for names. */
    public static String foldKey(String text) {
        return fold(text).replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim();
    }
}
