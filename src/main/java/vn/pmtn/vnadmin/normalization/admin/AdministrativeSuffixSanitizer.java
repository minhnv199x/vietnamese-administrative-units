package vn.pmtn.vnadmin.normalization.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.ParentheticalClassifier;
import vn.pmtn.vnadmin.normalization.RemovedContent;
import vn.pmtn.vnadmin.normalization.RuleIds;
import vn.pmtn.vnadmin.normalization.SideContent;
import vn.pmtn.vnadmin.normalization.SideContentKind;
import vn.pmtn.vnadmin.normalization.parse.KeywordScanner;
import vn.pmtn.vnadmin.normalization.parse.VadsPatterns;
import vn.pmtn.vnadmin.normalization.rules.AbbreviationRule;
import vn.pmtn.vnadmin.normalization.rules.AdminPrefixLevel;
import vn.pmtn.vnadmin.normalization.rules.AdminPrefixRule;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.PreprocessedText;
import vn.pmtn.vnadmin.normalization.text.TextForm;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Removes administrative units typed into the detail address (redundant, legacy or conflicting) and records them.
 * Never changes the selected ward: mentions only drive warnings.
 */
public class AdministrativeSuffixSanitizer {

    private static final Set<String> COUNTRY_KEYS = Set.of("viet nam", "vietnam", "vn");
    private static final Pattern GLUED_NUMBERED = Pattern.compile("^(p|q)(\\d{1,3})$");
    private static final int MAX_NAME_TOKENS = 5;
    private static final int MAX_UNKNOWN_NAME_TOKENS = 4;
    private static final Set<String> HOUSE_NUMBER_WORDS = Set.of("so", "sn", "nha");

    private final VadsRules rules;
    private final KeywordScanner scanner;
    private final AdministrativeNameIndex index;

    public AdministrativeSuffixSanitizer(VadsRules rules, KeywordScanner scanner, AdministrativeNameIndex index) {
        this.rules = rules;
        this.scanner = scanner;
        this.index = index;
    }

