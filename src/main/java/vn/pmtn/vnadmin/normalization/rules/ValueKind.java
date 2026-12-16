package vn.pmtn.vnadmin.normalization.rules;

/** How many tokens a keyword takes as its value. */
public enum ValueKind {
    /** Exactly one code-like token (contains a digit or has at most 3 characters): {@code Căn hộ 2515A}, {@code Khối A}. */
    CODE,
    /** One token if it is a short code ({@code Khu E}, {@code Khu 67A}), otherwise a name ({@code Khu Eco Park}). */
    SHORT_CODE,
    /** Free text up to the next separator or keyword: {@code Đường Nguyễn Trãi}. */
    NAME,
    /** One token if it starts with a digit ({@code Ngõ 95}), otherwise a name ({@code Ngõ Thịnh Hào}). */
    NUMBER_OR_NAME
}
