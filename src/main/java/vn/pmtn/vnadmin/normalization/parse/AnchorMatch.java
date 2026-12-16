package vn.pmtn.vnadmin.normalization.parse;

import vn.pmtn.vnadmin.normalization.rules.AbbreviationRule;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;

/**
 * A keyword or abbreviation that opens a component. Exactly one of {@code keyword}/{@code abbreviation} is set.
 *
 * @param end        exclusive token index after the anchor words
 * @param glued      abbreviation written together with its value ({@code P2515A})
 * @param gluedValue the whole glued token ({@code P2515A}); the sense decides whether the prefix is kept
 * @param valueBeforeKeyword suffix form ({@code 7 FLOOR}): {@code start} is the value token, {@code end} follows the keyword
 */
public record AnchorMatch(int start, int end, KeywordRule keyword, AbbreviationRule abbreviation, boolean glued,
                          String gluedValue, boolean valueBeforeKeyword) {

    public AnchorMatch(int start, int end, KeywordRule keyword, AbbreviationRule abbreviation, boolean glued,
                       String gluedValue) {
        this(start, end, keyword, abbreviation, glued, gluedValue, false);
    }
}
