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
            // "TÒA CHUNG CƯ CT4": drop the redundant Toà so Chung cư is the only building anchor.
            if (isToaWord(tokens.get(i)) && isChungCuAt(tokens, i + 1, removed)) {
                i++;
                continue;
            }
            AnchorMatch anchor = anchorAt(tokens, i, segmentStart, removed);
            // Brand names like "Gemek tower 2": do not let loanword tower/building keywords
            // interrupt an already-open free span. They may still start a component after a
            // finished anchor (TC013: "block a tower b") or after a comma (segmentStart).
            if (anchor != null && freeStart >= 0 && isBrandLoanwordKeyword(anchor)) {
                segmentStart = false;
                i++;
                continue;
            }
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
            // "TÒA CHUNG CƯ CT4" is one apartment complex, not Toà + Chung cư.
            if (isToaKeyword(rule) && isChungCuAt(tokens, hit.end(), removed)) continue;
            String value = tokens.get(hit.end()).bare();
            // "Căn hộ số S2403": optional SN/Số before the unit code.
            if (rule.type() == ComponentType.UNIT && isSnToken(value)
                    && isValueToken(tokens, hit.end() + 1, removed)
                    && VadsPatterns.isCodeLike(tokens.get(hit.end() + 1).bare())) {
                value = tokens.get(hit.end() + 1).bare();
            }
            if (rule.valueKind() == ValueKind.CODE && !VadsPatterns.isCodeLike(value)) continue;
            // HOUSE_NUMBER markers only attach digit-leading house shapes — not facility codes like TT021.
            // Canonical "Số E22" / "Số nhà E22" / "Nhà số B14" still accept letter-start codes that contain a digit.
            if (rule.type() == ComponentType.HOUSE_NUMBER && !isHouseNumberValue(rule, value, segmentStart)) continue;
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
        // "Toà 101 Usilk Văn Khê" → value is only "101"; remainder becomes a free span (urban/complex name).
        if (!single && isToaBuildingKeyword(anchor)
                && VadsPatterns.isCodeLike(first) && VadsText.containsDigit(first)
                && isLetterNameToken(tokens, v + 1, removed)) {
            single = true;
        }
        if (single) {
            int end = v + 1;
            // "Căn hộ số S2403" — skip SN/Số so the unit value is the code token.
            if (anchor.keyword() != null && anchor.keyword().type() == ComponentType.UNIT
                    && isSnToken(first) && isValueToken(tokens, end, removed)
                    && VadsPatterns.isCodeLike(tokens.get(end).bare())) {
                end++;
            }
            // Compound tower codes: "Toà N07 B2" / "Toà N01 T2" / "Toà CT3 X2" stay one value.
            // Stop before a letter name ("Toà 101 Usilk…") or a new keyword/suffix anchor.
            if (isToaBuildingKeyword(anchor)) {
                while (isValueToken(tokens, end, removed)
                        && isCompoundTowerCodeToken(tokens.get(end).bare())
                        && anchorAt(tokens, end, false, removed) == null
                        && suffixAnchorAt(tokens, end, removed) == null) {
                    end++;
                }
            }
            if (HouseNumberDescriptors.isHouseNumberAnchor(anchor)) {
                end = HouseNumberDescriptors.end(rules, scanner, tokens, end, removed);
            }
            // "BV 500 GIƯỜNG" — số + Giường belongs to the hospital name, not a bed component.
            if (isBvAbbreviation(anchor) && VadsText.startsWithDigit(first) && isGiuongToken(tokens, end, removed)) {
                end++;
            }
            return trimTrailingBrandAfterKnownTower(tokens, v, end, removed, anchor);
        }
        int k = v + 1;
        while (isValueToken(tokens, k, removed)) {
            AnchorMatch next = anchorAt(tokens, k, false, removed);
            // "Toà/cc Gemek tower 2": keep loanword tokens inside the building NAME value.
            if (next != null && !(isBuildingFamilyNameAnchor(anchor) && isBrandLoanwordKeyword(next))) {
                break;
            }
            if (suffixAnchorAt(tokens, k, removed) != null) break;
            k++;
        }
        return trimTrailingBrandAfterKnownTower(tokens, v, k, removed, anchor);
    }

    /**
     * Option 1: {@code Toà Park 10 Times City} / {@code Chung cư A2 Times City} — keep the known tower
     * prefix as the building value and leave the trailing urban brand as a free span.
     * Complex names such as {@code Phú Thịnh Green Park} stay intact.
     */
    private int trimTrailingBrandAfterKnownTower(List<Token> tokens, int valueStart, int valueEnd,
                                                 boolean[] removed, AnchorMatch anchor) {
        if (!isBuildingFamilyNameAnchor(anchor) || valueEnd - valueStart < 2) return valueEnd;
        int brandStart = trailingUrbanBrandStart(tokens, valueStart, valueEnd);
        if (brandStart <= valueStart) return valueEnd;
        if (!isKnownTowerPrefix(tokens, valueStart, brandStart, removed)) return valueEnd;
        return brandStart;
    }

    /** Start of a known urban brand at the end of {@code [a,b)}, allowing a trailing phase digit. */
    private int trailingUrbanBrandStart(List<Token> tokens, int a, int b) {
        int end = b;
        if (end - 1 > a && tokens.get(end - 1).bare().matches("\\d{1,2}")) end--;
        for (String brand : rules.urbanAreaBrands()) {
            String[] parts = brand.split(" ");
            if (parts.length > end - a) continue;
            int start = end - parts.length;
            if (start < a) continue;
            if (matchesBrand(tokens, start, parts)) return start;
        }
        return -1;
    }

    private static boolean matchesBrand(List<Token> tokens, int start, String[] parts) {
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].equals(VadsText.foldKey(tokens.get(start + i).bare()))) return false;
        }
        return true;
    }

    /** {@code Park 10} / {@code Park5} / tower code ({@code A2}, {@code CT1}, {@code B}). */
    private static boolean isKnownTowerPrefix(List<Token> tokens, int a, int brandStart, boolean[] removed) {
        if (parkBuildingEnd(tokens, a, brandStart) == brandStart) return true;
        if (brandStart <= a) return false;
        for (int i = a; i < brandStart; i++) {
            if (!isValueToken(tokens, i, removed)) return false;
            String bare = tokens.get(i).bare();
            if (!(VadsPatterns.isBuildingCodeLike(bare) || VadsPatterns.isShortCode(bare)
                    || isCompoundTowerCodeToken(bare))) {
                return false;
            }
        }
        return true;
    }

    /** Exclusive end of {@code PARK}/{@code PARK5}/{@code PARK 10} starting at {@code a}, or {@code -1}. */
    private static int parkBuildingEnd(List<Token> tokens, int a, int b) {
        if (a >= b) return -1;
        String fold = VadsText.foldKey(tokens.get(a).bare());
        if (fold.matches("park\\d{1,2}")) return a + 1;
        if (!"park".equals(fold)) return -1;
        if (a + 1 < b && tokens.get(a + 1).bare().matches("\\d{1,2}")) return a + 2;
        return -1;
    }

    /**
     * Latin/loan building keywords that also appear inside brand names ({@code Gemek tower 2},
     * {@code Vincom plaza}). Must not split those names; still valid as real components when they
     * start after a finished keyword (TC013) or at a segment boundary.
     */
    private static boolean isBrandLoanwordKeyword(AnchorMatch anchor) {
        KeywordRule keyword = anchor.keyword();
        if (keyword == null) return false;
        if (keyword.type() != ComponentType.BUILDING && keyword.type() != ComponentType.TOWER) return false;
        String fold = VadsText.foldKey(keyword.text());
        return "tower".equals(fold) || "building".equals(fold) || "plaza".equals(fold)
                || "residence".equals(fold) || "thap".equals(fold);
    }

    private static boolean isBuildingFamilyNameAnchor(AnchorMatch anchor) {
        KeywordRule keyword = anchor.keyword();
        if (keyword != null) {
            if (keyword.type() != ComponentType.BUILDING && keyword.type() != ComponentType.TOWER) return false;
            ValueKind kind = keyword.valueKind();
            return kind == ValueKind.NAME || kind == ValueKind.NUMBER_OR_NAME;
        }
        // "cc Gemek tower 2": abbreviation CC → Chung cư must keep loanwords inside the name value.
        AbbreviationRule abbreviation = anchor.abbreviation();
        if (abbreviation == null || anchor.glued()) return false;
        for (var sense : abbreviation.senses()) {
            if (sense.type() == ComponentType.BUILDING || sense.type() == ComponentType.TOWER) return true;
        }
        return false;
    }

    private static boolean foldMatchAllows(KeywordRule rule, String value) {
        return switch (rule.foldMatch()) {
            case ALWAYS, DEFAULT -> true;
            case NUMERIC_VALUE_ONLY -> VadsText.startsWithDigit(value);
            case NEVER -> false;
        };
    }

    /** Keyword BUILDING/TOWER labeled Toà / Toà nhà — codes stay short; trailing letter names are not part of the tower. */
    private static boolean isToaBuildingKeyword(AnchorMatch anchor) {
        KeywordRule keyword = anchor.keyword();
        if (keyword == null) return false;
        if (keyword.type() != ComponentType.BUILDING && keyword.type() != ComponentType.TOWER) return false;
        return VadsText.isToaBuildingLabel(keyword.label());
    }

    /** Second+ token of a compound tower code: {@code B2}, {@code T2}, {@code X2}, {@code CT3}. Not a word name. */
    private static boolean isCompoundTowerCodeToken(String bare) {
        return VadsPatterns.isBuildingCodeLike(bare)
                || (VadsPatterns.isShortCode(bare) && VadsText.containsDigit(bare));
    }

    private static boolean isSnToken(String bare) {
        String fold = VadsText.foldKey(bare);
        return "so".equals(fold) || "sn".equals(fold);
    }

    /**
     * Digit-leading shapes always count. Letter-start codes ({@code E22}, {@code B14}) count after
     * {@code số nhà} / {@code nhà số}, or after canonical {@code số} at the start of a segment.
     * Bare {@code SỐ TT021} inside a facility name stays unresolved.
     */
    private static boolean isHouseNumberValue(KeywordRule rule, String value, boolean segmentStart) {
        if (VadsPatterns.isHouseNumberLike(value)) return true;
        if (!VadsPatterns.isBuildingCodeLike(value)) return false;
        if (rule.tokens().size() >= 2) return true;
        return segmentStart;
    }

    private static boolean isToaKeyword(KeywordRule rule) {
        if (rule.type() != ComponentType.BUILDING && rule.type() != ComponentType.TOWER) return false;
        String fold = VadsText.foldKey(rule.text());
        return "toa".equals(fold) || "toa nha".equals(fold);
    }

    private static boolean isToaWord(Token token) {
        return token != null && !token.separator() && "toa".equals(VadsText.foldKey(token.bare()));
    }

    private static boolean isChungCuAt(List<Token> tokens, int i, boolean[] removed) {
        if (!isValueToken(tokens, i, removed) || !isValueToken(tokens, i + 1, removed)) return false;
        return "chung".equals(VadsText.foldKey(tokens.get(i).bare()))
                && "cu".equals(VadsText.foldKey(tokens.get(i + 1).bare()));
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
