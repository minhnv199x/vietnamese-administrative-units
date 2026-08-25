package vn.pmtn.vnadmin.config;

public final class CodeNormalizer {

    private CodeNormalizer() {}

    public static String pad(String value, int width) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String n = value.trim();
        if (n.endsWith(".0")) {
            n = n.substring(0, n.length() - 2);
        }
        if (n.matches("\\d+")) {
            return String.format("%0" + width + "d", Long.parseLong(n));
        }
        return n;
    }

    public static String province(String code) {
        return pad(code, 2);
    }

    public static String district(String code) {
        return pad(code, 3);
    }

    public static String ward(String code) {
        return pad(code, 5);
    }
}
