package vn.pmtn.vnadmin.normalization.parse;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import vn.pmtn.vnadmin.normalization.ComponentSource;
import vn.pmtn.vnadmin.normalization.ComponentValueGate;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.SideContent;
import vn.pmtn.vnadmin.normalization.DuplicateComponentResolver;
import vn.pmtn.vnadmin.normalization.SideContentKind;
import vn.pmtn.vnadmin.normalization.UnresolvedComponent;
import vn.pmtn.vnadmin.normalization.VadsWarning;
import vn.pmtn.vnadmin.normalization.WarningCode;
import vn.pmtn.vnadmin.normalization.rules.AbbreviationRule;
import vn.pmtn.vnadmin.normalization.rules.AbbreviationSense;
import vn.pmtn.vnadmin.normalization.rules.ComponentRule;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.StreetLabelRule;
import vn.pmtn.vnadmin.normalization.rules.ValueKind;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.PreprocessedText;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Turns segments into typed components. Abbreviations are expanded only when their context selects a single sense;
 * unlabeled spans are typed by position (after a house number → street, after an apartment → building) with an
 * explicit "unverified" warning, and anything else is kept verbatim as unresolved.
 */
public class VadsComponentRecognizer {

    public static final String FIELD = "detailAddress";
    private static final Pattern NUMBER_SUFFIX = Pattern.compile("(?i)^(\\d+)(bis|ter)$");
    private static final Pattern LATIN_LETTERS = Pattern.compile("^[A-Za-z]+$");
    private static final Pattern LATIN_VOWEL = Pattern.compile("(?i)[aeiou]");
    private static final Pattern HOUSE_WITH_LOT_CODE =
            Pattern.compile("^(\\d+[A-Z]?)((BT|LK)\\d+[A-Z]?(?:[-.]\\d+[A-Z]?)?)$");
    private static final Pattern APARTMENT_CODE = Pattern.compile("^[A-Z]{1,2}\\d{3,4}[A-Z]?$");
    /** {@code B6-04}, {@code A20.05}: floor/unit codes that look like tower codes until a named tower follows. */
    private static final Pattern APARTMENT_UNIT_CODE = Pattern.compile("^[A-Z]{1,2}\\d{1,2}[-./]\\d{1,2}[A-Z]?$");
    private static final Pattern APARTMENT_NUMBER = Pattern.compile("^\\d{3,4}[A-Z]?$");
    /** Tower codes like {@code CT1}/{@code HH12} that may still accept a trailing letter cluster ({@code CT1 A}). */
    private static final Pattern BUILDING_CODE_NEEDS_LETTER_TAIL =
            Pattern.compile("^[A-Z]{1,3}\\d+$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SINGLE_LATIN_LETTER = Pattern.compile("^[A-Za-z]$");
    /** Folded keyword texts that mark a medical / clinical address (P-code → Phòng, not Căn hộ). */
    private static final Set<String> MEDICAL_KEYWORD_FOLDS = Stream.of(
                    "benh vien da khoa", "benh vien", "phong kham da khoa", "phong kham",
                    "trung tam y te", "tram y te", "nha khoa", "khoa", "nha thuoc", "bac si", "vinmec")
            .map(VadsText::foldKey)
            .collect(Collectors.toUnmodifiableSet());
    /** Medical organization abbreviations (same cue as medical keywords). */
    private static final Set<String> MEDICAL_ABBR_FOLDS = Stream.of("bv", "bvđk", "pk", "pkđk", "ttyt", "bs")
            .map(VadsText::foldKey)
            .collect(Collectors.toUnmodifiableSet());

    private final VadsRules rules;
    private final KeywordScanner scanner;

    public VadsComponentRecognizer(VadsRules rules, KeywordScanner scanner) {
        this.rules = rules;
        this.scanner = scanner;
    }

    public RecognitionResult recognize(PreprocessedText text, List<Token> tokens, List<Segment> segments,
                                       String provinceCode) {
        return recognize(text, tokens, segments, provinceCode, null);
    }

    public RecognitionResult recognize(PreprocessedText text, List<Token> tokens, List<Segment> segments,
                                       String provinceCode, String wardCode) {
        Run run = new Run(text, tokens, !VadsText.hasLowercase(text.text()) && VadsText.hasUppercase(text.text()),
                provinceCode, wardCode);
        boolean medicalContext = hasMedicalFacilityCue(segments);

        Object[] items = new Object[segments.size()];
        for (int s = 0; s < segments.size(); s++) {
            Segment segment = segments.get(s);
            if (segment.isFree()) continue;
            if (segment.anchor().keyword() != null) {
                items[s] = fromKeyword(run, segment);
            } else {
                items[s] = fromAbbreviation(run, segment, false, medicalContext);
            }
        }
        boolean buildingContext = false;
        for (Object item : items) {
            if (item instanceof RecognizedComponent c && c.type().isBuildingContext()) buildingContext = true;
        }

        List<RecognizedComponent> components = new ArrayList<>();
        List<UnresolvedComponent> unresolved = new ArrayList<>();
        RecognizedComponent previousComponent = null;
        ComponentType lastRecognized = null;
        for (int s = 0; s < segments.size(); s++) {
            Segment segment = segments.get(s);
            List<Object> produced = new ArrayList<>();
            if (segment.isFree()) {
                produced.addAll(fromFreeSpan(run, segment, previousComponent, components));
            } else if (items[s] != null) {
                produced.add(items[s]);
            } else {
                Object resolved = fromAbbreviation(run, segment, buildingContext, medicalContext);
                if (resolved == null) {
                    resolved = phoStreetFromPAbbreviation(run, segment, previousComponent, medicalContext);
                }
                produced.add(resolved != null ? resolved : ambiguousAbbreviation(run, segment));
            }
            for (Object item : produced) {
                if (item instanceof HouseNumberDescriptor descriptor) {
                    if (!components.isEmpty() && components.get(components.size() - 1).type() == ComponentType.HOUSE_NUMBER) {
                        components.set(components.size() - 1,
                                extendHouseNumber(run, components.get(components.size() - 1), descriptor));
                        previousComponent = components.get(components.size() - 1);
                        lastRecognized = ComponentType.HOUSE_NUMBER;
                        continue;
                    }
                    item = unresolved(run, descriptor.start(), descriptor.end(), WarningCode.COMPONENT_TYPE_UNRESOLVED,
                            List.of(ComponentType.HOUSE_NUMBER, ComponentType.TOWNHOUSE));
                }
                if (item instanceof RecognizedComponent c) {
                    components.add(c);
                    previousComponent = c;
                    lastRecognized = c.type();
                } else {
                    UnresolvedComponent u = (UnresolvedComponent) item;
                    unresolved.add(new UnresolvedComponent(u.text(), u.rawStart(), u.rawEnd(), u.reason(),
                            u.candidateTypes(), lastRecognized, u.inputIndex()));
                    previousComponent = null;
                }
            }
        }
        promoteSubdivisionBeforeHouseAndBrand(run, components, unresolved);
        promoteParkBeforeUnitAndBrand(run, components, unresolved);
        splitHouseNumberLotCode(run, components);
        reclassifyUnitCodeBesideNamedTower(components);
        reclassifyHouseNumberBeforeTowerCode(components);
        mergeBuildingCodeLetterTail(run, components, unresolved);
        mergeDashSeparatedStreetNames(run, components);
        List<SideContent> notes = refineBuildingBoundaries(run, components, unresolved);
        resolveNumericBuildings(run, components);
        // Promotions may resolve spans that initially emitted COMPONENT_TYPE_UNRESOLVED — drop stale warnings.
        scrubStaleUnresolvedTypeWarnings(run, unresolved);
        return new RecognitionResult(List.copyOf(components), List.copyOf(unresolved), List.copyOf(run.warnings),
                List.copyOf(notes));
    }

    private void resolveNumericBuildings(Run run, List<RecognizedComponent> components) {
        if (hasType(components, ComponentType.HOUSE_NUMBER)) return;
        boolean hasStreet = hasType(components, ComponentType.STREET);
        for (int i = 0; i < components.size(); i++) {
            var c = components.get(i);
            if (c.type() != ComponentType.BUILDING && c.type() != ComponentType.TOWER
                    && c.type() != ComponentType.URBAN_AREA) continue;
            if ("building_access".equals(DuplicateComponentResolver.semanticRole(c))) continue;
            int start = c.inputIndex();
            int number = start;
            while (number < run.tokens.size()
                    && run.text.rawStart(run.tokens.get(number).start()) < c.rawEnd() - c.rawValue().length()) number++;
            if (number >= run.tokens.size()) continue;
            boolean explicit = run.tokens.get(number).bare().equalsIgnoreCase("số");
            if (explicit) number++;
            if (!explicit && c.type() == ComponentType.URBAN_AREA) continue;
            if (number >= run.tokens.size()) continue;
            // A trailing letter may be a tower code (34T), unless explicitly marked "Số".
            String token = run.tokens.get(number).text();
            if (!token.matches(explicit ? "[1-9][0-9]{0,3}[a-zA-Z]?" : "[1-9][0-9]{0,3}")) continue;
            int end = number + 1;
            while (end < run.tokens.size() && run.text.rawEnd(run.tokens.get(end).end()) <= c.rawEnd()) end++;
            if (run.text.rawEnd(run.tokens.get(number).end()) > c.rawEnd()) continue;
            if (end > number + 1) {
                if (hasStreet || run.tokens.subList(number, end).stream().anyMatch(Token::separator)) continue;
                String name = formatName(run, number + 1, end, false);
                if (!BuildingBoundary.numberedStreet(run.provinceCode, name)) continue;
                var street = inferredStreet(run, name);
                components.add(i + 1, component(run, ComponentType.STREET, street.label(), street.value(),
                        number + 1, end, ComponentSource.CONTEXT_INFERENCE));
                run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, name));
            } else {
                if (i + 1 >= components.size()) continue;
                var next = components.get(i + 1);
                if (next.inputIndex() != end || !BuildingBoundary.numberedStreet(run.provinceCode, next.value())) continue;
                if (next.type() == ComponentType.URBAN_AREA && !hasStreet
                        && next.source() == ComponentSource.CONTEXT_INFERENCE && "".equals(next.label())) {
                    int streetEnd = end;
                    while (streetEnd < run.tokens.size() && run.text.rawEnd(run.tokens.get(streetEnd).end()) <= next.rawEnd()) streetEnd++;
                    if (streetEnd == end) continue;
                    var street = inferredStreet(run, next.value());
                    components.set(i + 1, component(run, ComponentType.STREET, street.label(), street.value(),
                            end, streetEnd, ComponentSource.CONTEXT_INFERENCE));
                    run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, next.raw()));
                } else if (next.type() != ComponentType.STREET) continue;
            }
            components.set(i, component(run, ComponentType.HOUSE_NUMBER, rules.component(ComponentType.HOUSE_NUMBER).label(),
                    formatHouseNumberValue(run, number, number + 1), explicit ? number - 1 : number,
                    number, number + 1, ComponentSource.PATTERN));
            return;
        }
    }

    private List<SideContent> refineBuildingBoundaries(Run run, List<RecognizedComponent> components,
                                                       List<UnresolvedComponent> unresolved) {
        List<SideContent> notes = new ArrayList<>();
        boolean hasAddress = hasType(components, ComponentType.HOUSE_NUMBER) || hasType(components, ComponentType.STREET);
        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent c = components.get(i);
            boolean project = c.type() == ComponentType.URBAN_AREA;
            if (!project && c.type() != ComponentType.BUILDING && c.type() != ComponentType.TOWER) continue;
            int start = c.inputIndex();
            int end = start;
            while (end < run.tokens.size() && run.text.rawEnd(run.tokens.get(end).end()) <= c.rawEnd()) end++;
            int value = start;
            while (value < end && run.text.rawStart(run.tokens.get(value).start()) < c.rawEnd() - c.rawValue().length()) {
                value++;
            }
            if (value >= end || run.tokens.subList(value, end).stream().anyMatch(Token::separator)) continue;
            if (project && c.source() == ComponentSource.CONTEXT_INFERENCE && "".equals(c.label())
                    && !hasType(components, ComponentType.STREET)
                    && BuildingBoundary.isStreet(run.provinceCode, c.value())
                    && BuildingBoundary.hasCompleteDestination(components, start)) {
                StreetParts street = inferredStreet(run, c.value());
                components.set(i, component(run, ComponentType.STREET, street.label(), street.value(),
                        start, end, ComponentSource.CONTEXT_INFERENCE));
                run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, c.raw()));
                hasAddress = true;
                continue;
            }
            int note = BuildingBoundary.noteIndex(run.tokens, value, end);
            boolean reference = BuildingBoundary.precededByRelation(run.tokens, start);
            if (note == value || reference) {
                if (note == value && BuildingBoundary.operational(run.tokens, note, end)
                        && BuildingBoundary.hasCompleteDestination(components, start)) {
                    notes.add(new SideContent(SideContentKind.OPERATIONAL_NOTE, c.raw(), c.rawStart(), c.rawEnd()));
                    components.remove(i--);
                    continue;
                }
                // A reference point is not the destination. Retain the original span for review.
                int referenceStart = c.rawStart();
                if (reference && i > 0 && hasType(components, ComponentType.HOUSE_NUMBER)) {
                    var previous = components.get(i - 1);
                    if (previous.type() == ComponentType.STREET) {
                        var street = trimStreetRelation(run, previous, start);
                        if (street != previous) {
                            components.set(i - 1, street);
                            referenceStart = street.rawEnd();
                        }
                    }
                }
                components.remove(i);
                if (BuildingBoundary.hasCompleteDestination(components, start)) {
                    notes.add(new SideContent(SideContentKind.LANDMARK_RELATION,
                            run.text.raw().substring(referenceStart, c.rawEnd()), referenceStart, c.rawEnd()));
                    i--;
                    continue;
                }
                unresolved.add(new UnresolvedComponent(c.raw(), c.rawStart(), c.rawEnd(),
                        WarningCode.COMPONENT_TYPE_UNRESOLVED, List.of(ComponentType.LANDMARK),
                        i == 0 ? null : components.get(i - 1).type(), start));
                run.warnings.add(VadsWarning.of(WarningCode.COMPONENT_TYPE_UNRESOLVED, FIELD, c.raw()));
                i--;
                continue;
            }
            int limit = note < 0 ? end : note;
            var reviewed = hasAddress ? null : BuildingBoundary.reviewed(run.wardCode, run.tokens, value, limit);
            int house = hasAddress ? -1 : BuildingBoundary.houseIndex(run.tokens, value, limit,
                    run.provinceCode, run.wardCode, !"building_access".equals(DuplicateComponentResolver.semanticRole(c)));
            boolean codeBeforeBrand = !project && c.type() == ComponentType.BUILDING
                    && !hasType(components, ComponentType.URBAN_AREA)
                    && VadsPatterns.isBuildingCodeLike(run.tokens.get(value).bare())
                    && urbanBrandStart(run.tokens, value, limit) == value + 1
                    && !"building_access".equals(DuplicateComponentResolver.semanticRole(c))
                    && !"apartment_complex".equals(DuplicateComponentResolver.semanticRole(c));
            if (reviewed == null && house < 0 && note < 0 && !codeBeforeBrand) continue;
            int nameEnd = reviewed != null ? value + reviewed.nameTokens() : (house >= 0 ? house : limit);
            if (reviewed != null) house = reviewed.numbered() ? nameEnd : -1;
            boolean splitAddress = reviewed != null || house >= 0;
            String name = formatName(run, value, nameEnd, false).replaceFirst("[.\\s–—-]+$", "");
            if (name.isEmpty()) continue;
            int brand = urbanBrandStart(run.tokens, value, nameEnd);
            boolean separateBrand = brand == value + 1 && VadsPatterns.isBuildingCodeLike(run.tokens.get(value).bare())
                    && !hasType(components, ComponentType.URBAN_AREA);
            if (separateBrand) name = formatName(run, value, brand, false);
            var building = component(run, c.type(), c.label(), name, start, value,
                    separateBrand ? brand : nameEnd, c.source());
            if (splitAddress && ComponentValueGate.inspect(building, rules).isPresent()) continue;
            components.set(i, building);
            if (separateBrand) {
                components.add(++i, component(run, ComponentType.URBAN_AREA, "",
                        formatUrbanBrandName(run, brand, nameEnd), brand, nameEnd, ComponentSource.CONTEXT_INFERENCE));
            }
            if (note > value) {
                int offset = run.text.rawStart(run.tokens.get(note).start());
                SideContentKind kind = BuildingBoundary.operational(run.tokens, note, end)
                        ? SideContentKind.OPERATIONAL_NOTE : SideContentKind.LANDMARK_RELATION;
                notes.add(new SideContent(kind, run.text.raw().substring(offset, c.rawEnd()), offset, c.rawEnd()));
                end = note;
            }
            if (!splitAddress) continue;
            int streetStart = nameEnd;
            if (house >= 0) {
                streetStart = house + 1;
                components.add(++i, component(run, ComponentType.HOUSE_NUMBER,
                        rules.component(ComponentType.HOUSE_NUMBER).label(), formatHouseNumberValue(run, house, streetStart),
                        house, streetStart, ComponentSource.PATTERN));
            }
            StreetParts street = inferredStreet(run, formatName(run, streetStart, end, false).replaceFirst("[–—-]+$", ""));
            components.add(++i, component(run, ComponentType.STREET, street.label(), street.value(),
                    streetStart, end, ComponentSource.CONTEXT_INFERENCE));
            run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, slice(run, streetStart, end)));
            hasAddress = true;
        }
        return notes;
    }

    private RecognizedComponent trimStreetRelation(Run run, RecognizedComponent street, int start) {
        if (street.rawEnd() != run.text.rawEnd(run.tokens.get(start - 1).end())) return street;
        int cue = start - (run.tokens.get(start - 1).bare().matches("(?iu)diện|sau") ? 2 : 1);
        int value = street.inputIndex();
        int valueOffset = street.rawEnd() - street.rawValue().length();
        while (value < cue && run.text.rawStart(run.tokens.get(value).start()) < valueOffset) value++;
        if (value >= cue) return street;
        String name = formatName(run, value, cue, false);
        if (!VadsText.foldKey(street.value()).equals(VadsText.foldKey(name + " " + slice(run, cue, start)))) return street;
        return component(run, ComponentType.STREET, street.label(), name, street.inputIndex(), value, cue,
                street.source());
    }

    /**
     * After post-passes promote unresolved spans to typed components, remove matching
     * {@link WarningCode#COMPONENT_TYPE_UNRESOLVED} warnings so StatusEvaluator does not block NORMALIZED.
     */
    private static void scrubStaleUnresolvedTypeWarnings(Run run, List<UnresolvedComponent> unresolved) {
        Set<String> stillUnresolved = new HashSet<>();
        for (UnresolvedComponent u : unresolved) {
            if (u.text() != null) stillUnresolved.add(VadsText.foldKey(u.text()));
        }
        run.warnings.removeIf(w -> w.code() == WarningCode.COMPONENT_TYPE_UNRESOLVED
                && w.text() != null
                && !stillUnresolved.contains(VadsText.foldKey(w.text())));
    }

    private RecognizedComponent fromKeyword(Run run, Segment segment) {
        KeywordRule keyword = segment.anchor().keyword();
        ComponentRule component = rules.component(keyword.type());
        String label;
        if (keyword.preserveKeywordText()) {
            // Explicit label on a typo/alias keyword (e.g. "trường mần non" → "Trường mầm non") wins.
            boolean explicitCorrection = keyword.label() != null && !keyword.label().isBlank()
                    && !keyword.label().equalsIgnoreCase(keyword.text());
            label = explicitCorrection
                    ? keyword.label()
                    : typedLabel(run.tokens, segment.anchor().start(), segment.anchor().end());
            String canonical = keyword.label() != null && !keyword.label().isBlank()
                    ? keyword.label()
                    : VadsText.capitalize(keyword.text());
            label = VadsText.canonicalizeTonePlacement(label, canonical);
        } else {
            label = keyword.label();
        }
        String value;
        if (keyword.type() == ComponentType.HOUSE_NUMBER) {
            value = formatHouseNumberValue(run, segment.valueStart(), segment.valueEnd());
        } else {
            boolean code = keyword.valueKind() == ValueKind.CODE
                    || (keyword.valueKind() == ValueKind.SHORT_CODE && segment.valueEnd() - segment.valueStart() == 1
                    && VadsPatterns.isShortCode(run.tokens.get(segment.valueStart()).bare()))
                    || (keyword.valueKind() == ValueKind.NUMBER_OR_NAME && segment.valueEnd() - segment.valueStart() == 1
                    && VadsText.startsWithDigit(run.tokens.get(segment.valueStart()).bare()));
            // "Căn hộ số S2403": value span may be [SỐ, S2403] — use the last code-like token.
            if (code && segment.valueEnd() - segment.valueStart() > 1) {
                int codeIdx = segment.valueEnd() - 1;
                value = formatCode(run.tokens.get(codeIdx).bare());
            } else {
                value = code
                        ? formatCode(run.tokens.get(segment.valueStart()).bare())
                        : formatName(run, segment.valueStart(), segment.valueEnd(), component.preserveValueCase());
            }
        }
        if (keyword.type() == ComponentType.STREET) {
            StreetParts street = resolveStreet(run, label, value);
            label = street.label();
            value = street.value();
        }
        return component(run, keyword.type(), label, value, segment.start(), segment.valueStart(), segment.end(),
                ComponentSource.KEYWORD);
    }

    /** {@code null} when no sense applies in the given context. */
    private RecognizedComponent fromAbbreviation(Run run, Segment segment, boolean buildingContext,
                                                 boolean medicalContext) {
        AnchorMatch anchor = segment.anchor();
        AbbreviationRule rule = anchor.abbreviation();
        String value = anchor.glued() ? null : run.tokens.get(segment.valueStart()).bare();
        for (AbbreviationSense sense : rule.senses()) {
            if (!applies(sense, anchor, value, buildingContext, medicalContext)) continue;
            String formatted;
            if (anchor.glued()) {
                String glued = anchor.gluedValue();
                formatted = formatCode(sense.keepPrefix() ? glued : glued.substring(rule.form().fold().length()));
            } else if (sense.type() == ComponentType.HOUSE_NUMBER) {
                formatted = formatHouseNumberValue(run, segment.valueStart(), segment.valueEnd());
            } else if (segment.valueEnd() - segment.valueStart() == 1 && VadsText.containsDigit(value)) {
                formatted = formatCode(value);
            } else {
                formatted = formatName(run, segment.valueStart(), segment.valueEnd(),
                        rules.component(sense.type()).preserveValueCase());
            }
            String label = sense.label();
            if (sense.type() == ComponentType.STREET) {
                StreetParts street = resolveStreet(run, label, formatted);
                label = street.label();
                formatted = street.value();
            }
            int valueStart = anchor.glued() ? segment.start() : segment.valueStart();
            return component(run, sense.type(), label, formatted, segment.start(), valueStart, segment.end(),
                    ComponentSource.ABBREVIATION);
        }
        return null;
    }

    private static boolean applies(AbbreviationSense sense, AnchorMatch anchor, String value, boolean buildingContext,
                                   boolean medicalContext) {
        return switch (sense.when()) {
            case ANY -> true;
            case GLUED_CODE -> anchor.glued();
            case SEPARATED_CODE -> !anchor.glued() && VadsPatterns.isCodeLike(value) && VadsText.containsDigit(value);
            case NUMERIC_VALUE -> !anchor.glued() && VadsText.startsWithDigit(value);
            case NAME_VALUE -> !anchor.glued() && !value.isEmpty() && Character.isLetter(value.charAt(0));
            case BUILDING_CONTEXT_NUMERIC -> !anchor.glued() && VadsText.startsWithDigit(value) && buildingContext;
            case MEDICAL_CONTEXT_CODE -> medicalContext && isCodeAbbreviation(anchor, value);
        };
    }

    private static boolean isCodeAbbreviation(AnchorMatch anchor, String value) {
        if (anchor.glued()) return true;
        return VadsPatterns.isCodeLike(value) && VadsText.containsDigit(value);
    }

    /**
     * True when another segment is a medical facility keyword/abbr — used so glued {@code P308}
     * becomes Phòng inside hospitals/clinics, not Căn hộ.
     */
    private static boolean hasMedicalFacilityCue(List<Segment> segments) {
        for (Segment segment : segments) {
            if (segment.isFree()) continue;
            AnchorMatch anchor = segment.anchor();
            if (anchor.keyword() != null
                    && MEDICAL_KEYWORD_FOLDS.contains(VadsText.foldKey(anchor.keyword().text()))) {
                return true;
            }
            if (anchor.abbreviation() != null
                    && MEDICAL_ABBR_FOLDS.contains(VadsText.foldKey(anchor.abbreviation().abbr()))) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code 53 P. TRIỀU KHÚC}: dotted {@code P.} plus a letter name after a house number is Phố, not Phòng/Phường.
     * {@code P.302} stays a room because the value is numeric.
     */
    private RecognizedComponent phoStreetFromPAbbreviation(Run run, Segment segment, RecognizedComponent previous,
                                                           boolean medicalContext) {
        if (medicalContext || segment.anchor() == null || segment.anchor().abbreviation() == null) return null;
        if (!"p".equals(segment.anchor().abbreviation().form().fold()) || segment.anchor().glued()) return null;
        if (!run.tokens.get(segment.start()).dotted()) return null;
        if (segment.valueEnd() <= segment.valueStart()) return null;
        String first = run.tokens.get(segment.valueStart()).bare();
        if (first.isEmpty() || !Character.isLetter(first.charAt(0))) return null;
        for (int i = segment.valueStart(); i < segment.valueEnd(); i++) {
            if (VadsText.containsDigit(run.tokens.get(i).bare())) return null;
        }
        ComponentType prev = previous == null ? null : previous.type();
        if (prev != ComponentType.HOUSE_NUMBER && prev != ComponentType.STREET
                && (prev == null || !prev.opensStreetContext())) {
            return null;
        }
        String formatted = formatName(run, segment.valueStart(), segment.valueEnd(),
                rules.component(ComponentType.STREET).preserveValueCase());
        StreetParts street = resolveStreet(run, "Phố", formatted);
        return component(run, ComponentType.STREET, street.label(), street.value(), segment.start(),
                segment.valueStart(), segment.end(), ComponentSource.ABBREVIATION);
    }

    private static boolean dashBefore(Run run, int spanStart) {
        for (int i = spanStart - 1; i >= 0; i--) {
            Token token = run.tokens.get(i);
            if (!token.separator()) return false;
            String text = token.text();
            if ("-".equals(text) || "_".equals(text) || "–".equals(text) || "—".equals(text)) return true;
            if (",".equals(text) || ";".equals(text) || "|".equals(text)) return false;
        }
        return false;
    }

    private UnresolvedComponent ambiguousAbbreviation(Run run, Segment segment) {
        AbbreviationRule rule = segment.anchor().abbreviation();
        Set<ComponentType> candidates = new LinkedHashSet<>();
        for (AbbreviationSense sense : rule.senses()) candidates.add(sense.type());
        String text = slice(run, segment.start(), segment.end());
        run.warnings.add(VadsWarning.of(WarningCode.ABBREVIATION_AMBIGUOUS, FIELD, text,
                "'" + segment.anchor().abbreviation().abbr() + "' có thể là: " + String.join(", ", rule.ambiguousWith())
                        + "."));
        return unresolved(run, segment.start(), segment.end(), WarningCode.ABBREVIATION_AMBIGUOUS,
                List.copyOf(candidates));
    }

    private List<Object> fromFreeSpan(Run run, Segment segment, RecognizedComponent previousComponent,
                                      List<RecognizedComponent> alreadyRecognized) {
        List<Object> out = new ArrayList<>();
        int a = segment.valueStart();
        int b = segment.valueEnd();
        // Address prepositions ("TẠI", "GẦN", "near") are never component values: trim them off both ends.
        while (a < b) {
            int len = stopWordLength(run.tokens, a, b, false);
            if (len == 0) break;
            a += len;
        }
        while (a < b) {
            int len = stopWordLength(run.tokens, a, b, true);
            if (len == 0) break;
            b -= len;
        }
        if (a >= b) return out;
        ComponentType context = previousComponent == null ? null : previousComponent.type();

        // "L4 CIPUTRA", "HH1A LINH ĐÀM", "K6 VIỆT HƯNG", "B01 SPLENDORA" (+ after UNIT/FLOOR/VILLA).
        // "Căn hộ số S2403" → UNIT code, not tower (plan v1.1 RF-009).
        if ((context == null || context.allowsTowerCodeSplit())
                && VadsPatterns.isBuildingCodeLike(run.tokens.get(a).bare())) {
            if (hasUnitKeywordCue(run, a)) {
                out.add(component(run, ComponentType.UNIT, rules.component(ComponentType.UNIT).label(),
                        formatCode(run.tokens.get(a).bare()), a, a + 1, ComponentSource.PATTERN));
                return out;
            }
            out.add(component(run, ComponentType.BUILDING, rules.component(ComponentType.BUILDING).label(),
                    formatCode(run.tokens.get(a).bare()), a, a + 1, ComponentSource.PATTERN));
            a++;
            if (a < b) {
                out.add(component(run, ComponentType.URBAN_AREA, "", formatName(run, a, b, false), a, b,
                        ComponentSource.CONTEXT_INFERENCE));
            }
            return out;
        }

        // "PARK 10 TIME CITY", "PARK 3 3401 TIME CITY", "PARK5 TIME CITY".
        if (context == null || context == ComponentType.UNIT || context == ComponentType.ROOM
                || context == ComponentType.FLOOR) {
            List<Object> park = parkTowerUrbanBrand(run, a, b);
            if (park != null) return park;
        }

        // "ANH ĐÀO 9-03 VINHOMES" / "HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE".
        if (context == null) {
            List<Object> subdivisionUnit = subdivisionUnitUrbanBrand(run, a, b);
            if (subdivisionUnit != null) return subdivisionUnit;
        }

        // Leading urban brand: "VINHOMES GARDENIA", "VINHOMES 54A NGUYỄN CHÍ THANH",
        // or after số nhà: "SN 22 VINHOME RIVERSIDE".
        if (allowsLeadingUrbanBrand(context)) {
            int brandEnd = urbanBrandEnd(run.tokens, a, b);
            if (brandEnd > a) {
                out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, a, brandEnd), a, brandEnd,
                        ComponentSource.CONTEXT_INFERENCE));
                a = brandEnd;
                if (a == b) return out;
                context = ComponentType.URBAN_AREA;
            }
        }

        if (a < b && VadsPatterns.isHouseNumberLike(run.tokens.get(a).bare())) {
            int numberEnd = a + 1;
            int withDescriptor = HouseNumberDescriptors.end(rules, scanner, run.tokens, numberEnd, b, null);
            if (withDescriptor > numberEnd) numberEnd = withDescriptor;
            numberEnd = Math.min(numberEnd, b);
            out.add(component(run, ComponentType.HOUSE_NUMBER, rules.component(ComponentType.HOUSE_NUMBER).label(),
                    formatHouseNumberValue(run, a, numberEnd), a, a, numberEnd, ComponentSource.PATTERN));
            context = ComponentType.HOUSE_NUMBER;
            a = numberEnd;
            // Brand may follow the house number in the same free span.
            if (a < b) {
                int brandEnd = urbanBrandEnd(run.tokens, a, b);
                if (brandEnd > a) {
                    out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, a, brandEnd), a,
                            brandEnd, ComponentSource.CONTEXT_INFERENCE));
                    a = brandEnd;
                    if (a == b) return out;
                    context = ComponentType.URBAN_AREA;
                }
            }
        }
        if (a >= b) return out;

        // "T9 TIME CITY - LẤY MẪU Ở SẢNH": operational notes are not streets or place names.
        if (ComponentValueGate.looksLikeOperationalNote(slice(run, a, b))) {
            String text = slice(run, a, b);
            run.warnings.add(VadsWarning.nonAddress(FIELD, text,
                    "Chỉ dẫn / từ định hướng không thuộc cấu trúc địa chỉ."));
            out.add(unresolved(run, a, b, WarningCode.COMPONENT_TYPE_UNRESOLVED,
                    List.of(ComponentType.LANDMARK, ComponentType.ORGANIZATION)));
            return out;
        }

        // "…, LIỀN KỀ, ngách…" after an already recognized house number → append to that number.
        if (context == ComponentType.HOUSE_NUMBER
                && HouseNumberDescriptors.covers(rules, scanner, run.tokens, a, b, null)) {
            out.add(new HouseNumberDescriptor(formatName(run, a, b, false), a, b));
            return out;
        }

        // Trailing brand after unit/room/…: "PARK 11 TIME CITY", "P0606 TIME CITY" already leading-matched.
        if (a < b && allowsTrailingUrbanBrand(context)) {
            int brandStart = urbanBrandStart(run.tokens, a, b);
            if (brandStart > a) {
                if (hasInnerNumberBoundary(run.tokens, a, brandStart)) {
                    out.add(boundaryAmbiguous(run, a, brandStart));
                } else {
                    run.warnings.add(VadsWarning.of(WarningCode.BUILDING_UNVERIFIED, FIELD, slice(run, a, brandStart)));
                    out.add(component(run, ComponentType.BUILDING, rules.component(ComponentType.BUILDING).label(),
                            formatName(run, a, brandStart, false), a, brandStart, ComponentSource.CONTEXT_INFERENCE));
                }
                out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, brandStart, b),
                        brandStart, b, ComponentSource.CONTEXT_INFERENCE));
                return out;
            }
        }

        // After KĐT brand, remaining name is street (e.g. Vinhomes + 54A Nguyễn Chí Thanh already split above).
        if (context == ComponentType.URBAN_AREA && a < b
                && !VadsPatterns.isHouseNumberLike(run.tokens.get(a).bare())
                && !VadsPatterns.isBuildingCodeLike(run.tokens.get(a).bare())) {
            String text = slice(run, a, b);
            run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, text));
            StreetParts street = inferredStreet(run, formatName(run, a, b, false));
            out.add(component(run, ComponentType.STREET, street.label(), street.value(), a, b,
                    ComponentSource.CONTEXT_INFERENCE));
            return out;
        }

        KeywordRule suffix = suffixKeyword(run.tokens, b - 1);
        if (suffix != null && b - 1 > a) {
            out.add(component(run, suffix.type(), "", formatName(run, a, b, false), a, b, ComponentSource.KEYWORD));
        } else if (context == ComponentType.HAMLET || context == ComponentType.RESIDENTIAL_GROUP) {
            // "THÔN 7 NGỌC ĐƯỜNG" / "TỔ 3 ĐA SỸ": the following place name is a valid hamlet value.
            out.add(component(run, ComponentType.HAMLET, "", formatName(run, a, b, false), a, b,
                    ComponentSource.CONTEXT_INFERENCE));
        } else if (context == ComponentType.STREET && dashBefore(run, a)) {
            // "LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO": the name after a spaced dash is the second street.
            String text = slice(run, a, b);
            run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, text));
            StreetParts street = inferredStreet(run, formatName(run, a, b, false));
            out.add(component(run, ComponentType.STREET, street.label(), street.value(), a, b,
                    ComponentSource.CONTEXT_INFERENCE));
        } else if (context != null && context.opensStreetContext()) {
            // Prefer known KĐT brand over guessing a street ("…, VINHOME RIVERSIDE").
            int brandEnd = urbanBrandEnd(run.tokens, a, b);
            if (brandEnd > a) {
                out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, a, brandEnd), a, brandEnd,
                        ComponentSource.CONTEXT_INFERENCE));
                if (brandEnd < b) {
                    String text = slice(run, brandEnd, b);
                    run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, text));
                    StreetParts street = inferredStreet(run, formatName(run, brandEnd, b, false));
                    out.add(component(run, ComponentType.STREET, street.label(), street.value(), brandEnd, b,
                            ComponentSource.CONTEXT_INFERENCE));
                }
            } else {
                String text = slice(run, a, b);
                run.warnings.add(VadsWarning.of(WarningCode.STREET_UNVERIFIED, FIELD, text));
                StreetParts street = inferredStreet(run, formatName(run, a, b, false));
                out.add(component(run, ComponentType.STREET, street.label(), street.value(), a, b,
                        ComponentSource.CONTEXT_INFERENCE));
            }
        } else if (isAreaNameAfterTowerCode(previousComponent) || isAreaNameAfterSubdivisionCode(previousComponent)
                || isAreaNameAfterNamedBuilding(previousComponent, run, a, b)) {
            // After "TT 02" / patterned "L4" / "Khu E" / "Chung cư Gemek": remaining name is the complex / area.
            out.add(component(run, ComponentType.URBAN_AREA, "", formatName(run, a, b, false),
                    a, b, ComponentSource.CONTEXT_INFERENCE));
        } else if (isKnownLandmarkName(run, a, b)) {
            // Named landmark without a cue word ("Văn Miếu"). Alone → LANDMARK_ONLY; with street/house OK.
            out.add(component(run, ComponentType.LANDMARK, "", formatName(run, a, b, true),
                    a, b, ComponentSource.CONTEXT_INFERENCE));
        } else if (isClinicalDepartmentName(run, a, b)
                && hasType(alreadyRecognized, ComponentType.ORGANIZATION)) {
            // "…, Phục hồi chức năng, Toà 10, BV …" — department name only when a facility/org is already present.
            // Alone stays COMPONENT_TYPE_UNRESOLVED (may be a service phrase, not a place).
            out.add(component(run, ComponentType.ORGANIZATION, "", formatName(run, a, b, false),
                    a, b, ComponentSource.CONTEXT_INFERENCE));
        } else if (context != null && context.isBuildingInternal()) {
            if (hasInnerNumberBoundary(run.tokens, a, b)) {
                out.add(boundaryAmbiguous(run, a, b));
            } else if (isOrganizationNameSpan(run, a, b)) {
                // "Tầng 3 CTY …" / "Tầng 3 Công ty …" is an entity name, not a tower (plan v1.1 P0.1).
                out.add(component(run, ComponentType.ORGANIZATION, "", formatName(run, a, b, false),
                        a, b, ComponentSource.CONTEXT_INFERENCE));
            } else if (hasType(alreadyRecognized, ComponentType.BUILDING)) {
                // Room/staircase already co-occur with a building: leftover name is the complex, not another Toà.
                out.add(component(run, ComponentType.URBAN_AREA, "", formatName(run, a, b, false),
                        a, b, ComponentSource.CONTEXT_INFERENCE));
            } else {
                run.warnings.add(VadsWarning.of(WarningCode.BUILDING_UNVERIFIED, FIELD, slice(run, a, b)));
                out.add(component(run, ComponentType.BUILDING, rules.component(ComponentType.BUILDING).label(),
                        formatName(run, a, b, false), a, b, ComponentSource.CONTEXT_INFERENCE));
            }
        } else {
            boolean hasDigit = false;
            for (int k = a; k < b; k++) hasDigit |= VadsText.containsDigit(run.tokens.get(k).bare());
            List<ComponentType> candidates = hasDigit
                    ? List.of(ComponentType.UNIT, ComponentType.BUILDING, ComponentType.HOUSE_NUMBER)
                    : List.of(ComponentType.STREET, ComponentType.BUILDING, ComponentType.URBAN_AREA,
                    ComponentType.RESIDENTIAL_AREA);
            String text = slice(run, a, b);
            run.warnings.add(VadsWarning.of(WarningCode.COMPONENT_TYPE_UNRESOLVED, FIELD, text));
            out.add(unresolved(run, a, b, WarningCode.COMPONENT_TYPE_UNRESOLVED, candidates));
        }
        return out;
    }

    /**
     * Street written with an explicit type ({@code đường}, {@code QL}…): the province dictionary may still correct
     * the type (Hà Nội Old Quarter → {@code Phố}). Canonical dictionary casing replaces the value when matched.
     */
    private StreetParts resolveStreet(Run run, String typedLabel, String formattedName) {
        StreetLabelRule verified = rules.streetLabel(run.provinceCode, formattedName);
        if (verified == null) return new StreetParts(typedLabel, formattedName);
        return new StreetParts(verified.label(), verified.name());
    }

    /**
     * Street inferred from position (no type typed): the type is only known from the province dictionary;
     * otherwise the name is kept with no label (street type UNKNOWN) instead of guessing {@code Đường}.
     */
    private StreetParts inferredStreet(Run run, String formattedName) {
        return resolveStreet(run, "", formattedName);
    }

    private record StreetParts(String label, String value) {}

    /**
     * After a tower-code building, the next free span is the complex / urban-area name:
     * {@code TT 02 …}, patterned {@code L4 CIPUTRA}, or keyword {@code Toà P3, VINHOMES …}.
     * Does not apply to keyword buildings with a long name ({@code Chung cư Rainbow}, {@code Nhà B3}).
     */
    private static boolean isOrganizationNameSpan(Run run, int a, int b) {
        if (a >= b) return false;
        String fold = VadsText.foldKey(slice(run, a, Math.min(a + 3, b)));
        return fold.startsWith("cty") || fold.startsWith("cong ty") || fold.startsWith("trung tam")
                || fold.startsWith("benh vien") || fold.startsWith("phong kham") || fold.startsWith("pk ")
                || fold.equals("pk") || fold.startsWith("cong ty") || fold.startsWith("doanh nghiep");
    }

    /** Well-known place names that are landmarks even without "gần" / "đối diện". */
    private static boolean isKnownLandmarkName(Run run, int a, int b) {
        if (a >= b) return false;
        return "van mieu".equals(VadsText.foldKey(slice(run, a, b)));
    }

    /**
     * Clinical department / specialty unit names that appear without a {@code Khoa} prefix.
     * Only safe to accept when an ORGANIZATION (hospital/clinic/center) is already recognized.
     */
    private static boolean isClinicalDepartmentName(Run run, int a, int b) {
        if (a >= b) return false;
        return "phuc hoi chuc nang".equals(VadsText.foldKey(slice(run, a, b)));
    }

    /** True when tokens immediately before {@code index} look like căn hộ / căn / flat / apartment (+ optional số). */
    private static boolean hasUnitKeywordCue(Run run, int index) {
        int i = index - 1;
        while (i >= 0 && (run.tokens.get(i).separator()
                || isSnLikeFold(VadsText.foldKey(run.tokens.get(i).bare())))) {
            i--;
        }
        if (i < 0) return false;
        String fold = VadsText.foldKey(run.tokens.get(i).bare());
        if ("flat".equals(fold) || "apartment".equals(fold) || "can".equals(fold)) return true;
        if (i >= 1) {
            String two = VadsText.foldKey(run.tokens.get(i - 1).bare() + " " + run.tokens.get(i).bare());
            if ("can ho".equals(two)) return true;
        }
        return "ho".equals(fold) && i >= 1 && "can".equals(VadsText.foldKey(run.tokens.get(i - 1).bare()));
    }

    private static boolean isSnLikeFold(String fold) {
        return "so".equals(fold) || "sn".equals(fold);
    }

    private static boolean isAreaNameAfterSubdivisionCode(RecognizedComponent previous) {
        return previous != null && previous.type() == ComponentType.SUBDIVISION
                && previous.source() == ComponentSource.KEYWORD && VadsPatterns.isShortCode(previous.value());
    }

    private static boolean isAreaNameAfterTowerCode(RecognizedComponent previous) {
        if (previous == null || previous.type() != ComponentType.BUILDING) return false;
        if ("TT".equalsIgnoreCase(previous.label())) return true;
        if (previous.source() == ComponentSource.PATTERN) return true;
        if (previous.source() != ComponentSource.KEYWORD) return false;
        String label = previous.label();
        if (!VadsText.isToaBuildingLabel(label)) return false;
        String value = previous.value();
        return VadsPatterns.isBuildingCodeLike(value) || (VadsPatterns.isCodeLike(value) && VadsText.containsDigit(value));
    }

    /** {@code Chung cư Gemek, An Khánh} / {@code Sảnh A, Láng Hạ}: unlabeled place after a named building. */
    private static boolean isAreaNameAfterNamedBuilding(RecognizedComponent previous, Run run, int a, int b) {
        if (previous == null) return false;
        if (previous.type() != ComponentType.BUILDING && previous.type() != ComponentType.TOWER) return false;
        if (a >= b) return false;
        boolean letter = false;
        for (int i = a; i < b; i++) {
            String bare = run.tokens.get(i).bare();
            if (VadsText.containsDigit(bare)) return false;
            if (!bare.isEmpty() && Character.isLetter(bare.charAt(0))) letter = true;
        }
        return letter;
    }

    /**
     * {@code NAME+ [SN] HOUSE BRAND+} → Số nhà + Phân khu + Urban area,
     * or {@code NAME+ UNIT_CODE BRAND+} → Căn + Phân khu + Urban area.
     */
    private List<Object> subdivisionUnitUrbanBrand(Run run, int a, int b) {
        int brandStart = urbanBrandStart(run.tokens, a, b);
        if (brandStart <= a + 1) return null;
        int codeIdx = brandStart - 1;
        // Optional SN / Số / Số nhà immediately before the house/unit code.
        if (codeIdx > a && isSnFold(run.tokens.get(codeIdx).bare())) return null;
        if (codeIdx > a && isSnFold(run.tokens.get(codeIdx - 1).bare())) codeIdx--;
        if (codeIdx > a && isSoNhaTwoToken(run.tokens, codeIdx - 1)) codeIdx -= 2;
        int numberIdx = brandStart - 1;
        if (numberIdx <= a) return null;
        String code = run.tokens.get(numberIdx).bare();
        if (!isUnitCodeLike(code) && !VadsPatterns.isHouseNumberLike(code)) return null;
        int nameEnd = codeIdx < numberIdx ? codeIdx : numberIdx;
        if (nameEnd <= a) return null;
        if (!isSubdivisionName(run.tokens, a, nameEnd)) return null;

        String subdivisionLabel = rules.component(ComponentType.SUBDIVISION).label();
        List<Object> out = new ArrayList<>();
        boolean houseStyle = codeIdx < numberIdx; // SN/Số … trước mã → Số nhà; không thì Căn (Anh Đào 9-03).
        if (houseStyle) {
            out.add(component(run, ComponentType.HOUSE_NUMBER, rules.component(ComponentType.HOUSE_NUMBER).label(),
                    formatCode(code), numberIdx, numberIdx + 1, ComponentSource.PATTERN));
        } else {
            out.add(component(run, ComponentType.UNIT, "Căn", formatCode(code), numberIdx, numberIdx + 1,
                    ComponentSource.PATTERN));
        }
        out.add(component(run, ComponentType.SUBDIVISION, subdivisionLabel, formatName(run, a, nameEnd, false),
                a, nameEnd, ComponentSource.CONTEXT_INFERENCE));
        out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, brandStart, b), brandStart, b,
                ComponentSource.CONTEXT_INFERENCE));
        return out;
    }

    /** {@code PARK 10 TIME CITY} / {@code PARK 3 3401 TIME CITY} / {@code PARK5 TIME CITY}. */
    private List<Object> parkTowerUrbanBrand(Run run, int a, int b) {
        int parkEnd = parkBuildingEnd(run.tokens, a, b);
        if (parkEnd < 0) return null;
        int brandStart = urbanBrandStart(run.tokens, parkEnd, b);
        if (brandStart < parkEnd) return null;
        List<Object> out = new ArrayList<>();
        String parkValue = formatParkValue(run, a, parkEnd);
        out.add(component(run, ComponentType.BUILDING, rules.component(ComponentType.BUILDING).label(),
                parkValue, a, parkEnd, ComponentSource.PATTERN));
        if (brandStart > parkEnd) {
            if (parkEnd + 1 != brandStart) return null;
            String mid = run.tokens.get(parkEnd).bare();
            if (isUnitCodeLike(mid)) {
                out.add(component(run, ComponentType.UNIT, "Căn", formatCode(mid), parkEnd, parkEnd + 1,
                        ComponentSource.PATTERN));
            } else if (isGluedApartmentCode(mid)) {
                out.add(component(run, ComponentType.UNIT, rules.component(ComponentType.UNIT).label(),
                        formatCode(mid.substring(1)), parkEnd, parkEnd + 1, ComponentSource.PATTERN));
            } else {
                return null;
            }
        }
        out.add(component(run, ComponentType.URBAN_AREA, "", formatUrbanBrandName(run, brandStart, b), brandStart, b,
                ComponentSource.CONTEXT_INFERENCE));
        return out;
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

    private static String formatParkValue(Run run, int a, int parkEnd) {
        if (parkEnd == a + 1) {
            String bare = run.tokens.get(a).bare();
            String fold = VadsText.foldKey(bare);
            if (fold.matches("park\\d{1,2}")) {
                return "Park " + fold.substring(4).toUpperCase(Locale.ROOT);
            }
        }
        return "Park " + formatCode(run.tokens.get(a + 1).bare());
    }

    /**
     * When SN splits the span ({@code HOA PHƯỢNG 7} | {@code SN 22} | {@code VINHOME…}), promote the
     * leading unresolved name to Phân khu if it sits before Số nhà + KĐT brand.
     */
    private void promoteSubdivisionBeforeHouseAndBrand(Run run, List<RecognizedComponent> components,
                                                       List<UnresolvedComponent> unresolved) {
        if (unresolved.isEmpty() || components.size() < 2) return;
        for (int ui = 0; ui < unresolved.size(); ui++) {
            UnresolvedComponent u = unresolved.get(ui);
            int houseIdx = indexOfTypeAfter(components, ComponentType.HOUSE_NUMBER, u.inputIndex());
            if (houseIdx < 0) continue;
            int urbanIdx = indexOfTypeAfter(components, ComponentType.URBAN_AREA,
                    components.get(houseIdx).inputIndex());
            if (urbanIdx < 0) continue;
            if (!looksLikeSubdivisionText(u.text())) continue;
            String label = rules.component(ComponentType.SUBDIVISION).label();
            String value = titleCaseWords(u.text().trim());
            RecognizedComponent sub = new RecognizedComponent(ComponentType.SUBDIVISION, label, value,
                    label.isEmpty() ? value : label + " " + value,
                    u.text(), u.text(), u.rawStart(), u.rawEnd(), ComponentSource.CONTEXT_INFERENCE, u.inputIndex(),
                    null);
            components.add(houseIdx, sub);
            unresolved.remove(ui);
            return;
        }
    }

    /**
     * {@code Tài} in {@code Phạm Tuấn Tài} folds to the same key as stop-word {@code tại}.
     * Accented tokens only match a stop-word when the tone marks also match.
     */
    private static boolean stopWordMarksMatch(List<Token> tokens, int start, int len, String foldKey) {
        if (len != 1) return true;
        String marks = tokens.get(start).form().marks();
        if (marks.isEmpty()) return true;
        if ("tai".equals(foldKey)) return marks.equals(VadsText.marks("tại"));
        if ("gan".equals(foldKey)) return marks.equals(VadsText.marks("gần"));
        return true;
    }

    /** Token count (1–2) of a stop-word at the start (or, if {@code fromEnd}, end) of {@code [a,b)}; 0 if none. */
    private int stopWordLength(List<Token> tokens, int a, int b, boolean fromEnd) {
        for (int len = Math.min(2, b - a); len >= 1; len--) {
            int s = fromEnd ? b - len : a;
            StringBuilder key = new StringBuilder();
            for (int k = s; k < s + len; k++) {
                if (!key.isEmpty()) key.append(' ');
                key.append(VadsText.foldKey(tokens.get(k).bare()));
            }
            if (rules.isStopWord(key.toString()) && stopWordMarksMatch(tokens, s, len, key.toString())) return len;
        }
        return 0;
    }

    /** {@code PARK 10} | {@code P0606} | {@code TIME CITY} → Toà Park 10 + căn + brand. */
    private void promoteParkBeforeUnitAndBrand(Run run, List<RecognizedComponent> components,
                                               List<UnresolvedComponent> unresolved) {
        if (unresolved.isEmpty() || components.size() < 2) return;
        for (int ui = 0; ui < unresolved.size(); ui++) {
            UnresolvedComponent u = unresolved.get(ui);
            String parkValue = parseParkPhrase(u.text());
            if (parkValue == null) continue;
            int unitIdx = indexOfTypeAfter(components, ComponentType.UNIT, u.inputIndex());
            if (unitIdx < 0) unitIdx = indexOfTypeAfter(components, ComponentType.ROOM, u.inputIndex());
            if (unitIdx < 0) continue;
            int urbanIdx = indexOfTypeAfter(components, ComponentType.URBAN_AREA,
                    components.get(unitIdx).inputIndex());
            if (urbanIdx < 0) continue;
            String label = rules.component(ComponentType.BUILDING).label();
            RecognizedComponent building = new RecognizedComponent(ComponentType.BUILDING, label, parkValue,
                    label + " " + parkValue, u.text(), u.text(), u.rawStart(), u.rawEnd(),
                    ComponentSource.PATTERN, u.inputIndex(), null);
            components.add(unitIdx, building);
            unresolved.remove(ui);
            return;
        }
    }

    /** {@code SỐ 52BT4} → Số nhà 52 + Biệt thự BT4; {@code 12LK3} → Số nhà 12 + Liền kề LK3. */
    private void splitHouseNumberLotCode(Run run, List<RecognizedComponent> components) {
        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent house = components.get(i);
            if (house.type() != ComponentType.HOUSE_NUMBER) continue;
            Matcher m = HOUSE_WITH_LOT_CODE.matcher(house.value());
            if (!m.matches()) continue;
            String number = m.group(1);
            String lot = m.group(2);
            String rawValue = house.rawValue();
            if (!rawValue.toUpperCase(Locale.ROOT).endsWith(lot) || !house.raw().endsWith(rawValue)) continue;
            ComponentType lotType = "BT".equals(m.group(3)) ? ComponentType.VILLA : ComponentType.TOWNHOUSE;
            String lotLabel = rules.component(lotType).label();
            String rawLot = rawValue.substring(rawValue.length() - lot.length());
            int split = house.rawEnd() - lot.length();
            components.set(i, new RecognizedComponent(ComponentType.HOUSE_NUMBER, house.label(), number,
                    house.label().isEmpty() ? number : house.label() + " " + number,
                    house.raw().substring(0, house.raw().length() - lot.length()),
                    rawValue.substring(0, rawValue.length() - lot.length()),
                    house.rawStart(), split, house.source(), house.inputIndex(), null));
            components.add(i + 1, new RecognizedComponent(lotType, lotLabel, lot, lotLabel + " " + lot, rawLot, rawLot,
                    split, house.rawEnd(), ComponentSource.PATTERN, house.inputIndex(), null));
            i++;
        }
    }

    /**
     * {@code B0811, TÒA B, CC …}: a letter + 3–4 digit code next to another, explicitly named tower is the apartment,
     * not a second tower.
     */
    private void reclassifyUnitCodeBesideNamedTower(List<RecognizedComponent> components) {
        if (components.stream().anyMatch(c -> c.type() == ComponentType.UNIT)) return;
        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent c = components.get(i);
            if (c.type() != ComponentType.BUILDING || c.source() != ComponentSource.PATTERN
                    || !(APARTMENT_CODE.matcher(c.value()).matches()
                    || APARTMENT_UNIT_CODE.matcher(c.value()).matches())) {
                continue;
            }
            boolean otherTower = false;
            for (RecognizedComponent other : components) {
                if (other != c && other.type() == ComponentType.BUILDING) otherTower = true;
            }
            if (!otherTower) continue;
            components.set(i, asUnit(c));
            return;
        }
    }

    /**
     * Promote a mis-typed apartment number from {@link ComponentType#HOUSE_NUMBER} to {@link ComponentType#UNIT}
     * when tower context proves the roles differ from a street house number.
     *
     * <p>Evidence (required): apartment-shaped value ({@code 3–4} digits) plus a tower/building neighbor.
     * With a street present, also require another later {@code HOUSE_NUMBER} (the street address) so we do not
     * guess {@code 12 Toà A, Đường X} as a unit. Without a street, the legacy {@code SỐ 1101 CT12 KĐT} path remains.
     *
     * <p>Does not use digit length alone, and does not compare/drop distinct numeric roles as duplicates.
     */
    private void reclassifyHouseNumberBeforeTowerCode(List<RecognizedComponent> components) {
        if (components.stream().anyMatch(c -> c.type() == ComponentType.UNIT)) return;
        boolean hasStreetChain = components.stream().anyMatch(c -> c.type().isStreetChain());

        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent house = components.get(i);
            if (house.type() != ComponentType.HOUSE_NUMBER || !APARTMENT_NUMBER.matcher(house.value()).matches()) {
                continue;
            }
            RecognizedComponent prev = previousComponent(components, house);
            RecognizedComponent next = nextComponent(components, house);
            boolean beforeTower = isTowerLikeNeighbor(next);
            boolean afterTower = isTowerLikeNeighbor(prev);
            if (!beforeTower && !afterTower) continue;

            boolean laterStreetHouse = hasLaterHouseNumber(components, house);
            // Street in the address → only promote when another house number can carry the street address.
            if (hasStreetChain && !laterStreetHouse) continue;

            components.set(i, asUnit(house));
            return;
        }
    }

    private static RecognizedComponent nextComponent(List<RecognizedComponent> components, RecognizedComponent house) {
        RecognizedComponent next = null;
        for (RecognizedComponent c : components) {
            if (c.inputIndex() > house.inputIndex() && (next == null || c.inputIndex() < next.inputIndex())) {
                next = c;
            }
        }
        return next;
    }

    private static RecognizedComponent previousComponent(List<RecognizedComponent> components,
                                                         RecognizedComponent house) {
        RecognizedComponent prev = null;
        for (RecognizedComponent c : components) {
            if (c.inputIndex() < house.inputIndex() && (prev == null || c.inputIndex() > prev.inputIndex())) {
                prev = c;
            }
        }
        return prev;
    }

    private static boolean hasLaterHouseNumber(List<RecognizedComponent> components, RecognizedComponent house) {
        for (RecognizedComponent c : components) {
            if (c.inputIndex() > house.inputIndex() && c.type() == ComponentType.HOUSE_NUMBER) return true;
        }
        return false;
    }

    private static boolean isTowerLikeNeighbor(RecognizedComponent neighbor) {
        if (neighbor == null) return false;
        boolean towerType = neighbor.type() == ComponentType.BUILDING || neighbor.type() == ComponentType.TOWER;
        if (!towerType) return false;
        boolean codeValue = VadsPatterns.isCodeLike(neighbor.value()) && VadsText.containsDigit(neighbor.value());
        // Keyword label Toà / Toà nhà qualifies even for short codes like "101".
        boolean toaKeyword = VadsText.isToaBuildingLabel(neighbor.label());
        return codeValue || toaKeyword;
    }

    private RecognizedComponent asUnit(RecognizedComponent c) {
        String label = rules.component(ComponentType.UNIT).label();
        return new RecognizedComponent(ComponentType.UNIT, label, c.value(), label + " " + c.value(), c.raw(),
                c.rawValue(), c.rawStart(), c.rawEnd(), ComponentSource.CONTEXT_INFERENCE, c.inputIndex(), null);
    }

    /**
     * {@code NHÀ CT1 A} → one BUILDING {@code CT1 A} (spacing preserved from the raw slice). Merges a trailing
     * single Latin letter that was left as a free token after a digit-ending tower code.
     */
    private void mergeBuildingCodeLetterTail(Run run, List<RecognizedComponent> components,
                                             List<UnresolvedComponent> unresolved) {
        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent building = components.get(i);
            if (building.type() != ComponentType.BUILDING) continue;
            String code = building.value().replace(" ", "");
            if (!BUILDING_CODE_NEEDS_LETTER_TAIL.matcher(code).matches()) continue;
            int letterToken = exclusiveEndToken(run, building);
            if (letterToken < 0 || letterToken >= run.tokens.size()) continue;
            Token letter = run.tokens.get(letterToken);
            if (letter.separator() || !SINGLE_LATIN_LETTER.matcher(letter.bare()).matches()) continue;
            // Same comma segment only: no separator token between code and letter.
            int codeToken = letterToken - 1;
            if (codeToken < 0) continue;

            String letterValue = letter.bare().toUpperCase(Locale.ROOT);
            boolean spaced = letter.start() > run.tokens.get(codeToken).end();
            String newValue = spaced ? building.value() + " " + letterValue : building.value() + letterValue;
            String text = building.label().isEmpty() ? newValue : building.label() + " " + newValue;
            int newRawEnd = run.text.rawEnd(letter.end());
            String newRaw = run.text.rawSlice(run.tokens.get(building.inputIndex()).start(), letter.end());
            String newRawValue = run.text.rawSlice(run.tokens.get(codeToken).start(), letter.end());
            components.set(i, new RecognizedComponent(building.type(), building.label(), newValue, text,
                    newRaw, newRawValue, building.rawStart(), newRawEnd, building.source(), building.inputIndex(),
                    building.structureStatus()));

            unresolved.removeIf(u -> u.inputIndex() == letterToken);
            for (int j = components.size() - 1; j >= 0; j--) {
                if (j == i) continue;
                RecognizedComponent other = components.get(j);
                if (other.inputIndex() == letterToken
                        && SINGLE_LATIN_LETTER.matcher(other.value().replace(" ", "")).matches()) {
                    components.remove(j);
                }
            }
            return;
        }
    }

    /** {@code LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO}: two street names joined by a spaced dash stay one street. */
    private void mergeDashSeparatedStreetNames(Run run, List<RecognizedComponent> components) {
        for (int i = 0; i < components.size() - 1; i++) {
            RecognizedComponent left = components.get(i);
            RecognizedComponent right = components.get(i + 1);
            if (left.type() != ComponentType.STREET || right.type() != ComponentType.STREET) continue;
            if (!dashBetween(run, left, right)) continue;
            String value = left.value() + " - " + right.value();
            String label = left.label() == null ? "" : left.label();
            String text = label.isEmpty() ? value : label + " " + value;
            components.set(i, new RecognizedComponent(ComponentType.STREET, label, value, text,
                    left.raw() + " - " + right.raw(), left.rawValue() + " - " + right.rawValue(),
                    left.rawStart(), right.rawEnd(), left.source(), left.inputIndex(), left.structureStatus()));
            components.remove(i + 1);
            i--;
        }
    }

    private static boolean dashBetween(Run run, RecognizedComponent left, RecognizedComponent right) {
        boolean sawDash = false;
        for (Token token : run.tokens) {
            int start = run.text.rawStart(token.start());
            if (start < left.rawEnd() || start >= right.rawStart()) continue;
            if (token.separator() && ("-".equals(token.text()) || "_".equals(token.text())
                    || "–".equals(token.text()) || "—".equals(token.text()))) {
                sawDash = true;
            } else if (!token.separator()) {
                return false;
            }
        }
        return sawDash;
    }

    private static int exclusiveEndToken(Run run, RecognizedComponent c) {
        for (int t = 0; t < run.tokens.size(); t++) {
            if (run.text.rawEnd(run.tokens.get(t).end()) == c.rawEnd()) {
                return t + 1;
            }
        }
        return -1;
    }

    private static boolean hasType(List<RecognizedComponent> components, ComponentType type) {
        for (RecognizedComponent c : components) {
            if (c.type() == type) return true;
        }
        return false;
    }

    private static String parseParkPhrase(String text) {
        if (text == null) return null;
        String[] parts = text.trim().split("\\s+");
        if (parts.length == 1) {
            String fold = VadsText.foldKey(parts[0]);
            if (fold.matches("park\\d{1,2}")) return "Park " + fold.substring(4).toUpperCase(Locale.ROOT);
            return null;
        }
        if (parts.length == 2 && "park".equals(VadsText.foldKey(parts[0])) && parts[1].matches("\\d{1,2}")) {
            return "Park " + parts[1];
        }
        return null;
    }

    private static String titleCaseWords(String text) {
        StringBuilder sb = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (!sb.isEmpty()) sb.append(' ');
            if (word.isEmpty()) continue;
            if (VadsText.containsDigit(word)) {
                sb.append(formatCode(word));
            } else if (!VadsText.hasLowercase(word) && VadsText.hasUppercase(word)) {
                sb.append(VadsText.capitalize(word.toLowerCase(Locale.ROOT)));
            } else {
                sb.append(word);
            }
        }
        return sb.toString();
    }

    private static int indexOfTypeAfter(List<RecognizedComponent> components, ComponentType type, int afterInput) {
        for (int i = 0; i < components.size(); i++) {
            RecognizedComponent c = components.get(i);
            if (c.type() == type && c.inputIndex() >= afterInput) return i;
        }
        return -1;
    }

    private static boolean looksLikeSubdivisionText(String text) {
        if (text == null || text.isBlank()) return false;
        String[] parts = text.trim().split("\\s+");
        if (parts.length == 0 || parts.length > 6) return false;
        for (int i = 0; i < parts.length; i++) {
            String w = parts[i];
            if (w.isEmpty()) return false;
            if (Character.isLetter(w.charAt(0))) continue;
            if (i == parts.length - 1 && w.matches("\\d{1,2}")) continue;
            return false;
        }
        return true;
    }

    private static boolean isSubdivisionName(List<Token> tokens, int a, int nameEnd) {
        if (nameEnd <= a) return false;
        for (int k = a; k < nameEnd; k++) {
            String word = tokens.get(k).bare();
            if (word.isEmpty()) return false;
            if (Character.isLetter(word.charAt(0))) continue;
            if (k == nameEnd - 1 && word.matches("\\d{1,2}")) continue;
            return false;
        }
        return true;
    }

    private static boolean isSnFold(String word) {
        String fold = VadsText.foldKey(word);
        return "sn".equals(fold) || "so".equals(fold);
    }

    private static boolean isSoNhaTwoToken(List<Token> tokens, int start) {
        if (start < 0 || start + 1 >= tokens.size()) return false;
        return "so".equals(VadsText.foldKey(tokens.get(start).bare()))
                && "nha".equals(VadsText.foldKey(tokens.get(start + 1).bare()));
    }

    private static boolean isUnitCodeLike(String word) {
        if (word == null || word.isEmpty() || !VadsText.startsWithDigit(word)) return false;
        return VadsPatterns.isHouseNumberLike(word) || VadsPatterns.isCodeLike(word);
    }

    private static boolean isGluedApartmentCode(String word) {
        if (word == null || word.length() < 2) return false;
        String fold = VadsText.foldKey(word);
        return fold.charAt(0) == 'p' && Character.isDigit(fold.charAt(1)) && VadsPatterns.isCodeLike(word.substring(1));
    }

    /** Start index of a known urban brand at the end of {@code [a,b)}, or {@code -1}. */
    private int urbanBrandStart(List<Token> tokens, int a, int b) {
        for (String brand : rules.urbanAreaBrands()) {
            String[] parts = brand.split(" ");
            if (parts.length > b - a) continue;
            int start = b - parts.length;
            if (start < a) continue;
            if (matchesBrand(tokens, start, parts)) return start;
        }
        return -1;
    }

    /** Exclusive end index of a known urban brand at the start of {@code [a,b)}, or {@code -1}. */
    private int urbanBrandEnd(List<Token> tokens, int a, int b) {
        for (String brand : rules.urbanAreaBrands()) {
            String[] parts = brand.split(" ");
            if (parts.length > b - a) continue;
            if (!matchesBrand(tokens, a, parts)) continue;
            int end = a + parts.length;
            // "Vinhomes Ocean Park 1": optional short phase/number stays with the brand.
            if (end < b && tokens.get(end).bare().matches("\\d{1,2}")) end++;
            return end;
        }
        return -1;
    }

    /** Brand display with typo aliases normalized ({@code TIME CTY} → {@code Time City}). */
    private String formatUrbanBrandName(Run run, int a, int b) {
        String formatted = formatName(run, a, b, false);
        StringBuilder fold = new StringBuilder();
        for (int k = a; k < b; k++) {
            if (!fold.isEmpty()) fold.append(' ');
            fold.append(VadsText.foldKey(run.tokens.get(k).bare()));
        }
        String key = fold.toString();
        String phase = "";
        if (key.matches(".* \\d{1,2}")) {
            int sp = key.lastIndexOf(' ');
            phase = key.substring(sp);
            key = key.substring(0, sp);
        }
        String canonical = switch (key) {
            case "time cty" -> "Time City";
            case "times cty" -> "Times City";
            default -> null;
        };
        return canonical == null ? formatted : canonical + phase;
    }

    /** Brand may open a free span, or follow tower / unit / số nhà. */
    private static boolean allowsLeadingUrbanBrand(ComponentType context) {
        return context == null
                || context == ComponentType.BUILDING
                || context == ComponentType.UNIT
                || context == ComponentType.ROOM
                || context == ComponentType.FLOOR
                || context == ComponentType.HOUSE_NUMBER
                || context == ComponentType.ALLEY
                || context == ComponentType.LANE
                || context == ComponentType.SUBDIVISION;
    }

    /** "PARK 11 TIME CITY" after căn/phòng: name before brand is the toà / phân khu. */
    private static boolean allowsTrailingUrbanBrand(ComponentType context) {
        return context == ComponentType.UNIT
                || context == ComponentType.ROOM
                || context == ComponentType.FLOOR
                || context == ComponentType.HOUSE_NUMBER;
    }

    private static boolean matchesBrand(List<Token> tokens, int start, String[] parts) {
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].equals(VadsText.foldKey(tokens.get(start + i).bare()))) return false;
        }
        return true;
    }

    /** "Gemek 2 Nguyễn Trãi" after an apartment: building "Gemek 2" + street, or building "Gemek" + house 2 + street. */
    private static boolean hasInnerNumberBoundary(List<Token> tokens, int a, int b) {
        for (int k = a; k < b - 1; k++) {
            if (VadsText.containsDigit(tokens.get(k).bare())) {
                String next = tokens.get(k + 1).bare();
                if (!next.isEmpty() && Character.isLetter(next.charAt(0))) return true;
            }
        }
        return false;
    }

    private UnresolvedComponent boundaryAmbiguous(Run run, int a, int b) {
        run.warnings.add(VadsWarning.of(WarningCode.COMPONENT_BOUNDARY_AMBIGUOUS, FIELD, slice(run, a, b)));
        return unresolved(run, a, b, WarningCode.COMPONENT_BOUNDARY_AMBIGUOUS,
                List.of(ComponentType.BUILDING, ComponentType.HOUSE_NUMBER, ComponentType.STREET));
    }

    /** "MJC Tower": a name ending with a keyword that may be used as a suffix. */
    private KeywordRule suffixKeyword(List<Token> tokens, int index) {
        for (KeywordRule rule : rules.keywords()) {
            if (!rule.suffixAllowed() || rule.tokens().size() != 1) continue;
            if (scanner.match(rule, tokens, index, null) != null) return rule;
        }
        return null;
    }

    private RecognizedComponent component(Run run, ComponentType type, String label, String value, int start, int end,
                                          ComponentSource source) {
        return component(run, type, label, value, start, start, end, source);
    }

    private RecognizedComponent component(Run run, ComponentType type, String label, String value, int start,
                                          int valueStart, int end, ComponentSource source) {
        Token first = run.tokens.get(start);
        Token last = run.tokens.get(end - 1);
        String text = label == null || label.isEmpty() ? value : label + " " + value;
        return new RecognizedComponent(type, label == null ? "" : label, value, text,
                run.text.rawSlice(first.start(), last.end()),
                run.text.rawSlice(run.tokens.get(valueStart).start(), last.end()),
                run.text.rawStart(first.start()), run.text.rawEnd(last.end()), source, start, null);
    }

    private static UnresolvedComponent unresolved(Run run, int start, int end, WarningCode reason,
                                                  List<ComponentType> candidates) {
        Token first = run.tokens.get(start);
        Token last = run.tokens.get(end - 1);
        return new UnresolvedComponent(slice(run, start, end), run.text.rawStart(first.start()),
                run.text.rawEnd(last.end()), reason, candidates, null, start);
    }

    private static String slice(Run run, int start, int end) {
        if (end <= start) return "";
        return run.text.text().substring(run.tokens.get(start).start(), run.tokens.get(end - 1).end());
    }

    /**
     * Organization/keyword label casing: all-lowercase → capitalize ({@code bệnh viện} → {@code Bệnh viện});
     * ALL-CAPS → same ({@code KHOA} → {@code Khoa}); mixed case kept as typed.
     */
    private static String typedLabel(List<Token> tokens, int start, int end) {
        StringBuilder sb = new StringBuilder();
        for (int k = start; k < end; k++) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(tokens.get(k).bare());
        }
        String label = sb.toString();
        if (!VadsText.hasLowercase(label) && VadsText.hasUppercase(label)) {
            return VadsText.capitalize(label.toLowerCase(Locale.ROOT));
        }
        return VadsText.hasUppercase(label) ? label : VadsText.capitalize(label);
    }

    private String formatHouseNumberValue(Run run, int valueStart, int valueEnd) {
        String code = formatCode(run.tokens.get(valueStart).bare());
        if (valueEnd <= valueStart + 1) return code;
        return code + " " + formatName(run, valueStart + 1, valueEnd, false);
    }

    private RecognizedComponent extendHouseNumber(Run run, RecognizedComponent house, HouseNumberDescriptor descriptor) {
        Token last = run.tokens.get(descriptor.end() - 1);
        String value = house.value() + " " + descriptor.text();
        String label = house.label();
        String text = label == null || label.isEmpty() ? value : label + " " + value;
        return new RecognizedComponent(house.type(), label, value, text,
                run.text.rawSlice(run.tokens.get(house.inputIndex()).start(), last.end()),
                house.rawValue(),
                house.rawStart(), run.text.rawEnd(last.end()), house.source(), house.inputIndex(),
                house.structureStatus());
    }

    /**
     * Keep consonant-only Latin abbreviations uppercase ({@code MJC}, {@code HBT});
     * title-case syllable-like tokens including short ones with vowels ({@code AN} → {@code An}, {@code NAM}).
     */
    private static boolean isShortLatinAcronym(String word) {
        if (word == null || word.length() > 3 || !LATIN_LETTERS.matcher(word).matches()) return false;
        return !LATIN_VOWEL.matcher(word).find();
    }

    private static boolean isAllCapsWord(String word) {
        return VadsText.hasUppercase(word) && !VadsText.hasLowercase(word);
    }

    /** Codes keep their characters; letters are uppercased except the "bis"/"ter" suffixes ({@code 20Bis}). */
    static String formatCode(String code) {
        Matcher m = NUMBER_SUFFIX.matcher(code);
        if (m.matches()) return m.group(1) + VadsText.capitalize(m.group(2).toLowerCase(Locale.ROOT));
        return code.toUpperCase(Locale.ROOT);
    }

    private static final Pattern LETTERS_THEN_DIGITS = Pattern.compile("^(\\p{L}{4,})(\\p{Nd}.*)$");

    /**
     * Tokens with digits are usually codes ({@code CT12}, {@code HH1A}) → {@link #formatCode}.
     * Brand names glued to a number ({@code Gemek2}, {@code GEMEK2}) have a long letter prefix and must not be
     * fully uppercased — title-case the letters, keep the digit tail.
     */
    public static String formatCodeOrBrandToken(String word) {
        if (word == null || word.isEmpty()) return word;
        Matcher brand = LETTERS_THEN_DIGITS.matcher(word);
        if (brand.matches()) {
            String letters = brand.group(1);
            String digitsTail = brand.group(2);
            // Exclude short Latin acronyms already handled elsewhere; length ≥ 4 filters CT/HH/N07-style codes.
            if (!isShortLatinAcronym(letters)) {
                return VadsText.capitalize(letters.toLowerCase(Locale.ROOT)) + digitsTail;
            }
        }
        return formatCode(word);
    }

    /**
     * Proper-noun casing that never rewrites names the user already capitalized ("MJC", "Gemek"): lowercase words
     * get a capital initial, words with digits are treated as codes unless they look like a brand+number glue.
     * All-caps input is title-cased except short acronyms.
     */
    private static String formatName(Run run, int start, int end, boolean preserveCase) {
        StringBuilder sb = new StringBuilder();
        for (int k = start; k < end; k++) {
            String word = k == end - 1 ? run.tokens.get(k).bare() : run.tokens.get(k).text();
            if (!sb.isEmpty()) sb.append(' ');
            if (preserveCase) {
                sb.append(word);
            } else if (VadsText.containsDigit(word)) {
                sb.append(formatCodeOrBrandToken(word));
            } else if (isAllCapsWord(word) && isShortLatinAcronym(word)) {
                sb.append(word);
            } else if (isAllCapsWord(word) || !VadsText.hasUppercase(word)) {
                // Title-case ALL-CAPS tokens even in mixed strings ("KHU CN THĂNG LONG").
                sb.append(VadsText.capitalize(word.toLowerCase(Locale.ROOT)));
            } else {
                sb.append(word);
            }
        }
        return sb.toString();
    }

    private record HouseNumberDescriptor(String text, int start, int end) {}

    private static final class Run {
        final PreprocessedText text;
        final List<Token> tokens;
        final boolean allCaps;
        final String provinceCode;
        final String wardCode;
        final List<VadsWarning> warnings = new ArrayList<>();

        Run(PreprocessedText text, List<Token> tokens, boolean allCaps, String provinceCode, String wardCode) {
            this.wardCode = wardCode;
            this.text = text;
            this.tokens = tokens;
            this.allCaps = allCaps;
            this.provinceCode = provinceCode;
        }
    }
}
