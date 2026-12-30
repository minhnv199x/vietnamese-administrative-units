package vn.pmtn.vnadmin.normalization;

/**
 * @param field   request field the warning refers to
 * @param text    source span in input, if any
 * @param reason  optional detail beyond {@link WarningCode#message()}
 */
public record VadsWarning(
        WarningCode code,
        WarningLevel level,
        String field,
        String text,
        String message,
        String reason,
        boolean blocksNormalized,
        String suggestedAction) {

    public static VadsWarning of(WarningCode code, String field, String text) {
        return new VadsWarning(
                code,
                code.level(),
                field,
                text,
                code.message(),
                null,
                code.blocksNormalized(),
                code.suggestedAction());
    }

    public static VadsWarning of(WarningCode code, String field, String text, String detail) {
        return new VadsWarning(
                code,
                code.level(),
                field,
                text,
                code.message() + " " + detail,
                detail,
                code.blocksNormalized(),
                code.suggestedAction());
    }

    public static VadsWarning nonAddress(String field, String sourceText, String reason) {
        return new VadsWarning(
                WarningCode.NON_ADDRESS_CONTENT,
                WarningCode.NON_ADDRESS_CONTENT.level(),
                field,
                sourceText,
                WarningCode.NON_ADDRESS_CONTENT.message(),
                reason,
                true,
                WarningCode.NON_ADDRESS_CONTENT.suggestedAction());
    }

    public VadsWarning withoutBlocking() {
        if (!blocksNormalized) return this;
        return new VadsWarning(code, level, field, text, message, reason, false, suggestedAction);
    }
}
