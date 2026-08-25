package vn.pmtn.vnadmin.parser;

public enum ParseMode {
    FROM_2025,
    LEGACY;

    public static ParseMode from(String value) {
        if (value == null || value.isBlank()) {
            return FROM_2025;
        }
        return ParseMode.valueOf(value.trim().toUpperCase());
    }

    public static ParseMode latest() {
        return FROM_2025;
    }
}
