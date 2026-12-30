package vn.pmtn.vnadmin.normalization.rules;

/** Context that selects one meaning of an ambiguous abbreviation (VADS 4.6). */
public enum SenseCondition {
    ANY,
    /** Followed by a separate code that contains a digit: {@code P.302}, {@code P 302}. */
    SEPARATED_CODE,
    /** Glued to a code: {@code P2515A}, {@code BT4-12}. */
    GLUED_CODE,
    /** Value starts with a digit: {@code Ng. 12}. */
    NUMERIC_VALUE,
    /** Value starts with a letter: {@code Đ. Nguyễn Trãi}. */
    NAME_VALUE,
    /** Numeric value and the address contains another building component: {@code T. 5, Toà A}. */
    BUILDING_CONTEXT_NUMERIC,
    /**
     * Code (glued or separated) when the address also has a medical facility cue
     * ({@code khoa}, {@code bệnh viện}, {@code BV}, …): {@code P308 Khoa Nội} → Phòng, not Căn hộ.
     */
    MEDICAL_CONTEXT_CODE
}
