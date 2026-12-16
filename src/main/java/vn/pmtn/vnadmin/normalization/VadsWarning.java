package vn.pmtn.vnadmin.normalization;

/**
 * @param field request field the warning refers to
 * @param text  the input text concerned, if any
 */
public record VadsWarning(WarningCode code, WarningLevel level, String field, String text, String message) {

    public static VadsWarning of(WarningCode code, String field, String text) {
        return new VadsWarning(code, code.level(), field, text, code.message());
    }

    public static VadsWarning of(WarningCode code, String field, String text, String detail) {
        return new VadsWarning(code, code.level(), field, text, code.message() + " " + detail);
    }
}