    public SanitizedInput sanitize(PreprocessedText text, List<Token> tokens, SelectedAdministrativeUnit selected,
                                   String field) {
        Context ctx = new Context(text, tokens, selected, field, new boolean[tokens.size()],
                index.legacyProvinceCodesOf(selected.provinceCode()), new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ctx.covered = scanner.coveredPositions(tokens, null);
        ctx.buildingContext = hasBuildingContext(tokens);

        removeParentheticalNotes(ctx);
        removeInstructionNoise(ctx);
        removeDirectionalNoise(ctx);
        removeWholeSegments(ctx);
        removePrefixedExpressions(ctx);
        removeTrailingProvinces(ctx);
        removeTrailingBareAdmin(ctx);

        ctx.mentions.sort(Comparator.comparingInt(AdminMention::rawStart));
        return new SanitizedInput(text, tokens, ctx.removed, List.copyOf(ctx.mentions), List.copyOf(ctx.strippedNotes),
                List.copyOf(ctx.strippedNoise), List.copyOf(ctx.removedContent), List.copyOf(ctx.sideContents));
    }

    /**
     * Handles {@code (...)} spans. Noise is stripped with ledger. Other content is diverted to
     * {@link SideContent} (not flattened into the primary token stream) — plan v1.1 P0.2.
     */
    private void removeParentheticalNotes(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.removed[i] || !isParen(ctx.tokens.get(i), "(")) {
                i++;
                continue;
            }
            int depth = 1;
            int j = i + 1;
            while (j < ctx.tokens.size() && depth > 0) {
                if (isParen(ctx.tokens.get(j), "(")) depth++;
                else if (isParen(ctx.tokens.get(j), ")")) depth--;
                j++;
            }
            int end = depth == 0 ? j : ctx.tokens.size();
            int innerEnd = depth == 0 ? end - 1 : end;
            String note = joinBare(ctx.tokens, i + 1, innerEnd).trim();
            int rawStart = ctx.text.rawStart(ctx.tokens.get(i).start());
            int rawEnd = ctx.text.rawEnd(ctx.tokens.get(end - 1).end());
            for (int k = i; k < end; k++) ctx.removed[k] = true;
            if (note.isEmpty()) {
                i = end;
                continue;
            }
            if (isParentheticalNoise(note)) {
                ctx.strippedNotes.add(note);
                ctx.removedContent.add(new RemovedContent(
                        note, "PARENTHETICAL_NOTE_REMOVED", RuleIds.SAN_PAREN_STRIP, rawStart, rawEnd));
            } else {
                SideContentKind kind = ParentheticalClassifier.classify(note);
                ctx.sideContents.add(new SideContent(kind, note, rawStart, rawEnd));
            }
            i = end;
        }
    }

    /**
     * Approved noise: distance / “cách … km|m|mét” commentary only.
     */
    static boolean isParentheticalNoise(String note) {
        String fold = VadsText.foldKey(note);
        if (fold.isBlank()) return true;
        if (fold.matches(".*\\bcach\\b.*\\b(km|met|m)\\b.*")) return true;
        if (fold.matches("^cach\\b.*")) return true;
        return false;
    }

    private static boolean isParen(Token token, String paren) {
        return token.separator() && paren.equals(token.text());
    }

    /**
     * Drops delivery / contact instruction tails: {@code … - ĐẾN LIÊN HỆ HC ĐIỀU DƯỠNG}, {@code LẤY SẢNH …} lead-in.
     */
    private void removeInstructionNoise(Context ctx) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            if (!isDenLienHeAt(ctx, i)) continue;
            int end = i;
            while (end < ctx.tokens.size() && !ctx.tokens.get(end).separator()) end++;
            int start = i;
            if (start > 0 && isDashSep(ctx.tokens.get(start - 1))) start--;
            String note = joinBare(ctx.tokens, i, end).trim();
            for (int k = start; k < end; k++) ctx.removed[k] = true;
            if (!note.isEmpty()) ctx.strippedNoise.add(note);
            i = end;
        }
        // Leading "LẤY" before Sảnh is instruction, not address structure.
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            if (!"lay".equals(VadsText.foldKey(ctx.tokens.get(i).bare()))) continue;
            int next = nextWord(ctx, i + 1);
            if (next < 0 || !"sanh".equals(VadsText.foldKey(ctx.tokens.get(next).bare()))) continue;
            ctx.removed[i] = true;
            ctx.strippedNoise.add(ctx.tokens.get(i).bare());
        }
    }

    /**
     * Bare trailing {@code CUỐI}/{@code ĐẦU} with no following word are directional hints.
     * Never strip when a following word exists — protects place names like {@code Dầu Giây} (fold collision
     * with {@code Đầu}) and access phrases like {@code Cuối ngách} (INV-02 / plan §6.6).
     */
    private void removeDirectionalNoise(Context ctx) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            String fold = VadsText.foldKey(ctx.tokens.get(i).bare());
            if (!"cuoi".equals(fold) && !"dau".equals(fold)) continue;
            if (nextWord(ctx, i + 1) >= 0) continue;
            ctx.removed[i] = true;
            ctx.strippedNoise.add(ctx.tokens.get(i).bare());
        }
    }

    private static boolean isDenLienHeAt(Context ctx, int i) {
        if (i + 2 >= ctx.tokens.size()) return false;
        if (ctx.removed[i] || ctx.removed[i + 1] || ctx.removed[i + 2]) return false;
        if (ctx.tokens.get(i).separator() || ctx.tokens.get(i + 1).separator() || ctx.tokens.get(i + 2).separator()) {
            return false;
        }
        return "den".equals(VadsText.foldKey(ctx.tokens.get(i).bare()))
                && "lien".equals(VadsText.foldKey(ctx.tokens.get(i + 1).bare()))
                && "he".equals(VadsText.foldKey(ctx.tokens.get(i + 2).bare()));
    }

    private static boolean isDashSep(Token token) {
        if (!token.separator()) return false;
        String t = token.text();
        return "-".equals(t) || "–".equals(t) || "—".equals(t);
    }

    private static int nextWord(Context ctx, int from) {
        for (int i = from; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            return i;
        }
        return -1;
    }

    private static String joinBare(List<Token> tokens, int start, int end) {
        StringBuilder sb = new StringBuilder();
        for (int k = start; k < end; k++) {
            Token t = tokens.get(k);
            if (t.separator()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(t.bare());
        }
        return sb.toString();
    }

    private void removeWholeSegments(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.tokens.get(i).separator()) {
                i++;
                continue;
            }
            int end = i;
            while (end < ctx.tokens.size() && !ctx.tokens.get(end).separator()) end++;
            Found prefixed = matchPrefixedAt(ctx, i);
            if (prefixed != null && prefixed.end == end) {
                accept(ctx, prefixed);
            } else {
                Classified bare = classifyBare(ctx, AdminNameKeys.lookupKey(join(ctx.tokens, i, end)));
                if (bare != null) accept(ctx, new Found(i, end, bare));
            }
            i = end;
        }
    }

    private void removePrefixedExpressions(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) {
                i++;
                continue;
            }
            Found found = matchPrefixedAt(ctx, i);
            if (found != null) {
                accept(ctx, found);
                i = found.end;
            } else {
                i++;
            }
        }
    }

    /** "... Nguyễn Trãi Hà Nội": a bare province name at the very end, unless it names the preceding keyword. */
    private void removeTrailingProvinces(Context ctx) {
        for (int round = 0; round < 3; round++) {
            Found found = trailingMatch(ctx, true);
            if (found == null) return;
            accept(ctx, found);
        }
    }

    /**
     * Trailing bare ward/district/legacy names inside a detail span (e.g. {@code 178 Tổ 3 Đa Sỹ} → strip Đa Sỹ).
     * Runs after province stripping; skips names that continue a keyword ({@code Đường Ba Đình}).
     */
    private void removeTrailingBareAdmin(Context ctx) {
        for (int round = 0; round < 5; round++) {
            Found found = trailingMatch(ctx, false);
            if (found == null) break;
            accept(ctx, found);
        }
        // Also strip bare admin at the end of each comma-separated segment.
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.tokens.get(i).separator()) {
                i++;
                continue;
            }
            int end = i;
            while (end < ctx.tokens.size() && !ctx.tokens.get(end).separator()) end++;
            for (int round = 0; round < 3; round++) {
                Found found = trailingMatchInRange(ctx, i, end, false);
                if (found == null) break;
                accept(ctx, found);
                end = found.start;
            }
            i = end;
        }
    }

    private Found trailingMatch(Context ctx, boolean provinceOnly) {
        int last = lastWord(ctx);
        if (last < 0) return null;
        return trailingMatchInRange(ctx, 0, last + 1, provinceOnly);
    }

    private Found trailingMatchInRange(Context ctx, int rangeStart, int rangeEnd, boolean provinceOnly) {
        int last = -1;
        for (int i = rangeEnd - 1; i >= rangeStart; i--) {
            if (!ctx.removed[i] && !ctx.tokens.get(i).separator()) {
                last = i;
                break;
            }
        }
        if (last < 0) return null;
        for (int len = Math.min(4, last - rangeStart + 1); len >= 1; len--) {
            int start = last - len + 1;
            if (start < rangeStart || !allWords(ctx, start, last + 1)) continue;
            if (start > rangeStart && isKeywordTail(ctx, start - 1)) continue;
            if (followsBareHouseNumber(ctx, start)) continue;
            String key = AdminNameKeys.lookupKey(join(ctx.tokens, start, last + 1));
            if (provinceOnly) {
                Classified c = classifyProvinceName(ctx, key);
                if (c != null) return new Found(start, last + 1, c);
                continue;
            }
            Classified c = classifyBare(ctx, key);
            if (c == null) c = classifyProvinceName(ctx, key);
            if (c == null) continue;
            // Do not strip street/KĐT name tails that collide with admin names
            // ("Số 7 Lý Thái Tổ", "Ngõ 10 Láng Hạ", "KĐT Văn Quán").
            if (safeToStripTrailingBare(ctx, rangeStart, start, last + 1)
                    || isDistrictAfterStreetName(ctx, rangeStart, start, last + 1, c)) {
                return new Found(start, last + 1, c);
            }
        }
        return null;
    }

    /**
     * Trailing bare admin is only removed after tổ/thôn/căn hộ-style anchors — not after số nhà, ngõ, đường or an
     * area abbreviation (KĐT, KCN…), where the same words are the street or project name
     * ({@code Số 7 Lý Thái Tổ}, {@code KĐT Văn Quán} — legacy ward names).
     */
    private boolean safeToStripTrailingBare(Context ctx, int rangeStart, int bareStart, int bareEnd) {
        if (bareStart <= rangeStart) return true;
        boolean onlyRemovedBefore = true;
        for (int k = rangeStart; k < bareStart; k++) {
            if (!ctx.removed[k] && !ctx.tokens.get(k).separator()) onlyRemovedBefore = false;
        }
        // "P.2 | TÂN BÌNH": everything before it was already an administrative unit.
        if (onlyRemovedBefore) return true;
        KeywordScanner.Hit hit = null;
        boolean sawCode = false;
        // Walk left across value tokens to the keyword (Tổ 3 | Đa Sỹ).
        int i = bareStart - 1;
        while (i >= rangeStart && !ctx.removed[i] && !ctx.tokens.get(i).separator()) {
            if (isAreaAbbreviation(ctx.tokens.get(i))) {
                // "KĐT HỒNG HÀ | TỨ HIỆP" is the project name; "CC 302 | CẦU GIẤY" already took its code.
                if (!sawCode) return false;
                i--;
                continue;
            }
            hit = scanner.longestAt(ctx.tokens, i, ctx.removed);
            if (hit != null) break;
            sawCode |= VadsText.containsDigit(ctx.tokens.get(i).bare());
            i--;
        }
        if (hit == null) return false;
        // "Thôn Tam | Sơn" keeps its one-word tail; "Thôn Ngọc | Lạc Đạo Văn Lâm" still drops multi-word units.
        if (!sawCode && (bareEnd - bareStart < 2 || hit.end() >= bareStart)) return false;
        return switch (hit.rule().type()) {
            case RESIDENTIAL_GROUP, HAMLET, UNIT, ROOM, FLOOR -> true;
            default -> false;
        };
    }

    /**
     * {@code 20/246 ĐÀ NẴNG}, {@code SỐ 3 PHÚ THỌ}, {@code 124 XÃ ĐÀN}: words right after a bare house number are the
     * street name even when they spell an administrative unit.
     */
    private boolean followsBareHouseNumber(Context ctx, int start) {
        int number = start - 1;
        if (number < 0 || ctx.removed[number] || ctx.tokens.get(number).separator()
                || !VadsPatterns.isHouseNumberLike(ctx.tokens.get(number).bare())) {
            return false;
        }
        int before = number - 1;
        if (before < 0 || ctx.removed[before] || ctx.tokens.get(before).separator()) return true;
        return HOUSE_NUMBER_WORDS.contains(VadsText.foldKey(ctx.tokens.get(before).bare()));
    }

    /** Multi-letter abbreviations such as {@code KĐT}, {@code KCN}, {@code CC}: the following words are their name. */
    private boolean isAreaAbbreviation(Token token) {
        if (token.separator()) return false;
        AbbreviationRule rule = rules.abbreviation(token.form());
        return rule != null && !rule.isSingleLetter();
    }

    /**
     * {@code 15 HÀNG KHOAI HOÀN KIẾM}, {@code SỐ 9 TRẦN DUY HƯNG CẦU GIẤY}: a multi-word district (or the selected
     * ward) written after "number + street name" is administrative. The street keeps at least one word, so
     * {@code SỐ 25 PHỐ HUẾ} is never emptied.
     */
    private boolean isDistrictAfterStreetName(Context ctx, int rangeStart, int bareStart, int bareEnd, Classified c) {
        if (bareEnd - bareStart < 2) return false;
        boolean district = c.level == AdminUnitLevel.DISTRICT
                && (c.status == MentionStatus.LEGACY || c.status == MentionStatus.MATCHES_SELECTED);
        boolean selectedWard = c.level == AdminUnitLevel.WARD && c.status == MentionStatus.MATCHES_SELECTED;
        if (!district && !selectedWard) return false;
        int k = rangeStart;
        while (k < bareStart && (ctx.removed[k] || ctx.tokens.get(k).separator())) k++;
        if (k >= bareStart) return false;
        KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, k, ctx.removed);
        if (hit != null) {
            ComponentType type = hit.rule().type();
            if (type != ComponentType.HOUSE_NUMBER && type != ComponentType.ALLEY && type != ComponentType.LANE) {
                return false;
            }
            k = hit.end();
        } else if ("sn".equals(VadsText.foldKey(ctx.tokens.get(k).bare()))) {
            k++;
        }
        if (k >= bareStart || ctx.removed[k] || !VadsPatterns.isHouseNumberLike(ctx.tokens.get(k).bare())) return false;
        int nameWords = 0;
        for (k++; k < bareStart; k++) {
            String word = ctx.tokens.get(k).bare();
            if (ctx.removed[k] || ctx.tokens.get(k).separator() || word.isEmpty() || !Character.isLetter(word.charAt(0))) {
                return false;
            }
            // "CT10B KĐT | ĐẠI THANH": KĐT's name may equal the selected ward — keep it.
            if (isAreaAbbreviation(ctx.tokens.get(k))) return false;
            KeywordScanner.Hit inner = scanner.longestAt(ctx.tokens, k, ctx.removed);
            if (inner != null && inner.rule().type() != ComponentType.STREET) return false;
            nameWords++;
        }
        return nameWords >= 1;
    }

    private Found matchPrefixedAt(Context ctx, int i) {
        if (ctx.removed[i] || ctx.covered[i] || ctx.tokens.get(i).separator()) return null;
        KeywordScanner.Hit keyword = scanner.longestAt(ctx.tokens, i, ctx.removed);
        for (AdminPrefixRule prefix : rules.adminPrefixes()) {
            int prefixLen = prefix.tokens().size();
            if (keyword != null && keyword.length() > prefixLen) continue;

            Found glued = matchGlued(ctx, i, prefix);
            if (glued != null) return glued;

            Boolean exact = matchPrefixTokens(ctx, i, prefix);
            if (exact == null) continue;
            if (!prefix.abbreviated() && !exact && followsBareHouseNumber(ctx, i)) continue;
            int nameStart = i + prefixLen;
            int available = wordsFrom(ctx, nameStart);
            for (int len = Math.min(MAX_NAME_TOKENS, available); len >= 1; len--) {
                String key = AdminNameKeys.lookupKey(join(ctx.tokens, nameStart, nameStart + len));
                Classified c = classifyPrefixed(ctx, prefix.level(), key);
                if (c == null || !trusted(ctx, prefix, exact, key, c, nameStart + len)) continue;
                return new Found(i, nameStart + len, c);
            }
            if (!prefix.abbreviated() && exact && available >= 1 && available <= MAX_UNKNOWN_NAME_TOKENS
                    && endsSegment(ctx, nameStart + available) && !followsBareHouseNumber(ctx, i)) {
                return new Found(i, nameStart + available,
                        new Classified(MentionStatus.UNKNOWN, levelOf(prefix.level()), null));
            }
        }
        return null;
    }

    /** "p15", "q1": abbreviated numbered units written without separator. */
    private Found matchGlued(Context ctx, int i, AdminPrefixRule prefix) {
        if (!prefix.abbreviated() || prefix.tokens().size() != 1) return null;
        Matcher m = GLUED_NUMBERED.matcher(ctx.tokens.get(i).form().fold());
        if (!m.matches() || !m.group(1).equals(prefix.tokens().get(0).fold())) return null;
        String key = AdminNameKeys.lookupKey(m.group(2));
        Classified c = classifyPrefixed(ctx, prefix.level(), key);
        return c != null && trusted(ctx, prefix, false, key, c, i + 1) ? new Found(i, i + 1, c) : null;
    }

    /** {@code null} = no match, {@code true} = accented match, {@code false} = match on unaccented input. */
    private Boolean matchPrefixTokens(Context ctx, int i, AdminPrefixRule prefix) {
        int len = prefix.tokens().size();
        if (i + len > ctx.tokens.size()) return null;
        boolean exact = true;
        for (int t = 0; t < len; t++) {
            Token token = ctx.tokens.get(i + t);
            if (token.separator() || ctx.removed[i + t]) return null;
            TextForm.Match m = token.form().matchAgainst(prefix.tokens().get(t));
            if (m == TextForm.Match.NONE) return null;
            if (m == TextForm.Match.FOLD_ONLY) exact = false;
        }
        return exact;
    }

    /**
     * Abbreviated or unaccented prefixes are weaker evidence: numbered names ("P.3", "Q1") must belong to the selected
     * area, and "P" + number inside a building address is a room, not a ward (VADS 4.6) — unless a district name
     * follows it ({@code P.2 TÂN BÌNH} is Phường 2, Quận Tân Bình).
     */
    private boolean trusted(Context ctx, AdminPrefixRule prefix, boolean exact, String key, Classified c,
                            int nameEnd) {
        boolean numbered = key.matches("\\d+");
        if (!numbered) return true;
        boolean weak = prefix.abbreviated() || !exact;
        if (weak && c.status != MentionStatus.MATCHES_SELECTED && c.status != MentionStatus.LEGACY) return false;
        if (!(prefix.abbreviated() && prefix.level() == AdminPrefixLevel.WARD && ctx.buildingContext)) return true;
        return followedByDistrictName(ctx, nameEnd);
    }

    private boolean followedByDistrictName(Context ctx, int start) {
        int available = wordsFrom(ctx, start);
        for (int len = Math.min(MAX_NAME_TOKENS, available); len >= 1; len--) {
            String key = AdminNameKeys.lookupKey(join(ctx.tokens, start, start + len));
            if (key.isEmpty() || VadsText.containsDigit(key)) continue;
            for (AdminNameEntry e : index.find(key)) {
                if (e.level() == AdminUnitLevel.DISTRICT && e.era() == AdminEra.LEGACY
                        && ctx.legacyProvinceCodes.contains(e.provinceCode())) {
                    return true;
                }
            }
        }
        return false;
    }

    private Classified classifyPrefixed(Context ctx, AdminPrefixLevel level, String key) {
        if (key.isEmpty()) return null;
        List<AdminNameEntry> candidates = new ArrayList<>();
        for (AdminNameEntry e : index.find(key)) {
            boolean ok = switch (level) {
                case WARD -> e.level() == AdminUnitLevel.WARD;
                case DISTRICT -> e.level() == AdminUnitLevel.DISTRICT;
                case CITY -> e.level() == AdminUnitLevel.PROVINCE || e.level() == AdminUnitLevel.DISTRICT;
                case PROVINCE -> e.level() == AdminUnitLevel.PROVINCE;
            };
            if (ok) candidates.add(e);
        }
        if (level == AdminPrefixLevel.CITY || level == AdminPrefixLevel.PROVINCE) {
            AdminNameEntry alias = aliasEntry(key);
            if (alias != null) candidates.add(alias);
        }
        return classify(ctx, candidates);
    }

    /** Bare names are only removed when they fill a whole comma-separated segment. */
    private Classified classifyBare(Context ctx, String key) {
        Classified hit = classifyBareKey(ctx, key);
        if (hit != null) return hit;
        // "BA ĐÌNH HN" / "TÂY HỒ HÀ NỘI" — retry without trailing province alias (catalog match only).
        String trimmed = stripTrailingProvinceAlias(key);
        return trimmed.equals(key) ? null : classifyBareKey(ctx, trimmed);
    }

    private Classified classifyBareKey(Context ctx, String key) {
        if (key.isEmpty() || VadsText.containsDigit(key)) return null;
        SelectedAdministrativeUnit sel = ctx.selected;
        if (key.equals(AdminNameKeys.lookupKey(sel.wardName())) || key.equals(AdminNameKeys.lookupKey(sel.wardFullName()))) {
            return new Classified(MentionStatus.MATCHES_SELECTED, AdminUnitLevel.WARD,
                    new AdminNameEntry(AdminUnitLevel.WARD, AdminEra.CURRENT, sel.wardCode(), sel.provinceCode(),
                            sel.wardFullName()));
        }
        Classified province = classifyProvinceName(ctx, key);
        if (province != null) return province;
        // Whole-segment bare names: legacy/current wards and districts in the selected province's area
        // (e.g. "Đồng Nhân", "Tân Hưng") so they are stripped instead of lingering as unresolved text.
        List<AdminNameEntry> units = new ArrayList<>();
        for (AdminNameEntry e : index.find(key)) {
            if (e.level() != AdminUnitLevel.DISTRICT && e.level() != AdminUnitLevel.WARD) continue;
            if (e.era() == AdminEra.LEGACY && ctx.legacyProvinceCodes.contains(e.provinceCode())) {
                units.add(e);
            } else if (e.era() == AdminEra.CURRENT && e.level() == AdminUnitLevel.WARD
                    && e.provinceCode().equals(sel.provinceCode())) {
                units.add(e);
            } else if (e.era() == AdminEra.CURRENT && e.level() == AdminUnitLevel.DISTRICT) {
                // Current districts no longer exist post-merge; still treat as conflict/legacy signal if keyed.
                units.add(e);
            }
        }
        return classify(ctx, units);
    }

    private String stripTrailingProvinceAlias(String key) {
        String[] parts = key.trim().split("\\s+");
        if (parts.length < 2) return key;
        for (int take = 1; take <= Math.min(3, parts.length - 1); take++) {
            StringBuilder alias = new StringBuilder();
            for (int i = parts.length - take; i < parts.length; i++) {
                if (!alias.isEmpty()) alias.append(' ');
                alias.append(parts[i]);
            }
            String aliasKey = AdminNameKeys.lookupKey(alias.toString());
            if (rules.provinceCodeForAlias(aliasKey) == null
                    && !COUNTRY_KEYS.contains(aliasKey)
                    && index.find(aliasKey).stream().noneMatch(e -> e.level() == AdminUnitLevel.PROVINCE)) {
                continue;
            }
            StringBuilder left = new StringBuilder();
            for (int i = 0; i < parts.length - take; i++) {
                if (!left.isEmpty()) left.append(' ');
                left.append(parts[i]);
            }
            return left.toString();
        }
        return key;
    }

    private Classified classifyProvinceName(Context ctx, String key) {
        if (key.isEmpty() || VadsText.containsDigit(key)) return null;
        if (COUNTRY_KEYS.contains(key)) {
            return new Classified(MentionStatus.MATCHES_SELECTED, AdminUnitLevel.COUNTRY, null);
        }
        List<AdminNameEntry> candidates = new ArrayList<>();
        for (AdminNameEntry e : index.find(key)) {
            if (e.level() == AdminUnitLevel.PROVINCE) candidates.add(e);
        }
        AdminNameEntry alias = aliasEntry(key);
        if (alias != null) candidates.add(alias);
        return classify(ctx, candidates);
    }

    private AdminNameEntry aliasEntry(String key) {
        String code = rules.provinceCodeForAlias(key);
        return code == null ? null : new AdminNameEntry(AdminUnitLevel.PROVINCE, AdminEra.CURRENT, code, code, null);
    }

    private Classified classify(Context ctx, List<AdminNameEntry> candidates) {
        if (candidates.isEmpty()) return null;
        SelectedAdministrativeUnit sel = ctx.selected;
        for (AdminNameEntry e : candidates) {
            if (e.era() == AdminEra.CURRENT && e.level() == AdminUnitLevel.WARD && e.code().equals(sel.wardCode())) {
                return new Classified(MentionStatus.MATCHES_SELECTED, e.level(), e);
            }
            if (e.era() == AdminEra.CURRENT && e.level() == AdminUnitLevel.PROVINCE
                    && e.code().equals(sel.provinceCode())) {
                return new Classified(MentionStatus.MATCHES_SELECTED, e.level(), e);
            }
        }
        for (AdminNameEntry e : candidates) {
            if (e.era() == AdminEra.LEGACY && ctx.legacyProvinceCodes.contains(e.provinceCode())) {
                return new Classified(MentionStatus.LEGACY, e.level(), e);
            }
        }
        for (AdminNameEntry e : candidates) {
            if (e.era() == AdminEra.CURRENT) return new Classified(MentionStatus.CONFLICT, e.level(), e);
        }
        AdminNameEntry first = candidates.get(0);
        return new Classified(MentionStatus.CONFLICT, first.level(), first);
    }

    private boolean hasBuildingContext(List<Token> tokens) {
        for (int i = 0; i < tokens.size(); i++) {
            KeywordScanner.Hit hit = scanner.longestAt(tokens, i, null);
            if (hit != null && hit.rule().type().isBuildingContext() && hit.end() < tokens.size()
                    && !tokens.get(hit.end()).separator()) {
                return true;
            }
        }
        return false;
    }

    private void accept(Context ctx, Found found) {
        // UNKNOWN mapping: keep tokens in the stream (INV-02) and still record the mention for warning.
        if (found.classified.status != MentionStatus.UNKNOWN) {
            for (int k = found.start; k < found.end; k++) ctx.removed[k] = true;
        }
        Token first = ctx.tokens.get(found.start);
        Token last = ctx.tokens.get(found.end - 1);
        AdminNameEntry entry = found.classified.entry;
        ctx.mentions.add(new AdminMention(ctx.field,
                ctx.text.rawSlice(first.start(), last.end()),
                ctx.text.rawStart(first.start()), ctx.text.rawEnd(last.end()),
                found.classified.level, entry == null ? null : entry.era(), found.classified.status,
                entry == null ? null : entry.code(), entry == null ? null : entry.fullName()));
    }

    private static AdminUnitLevel levelOf(AdminPrefixLevel level) {
        return switch (level) {
            case WARD -> AdminUnitLevel.WARD;
            case DISTRICT, CITY -> AdminUnitLevel.DISTRICT;
            case PROVINCE -> AdminUnitLevel.PROVINCE;
        };
    }

    private boolean isKeywordTail(Context ctx, int i) {
        Token t = ctx.tokens.get(i);
        return !t.separator() && rules.isKeywordTail(t.form().fold());
    }

    private static int lastWord(Context ctx) {
        for (int i = ctx.tokens.size() - 1; i >= 0; i--) {
            if (!ctx.tokens.get(i).separator() && !ctx.removed[i]) return i;
        }
        return -1;
    }

    private static boolean allWords(Context ctx, int start, int end) {
        for (int k = start; k < end; k++) {
            if (ctx.removed[k] || ctx.tokens.get(k).separator()) return false;
        }
        return true;
    }

    private static int wordsFrom(Context ctx, int start) {
        int k = start;
        while (k < ctx.tokens.size() && !ctx.removed[k] && !ctx.tokens.get(k).separator()) k++;
        return k - start;
    }

    private static boolean endsSegment(Context ctx, int index) {
        return index >= ctx.tokens.size() || ctx.tokens.get(index).separator();
    }

    private static String join(List<Token> tokens, int start, int end) {
        StringBuilder sb = new StringBuilder();
        for (int k = start; k < end; k++) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(tokens.get(k).bare());
        }
        return sb.toString();
    }

    private record Classified(MentionStatus status, AdminUnitLevel level, AdminNameEntry entry) {}

    private record Found(int start, int end, Classified classified) {}

    private static final class Context {
        final PreprocessedText text;
        final List<Token> tokens;
        final SelectedAdministrativeUnit selected;
        final String field;
        final boolean[] removed;
        final Set<String> legacyProvinceCodes;
        final List<AdminMention> mentions;
        final List<String> strippedNotes;
        final List<String> strippedNoise;
        final List<RemovedContent> removedContent;
        final List<SideContent> sideContents;
        boolean[] covered;
        boolean buildingContext;

        Context(PreprocessedText text, List<Token> tokens, SelectedAdministrativeUnit selected, String field,
                boolean[] removed, Set<String> legacyProvinceCodes, List<AdminMention> mentions,
                List<String> strippedNotes, List<String> strippedNoise, List<RemovedContent> removedContent,
                List<SideContent> sideContents) {
            this.text = text;
            this.tokens = tokens;
            this.selected = selected;
            this.field = field;
            this.removed = removed;
            this.legacyProvinceCodes = legacyProvinceCodes;
            this.mentions = mentions;
            this.strippedNotes = strippedNotes;
            this.strippedNoise = strippedNoise;
            this.removedContent = removedContent;
            this.sideContents = sideContents;
        }
    }
}
