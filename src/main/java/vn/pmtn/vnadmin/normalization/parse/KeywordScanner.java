package vn.pmtn.vnadmin.normalization.parse;

import java.util.List;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.TextForm;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Finds component keywords in a token list, longest first. */
public class KeywordScanner {

    public record Hit(KeywordRule rule, int start, int length, boolean foldOnly) {
        public int end() {
            return start + length;
        }
    }

    private final VadsRules rules;

    public KeywordScanner(VadsRules rules) {
        this.rules = rules;
    }

    /** Longest keyword whose words match at {@code i}, ignoring value and position constraints. */
    public Hit longestAt(List<Token> tokens, int i, boolean[] removed) {
        for (KeywordRule rule : rules.keywords()) {
            Hit hit = match(rule, tokens, i, removed);
            if (hit != null) return hit;
        }
        return null;
    }

    public Hit match(KeywordRule rule, List<Token> tokens, int i, boolean[] removed) {
        int len = rule.tokens().size();
        if (i + len > tokens.size()) return null;
        boolean foldOnly = false;
        for (int t = 0; t < len; t++) {
            Token token = tokens.get(i + t);
            if (token.separator() || isRemoved(removed, i + t)) return null;
            if (t < len - 1 && token.dotted()) return null;
            TextForm.Match m = token.form().matchAgainst(rule.tokens().get(t));
            if (m == TextForm.Match.NONE) return null;
            if (m == TextForm.Match.FOLD_ONLY) foldOnly = true;
        }
        if (isKiet(rule) && !kietAllowed(tokens, i, len, removed)) return null;
        return new Hit(rule, i, len, foldOnly);
    }

    /** {@code KIỆT} is an alley only as a numbered marker, never as the tail of a street name. */
    private static boolean isKiet(KeywordRule rule) {
        return rule.tokens().size() == 1 && "kiet".equals(rule.tokens().get(0).fold());
    }

    private static boolean kietAllowed(List<Token> tokens, int i, int len, boolean[] removed) {
        int value = i + len;
        if (value >= tokens.size() || tokens.get(value).separator() || isRemoved(removed, value)) return false;
        if (!VadsText.startsWithDigit(tokens.get(value).bare())) return false;
        if (i == 0) return true;
        Token prev = tokens.get(i - 1);
        if (prev.separator() || isRemoved(removed, i - 1)) return true;
        return VadsText.containsDigit(prev.bare());
    }

    /** Positions strictly inside a multi-word keyword ("xã" in "Đường liên xã"), where admin prefixes must not start. */
    public boolean[] coveredPositions(List<Token> tokens, boolean[] removed) {
        boolean[] covered = new boolean[tokens.size()];
        for (int i = 0; i < tokens.size(); i++) {
            Hit hit = longestAt(tokens, i, removed);
            if (hit != null && hit.length() > 1) {
                for (int k = i + 1; k < hit.end(); k++) covered[k] = true;
            }
        }
        return covered;
    }

    static boolean isRemoved(boolean[] removed, int i) {
        return removed != null && removed[i];
    }
}
