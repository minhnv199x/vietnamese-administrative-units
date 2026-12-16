package vn.pmtn.vnadmin.normalization.parse;

import java.util.List;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.Token;

/**
 * Words that describe the house itself and belong with the house number, not as a following street
 * ({@code 25D Liền kề}, {@code 12 Biệt thự}).
 */
final class HouseNumberDescriptors {

    private HouseNumberDescriptors() {}

    static boolean isHouseNumberAnchor(AnchorMatch anchor) {
        if (anchor.keyword() != null) return anchor.keyword().type() == ComponentType.HOUSE_NUMBER;
        if (anchor.abbreviation() == null) return false;
        return anchor.abbreviation().senses().stream().anyMatch(s -> s.type() == ComponentType.HOUSE_NUMBER);
    }

    /**
     * Exclusive end index of a trailing descriptor starting at {@code start}, or {@code start} if none.
     * Never looks past {@code limit} (free-span / segment end) — crossing into the next keyword segment
     * caused {@code StringIndexOutOfBoundsException} on inputs like {@code 182 LIỀN KỀ HUD…}.
     */
    static int end(VadsRules rules, KeywordScanner scanner, List<Token> tokens, int start, boolean[] removed) {
        return end(rules, scanner, tokens, start, tokens.size(), removed);
    }

    static int end(VadsRules rules, KeywordScanner scanner, List<Token> tokens, int start, int limit,
                   boolean[] removed) {
        int bound = Math.min(limit, tokens.size());
        if (start >= bound || tokens.get(start).separator() || KeywordScanner.isRemoved(removed, start)) {
            return start;
        }
        for (KeywordRule rule : rules.keywords()) {
            if (rule.type() != ComponentType.TOWNHOUSE && rule.type() != ComponentType.VILLA) continue;
            KeywordScanner.Hit hit = scanner.match(rule, tokens, start, removed);
            if (hit == null || hit.end() > bound) continue;
            int next = hit.end();
            // Descriptor only when it is not itself an anchored component with its own code ("liền kề 4").
            if (next < bound && isValueToken(tokens, next, removed) && VadsPatterns.isCodeLike(tokens.get(next).bare())
                    && Character.isDigit(tokens.get(next).bare().charAt(0))) {
                continue;
            }
            return next;
        }
        return start;
    }

    static boolean covers(VadsRules rules, KeywordScanner scanner, List<Token> tokens, int start, int end,
                          boolean[] removed) {
        return end > start && end(rules, scanner, tokens, start, end, removed) == end;
    }

    private static boolean isValueToken(List<Token> tokens, int i, boolean[] removed) {
        return i < tokens.size() && !tokens.get(i).separator() && !KeywordScanner.isRemoved(removed, i);
    }
}
