package vn.pmtn.vnadmin.normalization.rules;

/** Whether an unaccented input word may match an accented keyword (e.g. "ngo" for "ngõ", which collides with "Ngô"). */
public enum FoldMatch {
    /** NAME/CODE: {@link #ALWAYS}; NUMBER_OR_NAME: {@link #NUMERIC_VALUE_ONLY}. */
    DEFAULT,
    ALWAYS,
    /** Only when the value starts with a digit ("ngo 95" yes, "ngo quyen" no). */
    NUMERIC_VALUE_ONLY,
    NEVER
}
