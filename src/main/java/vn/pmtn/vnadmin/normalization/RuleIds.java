package vn.pmtn.vnadmin.normalization;

/** Stable rule identifiers for audit traces. Prefer these over ad-hoc strings. */
public final class RuleIds {

    public static final String SAN_PAREN_STRIP = "SAN.PAREN_STRIP";
    public static final String SAN_NOISE_STRIP = "SAN.NOISE_STRIP";
    public static final String SAN_ADMIN_STRIP = "SAN.ADMIN_STRIP";

    public static final String REC_KEYWORD = "REC.KEYWORD";
    public static final String REC_ABBREVIATION = "REC.ABBREVIATION";
    public static final String REC_PATTERN = "REC.PATTERN";
    public static final String REC_CONTEXT = "REC.CONTEXT_INFERENCE";
    public static final String REC_ADMIN = "REC.ADMIN_REFERENCE";
    public static final String REC_UNRESOLVED = "REC.UNRESOLVED";

    public static final String VAL_SLASH_UNRESOLVED = "VAL.SLASH_UNRESOLVED";
    public static final String VAL_DUPLICATE = "VAL.DUPLICATE_COMPONENT";
    public static final String VAL_STATUS = "VAL.STATUS";

    private RuleIds() {}
}
