package vn.pmtn.vnadmin.normalization.parse;

import java.util.ArrayList;
import java.util.List;
import vn.pmtn.vnadmin.normalization.rules.AbbreviationRule;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.ValueKind;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Splits the detail address into anchored components and free spans. Separators are strong boundaries but not
 * required: without commas, keywords ("số", "ngách", "ngõ", "KĐT"...) and code shapes delimit components.
 */
public class VadsAddressSegmenter {

    private final VadsRules rules;
    private final KeywordScanner scanner;

    public VadsAddressSegmenter(VadsRules rules, KeywordScanner scanner) {
        this.rules = rules;
        this.scanner = scanner;
    }

    public List<Segment> segment(List<Token> tokens, boolean[] removed) {
        List<Segment> segments = new ArrayList<>();
        int freeStart = -1;
        boolean freeAtSegmentStart = false;
        boolean segmentStart = true;
        int i = 0;
        while (i < tokens.size()) {
            if (isRemoved(removed, i) || tokens.get(i).separator()) {
                if (freeStart >= 0) segments.add(new Segment(null, freeStart, i, freeAtSegmentStart));
                freeStart = -1;
                segmentStart = true;
                i++;
                continue;
            }
            AnchorMatch anchor = anchorAt(tokens, i, segmentStart, removed);
            if (anchor != null) {
                if (freeStart >= 0) segments.add(new Segment(null, freeStart, i, freeAtSegmentStart));
                freeStart = -1;
                Segment segment = new Segment(anchor, anchor.end(), valueEnd(tokens, anchor, removed), segmentStart);
                segments.add(segment);
                i = segment.end();
                segmentStart = false;
                continue;
            }
            AnchorMatch suffix = suffixAnchorAt(tokens, i, removed);
            if (suffix != null) {
                if (freeStart >= 0) segments.add(new Segment(null, freeStart, i, freeAtSegmentStart));
                freeStart = -1;
                Segment segment = new Segment(suffix, i, i + 1, segmentStart);
                segments.add(segment);
                i = segment.end();
                segmentStart = false;
                continue;
            }
            if (freeStart < 0) {
                freeStart = i;
                freeAtSegmentStart = segmentStart;
            }
            segmentStart = false;
            i++;
        }
        if (freeStart >= 0) segments.add(new Segment(null, freeStart, tokens.size(), freeAtSegmentStart));
        return segments;
    }

    /** Longest keyword (or else abbreviation) at {@code i} that has a valid value after it. */
    AnchorMatch anchorAt(List<Token> tokens, int i, boolean segmentStart, boolean[] removed) {
        for (KeywordRule rule : rules.keywords()) {
            if (!rule.prefixAllowed() || (rule.segmentStartOnly() && !segmentStart)) continue;
            KeywordScanner.Hit hit = scanner.match(rule, tokens, i, removed);
            if (hit == null || !isValueToken(tokens, hit.end(), removed)) continue;
            String value = tokens.get(hit.end()).bare();
            if (rule.valueKind() == ValueKind.CODE && !VadsPatterns.isCodeLike(value)) continue;
            if (hit.foldOnly() && !foldMatchAllows(rule, value)) continue;
            return new AnchorMatch(i, hit.end(), rule, null, false, null);
        }
        return abbreviationAt(tokens, i, removed);
    }

    /** {@code 7 FLOOR} / {@code 708 FLAT}: a digit-led value directly followed by a suffix-allowed keyword. */
    AnchorMatch suffixAnchorAt(List<Token> tokens, int i, boolean[] removed) {
        if (!isValueToken(tokens, i, removed) || !isValueToken(tokens, i + 1, removed)) return null;
        String value = tokens.get(i).bare();
        if (!VadsText.startsWithDigit(value)
                || !(VadsPatterns.isHouseNumberLike(value) || VadsPatterns.isCodeLike(value))) {
            return null;
        }
        for (KeywordRule rule : rules.keywords()) {
            if (!rule.suffixAllowed() || rule.tokens().size() != 1) continue;
            KeywordScanner.Hit hit = scanner.match(rule, tokens, i + 1, removed);
            if (hit == null || (hit.foldOnly() && !foldMatchAllows(rule, value))) continue;
            // Prefer prefix when the keyword itself has a value: "2 TẦNG 3" → FLOOR 3, not suffix FLOOR 2.
            if (rule.prefixAllowed() && anchorAt(tokens, i + 1, false, removed) != null) continue;
            return new AnchorMatch(i, hit.end(), rule, null, false, null, true);
        }
        return null;
    }

