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
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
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
    private static final Set<String> ADMIN_ABBREVIATIONS = Set.of("hn", "hcm", "cg", "hbt", "lb");
    private static final Set<String> PLACE_PREFIXES = Set.of(
            "ta", "huu", "dong", "tay", "nam", "bac", "thuong", "ha", "noi", "ngoai");
    private static final String FORMER_CU_MARKS = VadsText.marks("cũ");
    private static final Set<String> CORE_KEYWORDS = Set.of(
            "so", "sn", "nha", "ngo", "ngach", "hem", "kiet", "duong", "pho", "thon", "xom", "ap",
            "to", "tdp", "doi", "lo", "can", "tang", "toa", "chung");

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
        removeRelativeCues(ctx);
        removeDirectionalNoise(ctx);
        ctx.catalogDash = catalogNameDashes(ctx);
        removeWholeSegments(ctx);
        removePrefixedExpressions(ctx);
        removeAbbreviatedUnknownXa(ctx);
        removeTrailingProvinces(ctx);
        removeTrailingBareAdmin(ctx);
        removeDashAdminTails(ctx);
        removeTrailingAdminAbbreviations(ctx);
        removeLeftoverFormerMarkers(ctx);
        removeTrailingProvinces(ctx);
        removeDanglingDashes(ctx);
        stripHyphenLeftByRemovedTail(ctx);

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
            // Catch this before "cổng" is tokenized as a building access component.
            boolean gateCall = i > 0 && i + 4 < ctx.tokens.size()
                    && ctx.tokens.get(i).bare().equalsIgnoreCase("đến")
                    && "đến cổng thì gọi kh".equalsIgnoreCase(joinBare(ctx.tokens, i, i + 5));
            if (!gateCall && !isDenLienHeAt(ctx, i)) continue;
            int end = i;
            while (end < ctx.tokens.size() && !ctx.tokens.get(end).separator()) end++;
            int start = i;
            if (start > 0 && isDashSep(ctx.tokens.get(start - 1))) start--;
            String note = joinBare(ctx.tokens, i, end).trim();
            for (int k = start; k < end; k++) ctx.removed[k] = true;
            if (gateCall) {
                int rawStart = ctx.text.rawStart(ctx.tokens.get(i).start());
                int rawEnd = ctx.text.rawEnd(ctx.tokens.get(end - 1).end());
                ctx.sideContents.add(new SideContent(SideContentKind.OPERATIONAL_NOTE,
                        ctx.text.raw().substring(rawStart, rawEnd), rawStart, rawEnd));
            } else if (!note.isEmpty()) ctx.strippedNoise.add(note);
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
            if (directionalTokenBelongsToName(ctx, i)) continue;
            ctx.removed[i] = true;
            ctx.strippedNoise.add(ctx.tokens.get(i).bare());
        }
    }

    /**
     * {@code … GẦN BV ĐỨC PHÚC}, {@code … - GỬI CỔNG BẢO VỆ}: drop the delivery clause when another
     * address core exists. A cue-only line stays so the validator can keep {@code LANDMARK_ONLY}.
     */
    private void removeRelativeCues(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) {
                i++;
                continue;
            }
            int cueLen = relativeCueLength(ctx, i);
            if (cueLen == 0) {
                i++;
                continue;
            }
            // Leading "GẦN VĂN MIẾU, SỐ 10 …" stays a landmark cue. Only trailing notes after a core are dropped.
            if (!isTrailingCue(ctx, i)) {
                i += cueLen;
                continue;
            }
            int clauseEnd = i + cueLen;
            while (clauseEnd < ctx.tokens.size() && !isCommaBoundary(ctx, clauseEnd)) clauseEnd++;
            if (!hasAddressCoreOutside(ctx, i, clauseEnd)) {
                i += cueLen;
                continue;
            }
            int start = i;
            if (start > 0 && isDashSep(ctx.tokens.get(start - 1))) start--;
            String note = joinBare(ctx.tokens, i, clauseEnd).trim();
            for (int k = start; k < clauseEnd; k++) ctx.removed[k] = true;
            if (!note.isEmpty()) recordInstruction(ctx, note, i, clauseEnd);
            i = clauseEnd;
        }
    }

    private boolean isTrailingCue(Context ctx, int i) {
        for (int k = i - 1; k >= 0; k--) {
            if (ctx.removed[k]) continue;
            Token token = ctx.tokens.get(k);
            if (token.separator()) return isCommaBoundary(ctx, k) || isDashSep(token);
            return false;
        }
        return false;
    }

    private int relativeCueLength(Context ctx, int i) {
        String fold = VadsText.foldKey(ctx.tokens.get(i).bare());
        if ("gan".equals(fold) || "gui".equals(fold)) return 1;
        int next = nextWord(ctx, i + 1);
        if ("doi".equals(fold) && next >= 0 && "dien".equals(VadsText.foldKey(ctx.tokens.get(next).bare()))) {
            return next - i + 1;
        }
        return 0;
    }

    private boolean hasAddressCoreOutside(Context ctx, int clauseStart, int clauseEnd) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (i >= clauseStart && i < clauseEnd) continue;
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            String bare = ctx.tokens.get(i).bare();
            if (VadsPatterns.isHouseNumberLike(bare) || VadsText.containsDigit(bare)) return true;
            if (CORE_KEYWORDS.contains(VadsText.foldKey(bare))) return true;
        }
        return false;
    }

    private static boolean isCommaBoundary(Context ctx, int i) {
        if (i < 0 || i >= ctx.tokens.size()) return true;
        Token token = ctx.tokens.get(i);
        return token.separator() && (",".equals(token.text()) || ";".equals(token.text()) || "|".equals(token.text()));
    }

    /** {@code X.PHÌ MÔ}: abbreviated xã/huyện with a name, even when the name is missing from the local catalog. */
    private void removeAbbreviatedUnknownXa(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) {
                i++;
                continue;
            }
            Token token = ctx.tokens.get(i);
            String fold = VadsText.foldKey(token.bare());
            boolean xa = "x".equals(fold) && token.dotted();
            boolean huyen = "h".equals(fold) && token.dotted();
            boolean quan = "q".equals(fold) && token.dotted();
            if (!xa && !huyen && !quan) {
                i++;
                continue;
            }
            // "TÒA H. BỆNH VIỆN": H. is a tower letter, not huyện. Only strip at a segment start.
            if (!isSegmentStart(ctx, i)) {
                i++;
                continue;
            }
            int nameStart = i + 1;
            while (nameStart < ctx.tokens.size() && ctx.removed[nameStart]) nameStart++;
            if (nameStart >= ctx.tokens.size() || ctx.tokens.get(nameStart).separator()) {
                i++;
                continue;
            }
            int end = nameStart;
            int words = 0;
            while (end < ctx.tokens.size() && !ctx.tokens.get(end).separator() && !ctx.removed[end]
                    && words < MAX_UNKNOWN_NAME_TOKENS) {
                if (VadsText.containsDigit(ctx.tokens.get(end).bare())) break;
                words++;
                end++;
            }
            if (words == 0) {
                i++;
                continue;
            }
            Classified known = classifyBare(ctx, AdminNameKeys.lookupKey(joinWords(ctx, nameStart, end)));
            boolean substantial = words >= 2 || ctx.tokens.get(nameStart).bare().length() >= 3;
            if (known == null && !substantial) {
                i++;
                continue;
            }
            if (known == null) {
                known = new Classified(MentionStatus.LEGACY,
                        xa ? AdminUnitLevel.WARD : AdminUnitLevel.DISTRICT, null);
            }
            accept(ctx, new Found(i, end, known.status == MentionStatus.UNKNOWN
                    ? new Classified(MentionStatus.LEGACY, known.level, known.entry) : known));
            i = end;
        }
    }

    /** Dash-separated district/province tails, plus a ward sitting between a street and that district. */
    private void removeDashAdminTails(Context ctx) {
        boolean strippedAdminTail = false;
        while (true) {
            int last = lastWord(ctx);
            if (last < 0) return;
            int start = last;
            while (start > 0 && !ctx.tokens.get(start - 1).separator() && !ctx.removed[start - 1]) start--;
            if (!followsDashSeparator(ctx, start) || isCatalogDash(ctx, start - 1)) return;
            String key = AdminNameKeys.lookupKey(joinWords(ctx, start, last + 1));
            Classified c = classifyBare(ctx, key);
            if (c == null) return;
            // "ĐỘI NHÂN - VĨNH PHÚC": Vĩnh Phúc is a former Hà Nội ward / street, not a province tail.
            if (c.level == AdminUnitLevel.PROVINCE && c.status == MentionStatus.CONFLICT
                    && nameAlsoLocalUnit(ctx, key)) {
                c = new Classified(MentionStatus.LEGACY, AdminUnitLevel.WARD, c.entry);
            }
            boolean districtOrProvince = c.level == AdminUnitLevel.DISTRICT || c.level == AdminUnitLevel.PROVINCE
                    || c.level == AdminUnitLevel.COUNTRY;
            boolean wardAfterAdminTail = c.level == AdminUnitLevel.WARD && strippedAdminTail;
            if (wardAfterAdminTail && nameAlsoConflictingProvince(ctx, key)) return;
            if (!districtOrProvince && !wardAfterAdminTail) return;
            if (!hasAddressCoreOutside(ctx, start, last + 1)) return;
            accept(ctx, new Found(start, last + 1, c));
            for (int k = start - 1; k >= 0; k--) {
                if (ctx.removed[k]) continue;
                if (isDashSep(ctx.tokens.get(k))) ctx.removed[k] = true;
                break;
            }
            if (districtOrProvince) strippedAdminTail = true;
        }
    }

    private void removeTrailingAdminAbbreviations(Context ctx) {
        for (int round = 0; round < 3; round++) {
            int last = lastWord(ctx);
            if (last < 0) return;
            String fold = VadsText.foldKey(ctx.tokens.get(last).bare());
            if (!ADMIN_ABBREVIATIONS.contains(fold)) return;
            if (!hasAddressCoreOutside(ctx, last, last + 1)) return;
            ctx.removed[last] = true;
            recordInstruction(ctx, ctx.tokens.get(last).bare(), last, last + 1);
        }
    }

    private void removeLeftoverFormerMarkers(Context ctx) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            Token marker = ctx.tokens.get(i);
            // Unaccented CU is "cư" in CHUNG CU / DÂN CU / CU BA, not leftover "cũ".
            if (!"cu".equals(VadsText.foldKey(marker.bare()))) continue;
            if (!FORMER_CU_MARKS.equals(marker.form().marks())) continue;
            if (!boundedByDashOrComma(ctx, i)) continue;
            ctx.removed[i] = true;
            recordInstruction(ctx, ctx.tokens.get(i).bare(), i, i + 1);
            if (i > 0 && isDashSep(ctx.tokens.get(i - 1))) ctx.removed[i - 1] = true;
        }
    }

    private static boolean isSegmentStart(Context ctx, int i) {
        for (int k = i - 1; k >= 0; k--) {
            if (ctx.removed[k]) continue;
            Token token = ctx.tokens.get(k);
            if (!token.separator()) return false;
            return isCommaBoundary(ctx, k) || ".".equals(token.text());
        }
        return true;
    }

    /** {@code XÃ CỔ LOA - CŨ, THÔN}: leftover cũ sits between dash/comma, not inside a name. */
    private static boolean boundedByDashOrComma(Context ctx, int i) {
        boolean left = i == 0;
        for (int k = i - 1; k >= 0; k--) {
            if (ctx.removed[k]) continue;
            Token token = ctx.tokens.get(k);
            left = token.separator() && (isDashSep(token) || isCommaBoundary(ctx, k));
            break;
        }
        boolean right = true;
        for (int k = i + 1; k < ctx.tokens.size(); k++) {
            if (ctx.removed[k]) continue;
            Token token = ctx.tokens.get(k);
            right = token.separator() && (isDashSep(token) || isCommaBoundary(ctx, k) || ".".equals(token.text()));
            break;
        }
        return left && right;
    }

    /** Dropped cues / leftover markers stay off the blocking NON_ADDRESS_CONTENT path. */
    private static void recordInstruction(Context ctx, String text, int start, int end) {
        int rawStart = ctx.text.rawStart(ctx.tokens.get(start).start());
        int rawEnd = ctx.text.rawEnd(ctx.tokens.get(Math.max(start, end - 1)).end());
        ctx.removedContent.add(new RemovedContent(
                text, "INSTRUCTION_NOISE_REMOVED", RuleIds.SAN_NOISE_STRIP, rawStart, rawEnd));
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
        return "-".equals(t) || "_".equals(t) || "–".equals(t) || "—".equals(t);
    }

    /** {@code LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO}: the name after a spaced dash is the second street. */
    private static boolean followsDashSeparator(Context ctx, int segmentStart) {
        for (int i = segmentStart - 1; i >= 0; i--) {
            if (ctx.removed[i]) continue;
            if (!ctx.tokens.get(i).separator()) return false;
            return isDashSep(ctx.tokens.get(i));
        }
        return false;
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
            if (isAdminBoundary(ctx, i) || isCatalogDash(ctx, i)) {
                i++;
                continue;
            }
            int end = i;
            while (end < ctx.tokens.size() && !isAdminBoundary(ctx, end)) end++;
            Found prefixed = matchPrefixedAt(ctx, i);
            if (prefixed != null && prefixed.end == end) {
                accept(ctx, prefixed);
            } else if (!followsDashSeparator(ctx, i) && !commaSegmentIsAddressCore(ctx, i)
                    && !followsBareHouseNumber(ctx, i) && !conflictingProvinceIsStreetCore(ctx, i, end)) {
                Classified bare = classifyBare(ctx, AdminNameKeys.lookupKey(joinWords(ctx, i, end)));
                if (bare != null) accept(ctx, new Found(i, end, bare));
            }
            i = end;
        }
    }

    private void removePrefixedExpressions(Context ctx) {
        int i = 0;
        while (i < ctx.tokens.size()) {
            if (ctx.removed[i] || isAdminBoundary(ctx, i) || isCatalogDash(ctx, i)) {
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
            if (isAdminBoundary(ctx, i) || isCatalogDash(ctx, i)) {
                i++;
                continue;
            }
            int end = i;
            while (end < ctx.tokens.size() && !isAdminBoundary(ctx, end)) end++;
            if (!followsDashSeparator(ctx, i)) {
                for (int round = 0; round < 3; round++) {
                    Found found = trailingMatchInRange(ctx, i, end, false);
                    if (found == null) break;
                    accept(ctx, found);
                    end = found.start;
                }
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
        int maxLen = rangeContainsCatalogDash(ctx, rangeStart, last + 1) ? MAX_NAME_TOKENS : 4;
        List<Integer> trailingWords = trailingAdminWordIndexes(ctx, rangeStart, last + 1);
        for (int len = Math.min(maxLen, trailingWords.size()); len >= 1; len--) {
            int start = trailingWords.get(trailingWords.size() - len);
            if (start < rangeStart || !allWords(ctx, start, last + 1)) continue;
            if (start > rangeStart && isKeywordTail(ctx, previousWord(ctx, start))) continue;
            if (followsBareHouseNumber(ctx, start)) continue;
            if (start <= rangeStart && commaSegmentIsAddressCore(ctx, rangeStart)) continue;
            if (start <= rangeStart && conflictingProvinceIsStreetCore(ctx, rangeStart, last + 1)) continue;
            String key = AdminNameKeys.lookupKey(joinWords(ctx, start, last + 1));
            if (provinceOnly) {
                Classified c = classifyProvinceName(ctx, key);
                if (c != null && c.status == MentionStatus.CONFLICT
                        && continuesStreetName(ctx, rangeStart, start)) {
                    continue;
                }
                if (c != null && c.status == MentionStatus.CONFLICT
                        && provinceNameIsAddressCore(ctx, rangeStart, start)) {
                    continue;
                }
                if (c != null && c.status == MentionStatus.CONFLICT && nameAlsoLocalUnit(ctx, key)
                        && continuesStreetName(ctx, rangeStart, start)) {
                    continue;
                }
                if (c != null) return new Found(start, last + 1, c);
                continue;
            }
            Classified c = classifyBare(ctx, key);
            if (c == null) c = classifyProvinceName(ctx, key);
            if (c == null) continue;
            // "82 NGỤY NHƯ KON TUM": a conflicting province that continues a street name is not admin.
            if (c.status == MentionStatus.CONFLICT && c.level == AdminUnitLevel.PROVINCE
                    && continuesStreetName(ctx, rangeStart, start)) {
                continue;
            }
            // Do not strip street/KĐT name tails that collide with admin names
            // ("Số 7 Lý Thái Tổ", "Ngõ 10 Láng Hạ", "KĐT Văn Quán").
            if (safeToStripTrailingBare(ctx, rangeStart, start, last + 1)
                    || isReviewedProjectDistrict(ctx, rangeStart, start, last + 1, c)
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
            case UNIT, ROOM, FLOOR -> true;
            // "Tổ 3 Đa Sỹ" keeps Đa Sỹ; "Tổ 3 Đa Sỹ Kiến Hưng" still drops the trailing legacy ward.
            case RESIDENTIAL_GROUP, HAMLET -> hasPlaceNameBetween(ctx, hit.end(), bareStart);
            default -> false;
        };
    }

    private boolean hasPlaceNameBetween(Context ctx, int from, int bareStart) {
        for (int i = from; i < bareStart; i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            if (!VadsText.startsWithDigit(ctx.tokens.get(i).bare())) return true;
        }
        return false;
    }

    /**
     * {@code NGÕ 6/2 VĨNH PHÚC}: the trailing conflicting province name is the street itself.
     * {@code HỌC VIỆN … QUỐC GIA HỒ CHÍ MINH}: the province words finish an organization name.
     */
    private boolean provinceNameIsAddressCore(Context ctx, int rangeStart, int bareStart) {
        int prev = previousNonSeparator(ctx, bareStart);
        if (prev >= rangeStart && alleyCodeBeforeProvinceStreet(ctx, rangeStart, prev)) {
            return true;
        }
        String prevFold = "";
        for (int i = rangeStart; i < bareStart; i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            String fold = VadsText.foldKey(ctx.tokens.get(i).bare());
            if (fold.equals("vien") && prevFold.equals("hoc")) return true;
            if (fold.equals("gia") && prevFold.equals("quoc")) return true;
            prevFold = fold;
        }
        return false;
    }

    /** {@code NGÕ 6/2 VĨNH PHÚC}: alley code, then the province-named street. Not {@code KHẢI 7 BẮC GIANG}. */
    private boolean alleyCodeBeforeProvinceStreet(Context ctx, int rangeStart, int prev) {
        String bare = ctx.tokens.get(prev).bare();
        if (!bare.contains("/") && !VadsPatterns.isHouseNumberLike(bare) && !VadsText.containsDigit(bare)) {
            return false;
        }
        int before = previousNonSeparator(ctx, prev);
        if (before < rangeStart) return false;
        KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, before, ctx.removed);
        if (hit == null) return false;
        ComponentType type = hit.rule().type();
        return type == ComponentType.ALLEY || type == ComponentType.LANE || type == ComponentType.HOUSE_NUMBER;
    }

    private void stripHyphenLeftByRemovedTail(Context ctx) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            Token token = ctx.tokens.get(i);
            String text = token.text();
            if (text.length() < 2) continue;
            char last = text.charAt(text.length() - 1);
            if (last != '-' && last != '_' && last != '–' && last != '—') continue;
            boolean removedAfter = false;
            boolean remainingAfter = false;
            for (int k = i + 1; k < ctx.tokens.size(); k++) {
                if (ctx.tokens.get(k).separator()) continue;
                if (ctx.removed[k]) removedAfter = true;
                else remainingAfter = true;
            }
            if (removedAfter && !remainingAfter) {
                ctx.tokens.set(i, Token.word(text.substring(0, text.length() - 1), token.start(), token.end()));
            }
        }
    }

    private boolean nameAlsoLocalUnit(Context ctx, String key) {
        for (AdminNameEntry e : index.find(key)) {
            if (e.level() != AdminUnitLevel.DISTRICT && e.level() != AdminUnitLevel.WARD) continue;
            if (e.era() == AdminEra.LEGACY && ctx.legacyProvinceCodes.contains(e.provinceCode())) return true;
            if (e.era() == AdminEra.CURRENT && e.level() == AdminUnitLevel.WARD
                    && e.provinceCode().equals(ctx.selected.provinceCode())) {
                return true;
            }
        }
        return false;
    }

    private boolean nameAlsoConflictingProvince(Context ctx, String key) {
        Classified province = classifyProvinceName(ctx, key);
        return province != null && province.status == MentionStatus.CONFLICT;
    }

    private void removeDanglingDashes(Context ctx) {
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || !isDashSep(ctx.tokens.get(i))) continue;
            boolean left = false;
            boolean right = false;
            for (int k = i - 1; k >= 0; k--) {
                if (ctx.removed[k] || ctx.tokens.get(k).separator()) continue;
                left = true;
                break;
            }
            for (int k = i + 1; k < ctx.tokens.size(); k++) {
                if (ctx.removed[k] || ctx.tokens.get(k).separator()) continue;
                right = true;
                break;
            }
            if (left && !right) ctx.removed[i] = true;
        }
    }

    /** House number / alley / street already started, and at least one name word sits before the trailing province. */
    private boolean continuesStreetName(Context ctx, int rangeStart, int bareStart) {
        boolean sawAnchor = false;
        boolean sawName = false;
        for (int i = rangeStart; i < bareStart; i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, i, ctx.removed);
            if (hit != null) {
                ComponentType type = hit.rule().type();
                if (type == ComponentType.HOUSE_NUMBER || type == ComponentType.ALLEY || type == ComponentType.LANE
                        || type == ComponentType.STREET) {
                    sawAnchor = true;
                }
                i = hit.end() - 1;
                continue;
            }
            if (VadsPatterns.isHouseNumberLike(ctx.tokens.get(i).bare())) {
                sawAnchor = true;
                continue;
            }
            sawName = true;
        }
        return sawAnchor && sawName;
    }

    /**
     * Canonical detail keeps the street / place core after a comma:
     * {@code Số nhà 7, Lý Thái Tổ}, {@code Số nhà 18, Ngõ 433, Bạch Mai}, {@code Ngõ 10, Láng Hạ}.
     * A later bare admin name is still stripped once a street or place name is already present
     * ({@code Số nhà 40, Ngõ 80, Lê Trọng Tấn, Thanh Xuân}).
     */
    private boolean commaSegmentIsAddressCore(Context ctx, int segmentStart) {
        if (!hasPrecedingAddressAnchor(ctx, segmentStart)) return false;
        return !previousHasPlaceName(ctx, segmentStart);
    }

    private boolean hasPrecedingAddressAnchor(Context ctx, int before) {
        for (int i = 0; i < before; i++) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator()) continue;
            KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, i, ctx.removed);
            if (hit != null) {
                ComponentType type = hit.rule().type();
                if (isAddressAnchor(type)) {
                    return true;
                }
                i = hit.end() - 1;
                continue;
            }
            if (VadsPatterns.isHouseNumberLike(ctx.tokens.get(i).bare())
                    || HOUSE_NUMBER_WORDS.contains(VadsText.foldKey(ctx.tokens.get(i).bare()))) {
                return true;
            }
        }
        return false;
    }

    private boolean previousHasPlaceName(Context ctx, int before) {
        int i = 0;
        while (i < before) {
            if (ctx.removed[i] || isAdminBoundary(ctx, i) || isCatalogDash(ctx, i)) {
                i++;
                continue;
            }
            int end = i;
            while (end < before && !isAdminBoundary(ctx, end)) end++;
            if (segmentHasStreetOrPlaceName(ctx, i, end)) return true;
            i = end;
        }
        return false;
    }

    /**
     * A previous comma segment already names the street or place:
     * {@code Lê Trọng Tấn}, {@code Ngõ Hàng Bột}, {@code Phố Nhĩ}, {@code Thôn Phoe}.
     * Building / block names and numbered alleys do not count
     * ({@code Dãy Nhà Kinh Doanh}, {@code Toà D6}, {@code Ngõ 40}).
     */
    private boolean segmentHasStreetOrPlaceName(Context ctx, int start, int end) {
        boolean geoKeyword = false;
        boolean structureOnly = false;
        boolean letterName = false;
        int i = start;
        while (i < end) {
            if (ctx.removed[i] || ctx.tokens.get(i).separator() || isCatalogDash(ctx, i)) {
                i++;
                continue;
            }
            KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, i, ctx.removed);
            if (hit != null) {
                ComponentType type = hit.rule().type();
                if (isGeoNameKeyword(type)) geoKeyword = true;
                else if (isAddressAnchor(type) || type == ComponentType.ORGANIZATION
                        || type == ComponentType.RESIDENTIAL_AREA) {
                    structureOnly = true;
                }
                i = hit.end();
                continue;
            }
            String bare = ctx.tokens.get(i).bare();
            if (VadsPatterns.isHouseNumberLike(bare)
                    || VadsText.containsDigit(bare)
                    || HOUSE_NUMBER_WORDS.contains(VadsText.foldKey(bare))) {
                i++;
                continue;
            }
            if (!bare.isEmpty() && Character.isLetter(bare.charAt(0))) letterName = true;
            i++;
        }
        if (!letterName) return false;
        if (geoKeyword) return true;
        return !structureOnly;
    }

    private static boolean isGeoNameKeyword(ComponentType type) {
        return type == ComponentType.STREET || type == ComponentType.ALLEY || type == ComponentType.LANE
                || type == ComponentType.HAMLET || type == ComponentType.RESIDENTIAL_GROUP;
    }

    private static boolean isAddressAnchor(ComponentType type) {
        return type == ComponentType.HOUSE_NUMBER || type == ComponentType.ALLEY || type == ComponentType.LANE
                || type == ComponentType.STREET || type == ComponentType.RESIDENTIAL_GROUP
                || type == ComponentType.HAMLET || type == ComponentType.UNIT || type == ComponentType.BUILDING
                || type == ComponentType.URBAN_AREA || type == ComponentType.BLOCK || type == ComponentType.TOWER
                || type == ComponentType.FLOOR || type == ComponentType.ROOM || type == ComponentType.STAIRCASE
                || type == ComponentType.PLOT || type == ComponentType.VILLA;
    }

    /**
     * {@code 20/246 ĐÀ NẴNG}, {@code SỐ 3 PHÚ THỌ}, {@code 124 XÃ ĐÀN}: words right after a bare house number are the
     * street name even when they spell an administrative unit. Commas in the canonical form are ignored
     * ({@code Số nhà 124, Xã Đàn}).
     */
    private boolean followsBareHouseNumber(Context ctx, int start) {
        int number = previousNonSeparator(ctx, start);
        if (number < 0 || !VadsPatterns.isHouseNumberLike(ctx.tokens.get(number).bare())) {
            return false;
        }
        int before = previousNonSeparator(ctx, number);
        if (before < 0) return true;
        return HOUSE_NUMBER_WORDS.contains(VadsText.foldKey(ctx.tokens.get(before).bare()));
    }

    /**
     * {@code Thôn An Lãng Xã Hồng Phúc}, {@code Ngõ Xã Đàn}: {@code Xã} starts the place name, not an admin prefix.
     */
    private boolean followsHamletOrAlleyName(Context ctx, int start) {
        int i = previousNonSeparator(ctx, start);
        while (i >= 0) {
            KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, i, ctx.removed);
            if (hit != null) {
                ComponentType type = hit.rule().type();
                return type == ComponentType.HAMLET || type == ComponentType.RESIDENTIAL_GROUP
                        || type == ComponentType.ALLEY || type == ComponentType.LANE;
            }
            String bare = ctx.tokens.get(i).bare();
            if (bare.isEmpty() || (!Character.isLetter(bare.charAt(0)) && !VadsText.containsDigit(bare))) {
                return false;
            }
            i = previousNonSeparator(ctx, i);
        }
        return false;
    }

    private boolean followsStreetLikeAdminName(Context ctx, int start) {
        return followsBareHouseNumber(ctx, start) || followsHamletOrAlleyName(ctx, start);
    }

    /**
     * Canonical comma form can place a province-named street after earlier area names:
     * {@code Khu Thủ Đô, Số nhà 10, Ngõ 376, Vĩnh Phúc}, {@code Số nhà 794, Km 4, Đà Nẵng}.
     * Selected-province tails such as {@code Hà Nội} stay MATCHES_SELECTED and are still removed.
     */
    private boolean conflictingProvinceIsStreetCore(Context ctx, int start, int end) {
        String key = AdminNameKeys.lookupKey(joinWords(ctx, start, end));
        Classified province = classifyProvinceName(ctx, key);
        if (province == null || province.status != MentionStatus.CONFLICT) return false;
        if (followsBareHouseNumber(ctx, start)) return true;
        int prev = previousNonSeparator(ctx, start);
        if (prev >= 0 && alleyCodeBeforeProvinceStreet(ctx, 0, prev)) return true;
        return continuesStreetName(ctx, 0, start);
    }

    /** {@code Nguyễn Văn Đậu}, {@code Ngõ Dâu}: trailing {@code Đậu}/{@code Dâu} is the last syllable of the name. */
    private boolean directionalTokenBelongsToName(Context ctx, int index) {
        int prev = previousNonSeparator(ctx, index);
        if (prev < 0) return false;
        KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, prev, ctx.removed);
        if (hit != null) {
            ComponentType type = hit.rule().type();
            if (type == ComponentType.STREET || type == ComponentType.ALLEY || type == ComponentType.LANE
                    || type == ComponentType.HAMLET || type == ComponentType.RESIDENTIAL_GROUP) {
                return true;
            }
        }
        String bare = ctx.tokens.get(prev).bare();
        return !bare.isEmpty() && Character.isLetter(bare.charAt(0));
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
    // Keep the district as an administrative mention. Never strip a place just because
    // it is also a district (e.g. Mipec Long Biên).
    private boolean isReviewedProjectDistrict(Context ctx, int from, int start, int end, Classified c) {
        if (!"01".equals(ctx.selected.provinceCode()) || start - from < 2
                || c.status == MentionStatus.CONFLICT || c.status == MentionStatus.UNKNOWN) return false;
        if (c.level != AdminUnitLevel.DISTRICT && c.status != MentionStatus.MATCHES_SELECTED) return false;
        String suffix = VadsText.foldKey(joinWords(ctx, start, end));
        String prefix = " " + VadsText.foldKey(joinWords(ctx, from, start));
        return switch (suffix) {
            case "gia lam" -> prefix.endsWith(" ocean park") || prefix.endsWith(" ocean park da ton");
            case "ha dong" -> prefix.endsWith(" the pride la khe") || prefix.endsWith(" newskyline van quan")
                    || prefix.endsWith(" geleximco duong noi") || prefix.endsWith(" park city le trong tan")
                    || prefix.endsWith(" victoria van phu");
            case "nam tu liem" -> prefix.endsWith(" smart city tay mo");
            default -> false;
        };
    }

    private boolean isDistrictAfterStreetName(Context ctx, int rangeStart, int bareStart, int bareEnd, Classified c) {
        if (bareEnd - bareStart < 2) return false;
        boolean district = c.level == AdminUnitLevel.DISTRICT
                && (c.status == MentionStatus.LEGACY || c.status == MentionStatus.MATCHES_SELECTED
                || c.status == MentionStatus.CONFLICT);
        boolean selectedWard = c.level == AdminUnitLevel.WARD && c.status == MentionStatus.MATCHES_SELECTED;
        if (!district && !selectedWard) return false;
        int k = rangeStart;
        while (k < bareStart && (ctx.removed[k] || ctx.tokens.get(k).separator())) k++;
        if (k >= bareStart) return false;
        int nameWords = 0;
        boolean sawHouseNumber = false;
        while (k < bareStart) {
            if (ctx.removed[k] || ctx.tokens.get(k).separator()) return false;
            Token token = ctx.tokens.get(k);
            // SN is a house-number abbreviation, not an area code like KĐT.
            if (HOUSE_NUMBER_WORDS.contains(VadsText.foldKey(token.bare()))) {
                k++;
                continue;
            }
            if (isAreaAbbreviation(token)) return false;
            KeywordScanner.Hit hit = scanner.longestAt(ctx.tokens, k, ctx.removed);
            if (hit != null) {
                ComponentType type = hit.rule().type();
                if (type != ComponentType.HOUSE_NUMBER && type != ComponentType.ALLEY && type != ComponentType.LANE
                        && type != ComponentType.STREET) {
                    return false;
                }
                k = hit.end();
                if (k < bareStart && !ctx.removed[k] && !ctx.tokens.get(k).separator()
                        && VadsPatterns.isHouseNumberLike(ctx.tokens.get(k).bare())) {
                    sawHouseNumber = true;
                    k++;
                }
                continue;
            }
            if (VadsPatterns.isHouseNumberLike(token.bare())) {
                sawHouseNumber = true;
                k++;
                continue;
            }
            String word = token.bare();
            if (word.isEmpty() || !Character.isLetter(word.charAt(0))) return false;
            nameWords++;
            k++;
        }
        if (!(sawHouseNumber && nameWords >= 1)) return false;
        // "NGÕ 12 TẢ THANH OAI": Tả is a place prefix, not a finished street before huyện Thanh Oai.
        if (nameWords == 1) {
            int only = previousWord(ctx, bareStart);
            if (only >= rangeStart && PLACE_PREFIXES.contains(VadsText.foldKey(ctx.tokens.get(only).bare()))) {
                return false;
            }
        }
        return true;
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
            if (!prefix.abbreviated() && !exact && followsStreetLikeAdminName(ctx, i)) continue;
            int nameStart = i + prefixLen;
            List<Integer> nameWords = adminNameWordIndexes(ctx, nameStart, ctx.tokens.size());
            int available = nameWords.size();
            for (int len = Math.min(MAX_NAME_TOKENS, available); len >= 1; len--) {
                int nameEnd = nameWords.get(len - 1) + 1;
                String key = AdminNameKeys.lookupKey(joinWords(ctx, nameStart, nameEnd));
                Classified c = classifyPrefixed(ctx, prefix.level(), key);
                if (c == null || !trusted(ctx, prefix, exact, key, c, nameEnd)) continue;
                return new Found(i, nameEnd, c);
            }
            if (!prefix.abbreviated() && exact && available >= 1 && available <= MAX_UNKNOWN_NAME_TOKENS
                    && endsSegment(ctx, nameWords.get(available - 1) + 1) && !followsStreetLikeAdminName(ctx, i)) {
                return new Found(i, nameWords.get(available - 1) + 1,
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
        List<Integer> nameWords = adminNameWordIndexes(ctx, start, ctx.tokens.size());
        int available = nameWords.size();
        for (int len = Math.min(MAX_NAME_TOKENS, available); len >= 1; len--) {
            int nameEnd = nameWords.get(len - 1) + 1;
            String key = AdminNameKeys.lookupKey(joinWords(ctx, start, nameEnd));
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
        if (t.separator() || ctx.removed[i]) return false;
        for (KeywordRule rule : rules.keywords()) {
            int len = rule.tokens().size();
            int start = i - len + 1;
            if (start < 0) continue;
            if (rule.segmentStartOnly() && !(start == 0 || ctx.tokens.get(start - 1).separator()
                    || ctx.removed[start - 1])) {
                continue;
            }
            KeywordScanner.Hit hit = scanner.match(rule, ctx.tokens, start, ctx.removed);
            if (hit != null && hit.end() == i + 1) return true;
        }
        return false;
    }

    private static int lastWord(Context ctx) {
        for (int i = ctx.tokens.size() - 1; i >= 0; i--) {
            if (!ctx.tokens.get(i).separator() && !ctx.removed[i]) return i;
        }
        return -1;
    }

    private static boolean allWords(Context ctx, int start, int end) {
        for (int k = start; k < end; k++) {
            if (ctx.removed[k] || isCatalogDash(ctx, k)) continue;
            if (ctx.tokens.get(k).separator()) return false;
        }
        return true;
    }

    private static boolean endsSegment(Context ctx, int index) {
        int i = index;
        while (i < ctx.tokens.size() && (ctx.removed[i] || isCatalogDash(ctx, i))) i++;
        return i >= ctx.tokens.size() || isAdminBoundary(ctx, i);
    }

    /** {@code Văn Miếu - Quốc Tử Giám}: dash inside a catalog administrative name is not a component boundary. */
    private boolean[] catalogNameDashes(Context ctx) {
        boolean[] flags = new boolean[ctx.tokens.size()];
        for (int i = 0; i < ctx.tokens.size(); i++) {
            if (!ctx.removed[i] && isDashSep(ctx.tokens.get(i)) && dashJoinsCatalogAdminName(ctx, i)) {
                flags[i] = true;
            }
        }
        return flags;
    }

    private boolean dashJoinsCatalogAdminName(Context ctx, int dash) {
        List<Integer> left = wordsUntilBoundary(ctx, dash - 1, -1);
        List<Integer> right = wordsUntilBoundary(ctx, dash + 1, 1);
        if (left.isEmpty() || right.isEmpty()) return false;
        for (int l = 1; l <= left.size(); l++) {
            for (int r = 1; r <= right.size(); r++) {
                String key = AdminNameKeys.lookupKey(joinWordIndexes(ctx, left.subList(left.size() - l, left.size()),
                        right.subList(0, r)));
                if (!key.isEmpty() && !index.find(key).isEmpty()) return true;
            }
        }
        return false;
    }

    private static List<Integer> wordsUntilBoundary(Context ctx, int start, int step) {
        List<Integer> words = new ArrayList<>();
        for (int i = start; i >= 0 && i < ctx.tokens.size(); i += step) {
            if (ctx.removed[i] || isCatalogDash(ctx, i)) continue;
            if (isAdminBoundary(ctx, i) || ctx.tokens.get(i).separator()) break;
            words.add(i);
        }
        if (step < 0) java.util.Collections.reverse(words);
        return words;
    }

    private static List<Integer> adminNameWordIndexes(Context ctx, int start, int end) {
        List<Integer> words = new ArrayList<>();
        for (int i = start; i < end && i < ctx.tokens.size(); i++) {
            if (ctx.removed[i] || isCatalogDash(ctx, i)) continue;
            if (isAdminBoundary(ctx, i) || ctx.tokens.get(i).separator()) break;
            words.add(i);
        }
        return words;
    }

    /** Words immediately before {@code end}, stopping at comma / hard separator. */
    private static List<Integer> trailingAdminWordIndexes(Context ctx, int rangeStart, int end) {
        List<Integer> words = new ArrayList<>();
        for (int i = end - 1; i >= rangeStart; i--) {
            if (ctx.removed[i] || isCatalogDash(ctx, i)) continue;
            if (isAdminBoundary(ctx, i) || ctx.tokens.get(i).separator()) break;
            words.add(i);
        }
        java.util.Collections.reverse(words);
        return words;
    }

    private static boolean rangeContainsCatalogDash(Context ctx, int start, int end) {
        for (int i = start; i < end; i++) {
            if (isCatalogDash(ctx, i)) return true;
        }
        return false;
    }

    private static int previousWord(Context ctx, int start) {
        for (int i = start - 1; i >= 0; i--) {
            if (ctx.removed[i] || isCatalogDash(ctx, i)) continue;
            return i;
        }
        return start - 1;
    }

    /** Previous content token, skipping commas so canonical {@code Ngõ 75, Vĩnh Phúc} still sees {@code 75}. */
    private static int previousNonSeparator(Context ctx, int start) {
        for (int i = start - 1; i >= 0; i--) {
            if (ctx.removed[i] || isCatalogDash(ctx, i) || ctx.tokens.get(i).separator()) continue;
            return i;
        }
        return -1;
    }

    private static boolean isCatalogDash(Context ctx, int i) {
        return ctx.catalogDash != null && i >= 0 && i < ctx.catalogDash.length && ctx.catalogDash[i];
    }

    private static boolean isAdminBoundary(Context ctx, int i) {
        if (i < 0 || i >= ctx.tokens.size()) return true;
        Token token = ctx.tokens.get(i);
        return token.separator() && !isCatalogDash(ctx, i);
    }

    private static String joinWords(Context ctx, int start, int end) {
        StringBuilder sb = new StringBuilder();
        for (int k = start; k < end; k++) {
            if (ctx.tokens.get(k).separator()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(ctx.tokens.get(k).bare());
        }
        return sb.toString();
    }

    private static String joinWordIndexes(Context ctx, List<Integer> left, List<Integer> right) {
        StringBuilder sb = new StringBuilder();
        for (int idx : left) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(ctx.tokens.get(idx).bare());
        }
        for (int idx : right) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(ctx.tokens.get(idx).bare());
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
        boolean[] catalogDash;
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
