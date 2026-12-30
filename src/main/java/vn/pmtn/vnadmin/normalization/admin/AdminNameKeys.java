package vn.pmtn.vnadmin.normalization.admin;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Builds the lookup keys of administrative names so catalog entries and user input fold the same way. */
public final class AdminNameKeys {

    private static final List<String> TYPE_PREFIXES = List.of(
            "thanh pho ", "tinh ", "quan ", "huyen ", "thi xa ", "thi tran ", "phuong ", "xa ", "dac khu ");
    /** Accented type words: "Quan Hoa" is a proper name, not "Quận" + "Hoa". */
    private static final List<String> ACCENTED_TYPE_PREFIXES = List.of(
            "thành phố ", "tỉnh ", "quận ", "huyện ", "thị xã ", "thị trấn ", "phường ", "xã ", "đặc khu ");

    private AdminNameKeys() {}

    /** Key of user text: folded, single-spaced, numbers without leading zeros ("Phường 05" ~ "5"). */
    public static String lookupKey(String text) {
        String key = VadsText.foldKey(text);
        return key.matches("\\d+") ? stripLeadingZeros(key) : key;
    }

    /** Every key under which a catalog unit can be found: full name, short name and both without type prefix. */
    public static Set<String> catalogKeys(String fullName, String shortName) {
        Set<String> keys = new LinkedHashSet<>();
        for (String name : new String[] {fullName, shortName}) {
            if (name == null || name.isBlank()) continue;
            String key = lookupKey(name);
            keys.add(key);
            if (!startsWithAccentedTypePrefix(name)) continue;
            for (String prefix : TYPE_PREFIXES) {
                if (key.startsWith(prefix) && key.length() > prefix.length()) {
                    keys.add(lookupKey(key.substring(prefix.length())));
                }
            }
        }
        keys.remove("");
        return keys;
    }

    private static boolean startsWithAccentedTypePrefix(String name) {
        String lower = name.toLowerCase(java.util.Locale.ROOT).trim();
        for (String prefix : ACCENTED_TYPE_PREFIXES) {
            if (lower.startsWith(prefix) && lower.length() > prefix.length()) return true;
        }
        return false;
    }

    private static String stripLeadingZeros(String digits) {
        String s = digits.replaceFirst("^0+(?=\\d)", "");
        return s.isEmpty() ? "0" : s;
    }
}