    private AnchorMatch abbreviationAt(List<Token> tokens, int i, boolean[] removed) {
        Token token = tokens.get(i);
        String fold = token.form().fold();
        for (AbbreviationRule rule : rules.abbreviations()) {
            if (!rule.hasGluedSense()) continue;
            String prefix = rule.form().fold();
            if (fold.length() > prefix.length() && fold.startsWith(prefix) && Character.isDigit(fold.charAt(prefix.length()))
                    && VadsPatterns.isCodeLike(token.bare().substring(prefix.length()))) {
                return new AnchorMatch(i, i + 1, null, rule, true, token.bare());
            }
        }
        AbbreviationRule rule = rules.abbreviation(token.form());
        if (rule == null || !isValueToken(tokens, i + 1, removed)) return null;
        if (rule.isSingleLetter() && !token.dotted() && !VadsText.containsDigit(tokens.get(i + 1).bare())) return null;
        return new AnchorMatch(i, i + 1, null, rule, false, null);
    }

    private int valueEnd(List<Token> tokens, AnchorMatch anchor, boolean[] removed) {
        if (anchor.glued()) return anchor.end();
        if (anchor.valueBeforeKeyword()) return anchor.start() + 1;
        int v = anchor.end();
        String first = tokens.get(v).bare();
        ValueKind kind = anchor.keyword() != null ? anchor.keyword().valueKind() : ValueKind.NUMBER_OR_NAME;
        boolean single = switch (kind) {
            case CODE -> true;
            case SHORT_CODE -> VadsPatterns.isShortCode(first);
            case NUMBER_OR_NAME -> VadsText.startsWithDigit(first)
                    || (anchor.abbreviation() != null && VadsPatterns.isCodeLike(first) && VadsText.containsDigit(first));
            case NAME -> false;
        };
        // "Tòa 101 Usilk Văn Khê" → value is only "101"; remainder becomes a free span (urban/complex name).
        if (!single && isToaBuildingKeyword(anchor)
                && VadsPatterns.isCodeLike(first) && VadsText.containsDigit(first)
                && isLetterNameToken(tokens, v + 1, removed)) {
            single = true;
        }
        if (single) {
            int end = v + 1;
            if (HouseNumberDescriptors.isHouseNumberAnchor(anchor)) {
                end = HouseNumberDescriptors.end(rules, scanner, tokens, end, removed);
            }
            // "BV 500 GIƯỜNG" — số + Giường belongs to the hospital name, not a bed component.
            if (isBvAbbreviation(anchor) && VadsText.startsWithDigit(first) && isGiuongToken(tokens, end, removed)) {
                end++;
            }
            return end;
        }
        int k = v + 1;
        while (isValueToken(tokens, k, removed) && anchorAt(tokens, k, false, removed) == null
                && suffixAnchorAt(tokens, k, removed) == null) k++;
        return k;
    }

    private static boolean foldMatchAllows(KeywordRule rule, String value) {
        return switch (rule.foldMatch()) {
            case ALWAYS, DEFAULT -> true;
            case NUMERIC_VALUE_ONLY -> VadsText.startsWithDigit(value);
            case NEVER -> false;
        };
    }

    /** Keyword BUILDING/TOWER labeled Tòa / Tòa nhà — codes stay short; trailing letter names are not part of the tower. */
    private static boolean isToaBuildingKeyword(AnchorMatch anchor) {
        KeywordRule keyword = anchor.keyword();
        if (keyword == null) return false;
        if (keyword.type() != ComponentType.BUILDING && keyword.type() != ComponentType.TOWER) return false;
        String label = keyword.label();
        return "Tòa".equalsIgnoreCase(label) || "Tòa nhà".equalsIgnoreCase(label);
    }

    private static boolean isLetterNameToken(List<Token> tokens, int i, boolean[] removed) {
        if (!isValueToken(tokens, i, removed)) return false;
        String bare = tokens.get(i).bare();
        return !bare.isEmpty() && Character.isLetter(bare.charAt(0));
    }

    private static boolean isValueToken(List<Token> tokens, int i, boolean[] removed) {
        return i < tokens.size() && !tokens.get(i).separator() && !isRemoved(removed, i);
    }

    private static boolean isRemoved(boolean[] removed, int i) {
        return removed != null && removed[i];
    }

    private static boolean isBvAbbreviation(AnchorMatch anchor) {
        return anchor.abbreviation() != null && "bv".equalsIgnoreCase(anchor.abbreviation().abbr());
    }

    private static boolean isGiuongToken(List<Token> tokens, int i, boolean[] removed) {
        if (!isValueToken(tokens, i, removed)) return false;
        String fold = VadsText.foldKey(tokens.get(i).bare());
        return "giuong".equals(fold);
    }
}
