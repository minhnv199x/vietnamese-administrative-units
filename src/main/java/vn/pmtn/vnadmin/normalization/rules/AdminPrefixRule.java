package vn.pmtn.vnadmin.normalization.rules;

import java.util.List;
import vn.pmtn.vnadmin.normalization.text.TextForm;

/**
 * @param abbreviated abbreviated prefixes ({@code P.}, {@code Q.}) are only trusted when the following name exists
 *                    in the administrative catalog
 */
public record AdminPrefixRule(String text, List<TextForm> tokens, AdminPrefixLevel level, boolean abbreviated) {
}
