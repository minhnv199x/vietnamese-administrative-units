package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.admin.AdminMention;
import vn.pmtn.vnadmin.normalization.admin.AdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.admin.AdministrativeSuffixSanitizer;
import vn.pmtn.vnadmin.normalization.admin.MentionStatus;
import vn.pmtn.vnadmin.normalization.admin.SanitizedInput;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.parse.KeywordScanner;
import vn.pmtn.vnadmin.normalization.parse.RecognitionResult;
import vn.pmtn.vnadmin.normalization.parse.Segment;
import vn.pmtn.vnadmin.normalization.parse.VadsAddressSegmenter;
import vn.pmtn.vnadmin.normalization.parse.VadsComponentRecognizer;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.PreprocessedText;
import vn.pmtn.vnadmin.normalization.text.SeparatorRewrite;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsText;
import vn.pmtn.vnadmin.normalization.text.VadsTextPreprocessor;
import vn.pmtn.vnadmin.normalization.text.VadsTokenizer;

/**
 * VADS pipeline over an already-resolved ward. The ward and province always come from {@code selected};
 * administrative text in the inputs only produces warnings.
 */
public class VadsAddressNormalizer {

    public static final String DETAIL_FIELD = VadsComponentRecognizer.FIELD;
    public static final String FULL_FIELD = "fullAddress";

    private final VadsTextPreprocessor preprocessor = new VadsTextPreprocessor();
    private final VadsTokenizer tokenizer;
    private final AdministrativeSuffixSanitizer sanitizer;
    private final VadsAddressSegmenter segmenter;
    private final VadsComponentRecognizer recognizer;
    private final VadsAddressValidator validator = new VadsAddressValidator();
    private final VadsAddressFormatter formatter;
    private final VadsRules rules;

    public VadsAddressNormalizer(VadsRules rules, AdministrativeNameIndex index) {
        KeywordScanner scanner = new KeywordScanner(rules);
        this.rules = rules;
        this.tokenizer = new VadsTokenizer(rules);
        this.sanitizer = new AdministrativeSuffixSanitizer(rules, scanner, index);
        this.segmenter = new VadsAddressSegmenter(rules, scanner);
        this.recognizer = new VadsComponentRecognizer(rules, scanner);
        this.formatter = new VadsAddressFormatter(rules);
    }

    public NormalizationResult normalize(String detailAddress, String fullAddress, SelectedAdministrativeUnit selected) {
        String detailForParse = SeparatorRewrite.rewriteIfNeeded(detailAddress);
        String fullForParse = SeparatorRewrite.rewriteIfNeeded(fullAddress);
        SanitizedInput detail = sanitize(detailForParse, selected, DETAIL_FIELD);
        List<Segment> segments = segmenter.segment(detail.tokens(), detail.removed());
        RecognitionResult recognition = recognizer.recognize(detail.text(), detail.tokens(), segments,
                selected.provinceCode(), selected.wardCode());

        List<VadsWarning> warnings = new ArrayList<>();
        List<AdminMention> mentions = new ArrayList<>(detail.mentions());
        Set<String> seen = new HashSet<>();
        for (AdminMention m : detail.mentions()) {
            warnings.add(mentionWarning(m));
            seen.add(VadsText.foldKey(m.text()));
        }
        for (String note : detail.strippedNotes()) {
            warnings.add(VadsWarning.nonAddress(DETAIL_FIELD, note,
                    "Nội dung trong ngoặc không thuộc cấu trúc địa chỉ chuẩn."));
            seen.add(VadsText.foldKey(note));
        }
        for (String noise : detail.strippedNoise()) {
            warnings.add(VadsWarning.nonAddress(DETAIL_FIELD, noise,
                    "Chỉ dẫn / từ định hướng không thuộc cấu trúc địa chỉ."));
            seen.add(VadsText.foldKey(noise));
        }
        addInstructionRemoved(warnings, seen, DETAIL_FIELD, detail);
        List<SideContent> sideContents = new ArrayList<>(detail.sideContents());
        sideContents.addAll(recognition.sideContents());
        for (SideContent side : sideContents) {
            warnings.add(nonAddressFromSide(DETAIL_FIELD, side));
            seen.add(VadsText.foldKey(side.text()));
        }

        if (fullAddress != null && !fullAddress.isBlank()) {
            SanitizedInput full = sanitize(fullForParse, selected, FULL_FIELD);
            if (!full.remainingKey().equals(detail.remainingKey())) {
                warnings.add(VadsWarning.of(WarningCode.FULL_ADDRESS_MISMATCH, FULL_FIELD, null));
            }
            for (AdminMention m : full.mentions()) {
                if (m.status() == MentionStatus.MATCHES_SELECTED || !seen.add(VadsText.foldKey(m.text()))) continue;
                mentions.add(m);
                warnings.add(mentionWarning(m));
            }
            for (String note : full.strippedNotes()) {
                if (!seen.add(VadsText.foldKey(note))) continue;
                warnings.add(VadsWarning.nonAddress(FULL_FIELD, note,
                        "Nội dung trong ngoặc không thuộc cấu trúc địa chỉ chuẩn."));
            }
            for (String noise : full.strippedNoise()) {
                if (!seen.add(VadsText.foldKey(noise))) continue;
                warnings.add(VadsWarning.nonAddress(FULL_FIELD, noise,
                        "Chỉ dẫn / từ định hướng không thuộc cấu trúc địa chỉ."));
            }
            addInstructionRemoved(warnings, seen, FULL_FIELD, full);
            for (SideContent side : full.sideContents()) {
                if (!seen.add(VadsText.foldKey(side.text()))) continue;
                warnings.add(nonAddressFromSide(FULL_FIELD, side));
            }
        }

        warnings.addAll(recognition.warnings());
        VadsAddressValidator.Validation validation = validator.validate(recognition);
        warnings.addAll(validation.warnings());
        warnings.addAll(ComponentValueGate.inspectAll(validation.components(), rules));
        RecognitionResult enriched = new RecognitionResult(validation.components(), recognition.unresolved(),
                recognition.warnings());
        // Partial detail must not include unresolved spans in the string used for partialNormalized.
        RecognitionResult forPartial = new RecognitionResult(validation.components(), List.of(),
                recognition.warnings());
        VadsAddressFormatter.Formatted formatted = formatter.format(enriched, selected);
        VadsAddressFormatter.Formatted partialFormatted = formatter.format(forPartial, selected);
        if (validation.status() == NormalizationStatus.NORMALIZED) {
            warnings.replaceAll(w -> isParentheticalNote(w) ? w.withoutBlocking() : w);
        }
        NormalizationStatus status = StatusEvaluator.evaluate(validation.status(), warnings);

        List<String> legacy = new ArrayList<>();
        for (AdminMention m : mentions) {
            if (m.status() == MentionStatus.LEGACY) legacy.add(m.text());
        }
        List<RuleTraceEvent> ruleTrace = buildRuleTrace(detail, mentions, enriched, validation, warnings);
        ruleTrace = withFinalStatus(ruleTrace, status);
        String trustedDetail = validation.components().isEmpty() ? null : partialFormatted.detailAddress();
        String trustedFull = validation.components().isEmpty() ? null : partialFormatted.fullAddress();
        return new NormalizationResult(
                detailAddress,
                fullAddress,
                formatted.detailAddress(),
                formatted.fullAddress(),
                trustedDetail,
                trustedFull,
                status,
                formatted.components(),
                formatted.unresolved(),
                List.copyOf(warnings),
                selected,
                List.copyOf(mentions),
                legacy.isEmpty() ? NormalizationResult.NOT_REQUIRED : NormalizationResult.CONVERTED_BY_WARD_CODE,
                legacy.isEmpty() ? null : String.join(", ", legacy),
                ruleTrace,
                detail.removedContent(),
                List.copyOf(sideContents));
    }

    private static void addInstructionRemoved(List<VadsWarning> warnings, Set<String> seen, String field,
                                              SanitizedInput input) {
        for (RemovedContent removed : input.removedContent()) {
            if (!"INSTRUCTION_NOISE_REMOVED".equals(removed.reason())) continue;
            if (!seen.add(VadsText.foldKey(removed.text()))) continue;
            warnings.add(VadsWarning.of(WarningCode.INSTRUCTION_NOISE_REMOVED, field, removed.text()));
        }
    }

    /** Parenthetical notes may stay as warnings; instruction tails still block NORMALIZED. */
    private static boolean isParentheticalNote(VadsWarning warning) {
        if (warning.code() != WarningCode.NON_ADDRESS_CONTENT) return false;
        String reason = warning.reason();
        return reason == null || !reason.startsWith("Chỉ dẫn");
    }

    private static VadsWarning nonAddressFromSide(String field, SideContent side) {
        String reason = switch (side.kind()) {
            case OPERATIONAL_NOTE -> "Nội dung là ghi chú vận hành / thời gian, không phải thành phần định danh vị trí.";
            case ACCESS_INFORMATION -> "Cụm chỉ dẫn tiếp cận không được dùng để cấu thành địa chỉ chính.";
            case LANDMARK_RELATION -> "Quan hệ mốc địa danh / chỉ dẫn tương đối không thuộc cấu trúc địa chỉ chuẩn.";
            case ALTERNATE_ADDRESS -> "Địa chỉ thay thế trong ngoặc không được nhập phẳng vào địa chỉ chính.";
            case FORMER_ADDRESS -> "Thông tin địa chỉ cũ / mới không được trộn vào địa chỉ chính.";
            case ALIAS, UNKNOWN_NOTE -> "Nội dung phụ không thuộc taxonomy địa chỉ chuẩn.";
        };
        return VadsWarning.nonAddress(field, side.text(), reason);
    }

    private static List<RuleTraceEvent> withFinalStatus(List<RuleTraceEvent> trace, NormalizationStatus status) {
        List<RuleTraceEvent> out = new ArrayList<>(trace.size());
        for (RuleTraceEvent e : trace) {
            if (RuleIds.VAL_STATUS.equals(e.ruleId())) {
                out.add(RuleTraceEvent.of(RuleIds.VAL_STATUS, "validate", "accept", status.name()));
            } else {
                out.add(e);
            }
        }
        return List.copyOf(out);
    }

    /** Synthesize a Phase-1 audit trail from existing sanitize / recognize / validate artefacts. */
    private static List<RuleTraceEvent> buildRuleTrace(SanitizedInput detail, List<AdminMention> mentions,
                                                       RecognitionResult recognition,
                                                       VadsAddressValidator.Validation validation,
                                                       List<VadsWarning> warnings) {
        List<RuleTraceEvent> trace = new ArrayList<>();
        for (String note : detail.strippedNotes()) {
            trace.add(RuleTraceEvent.of(RuleIds.SAN_PAREN_STRIP, "sanitize", "strip", note));
        }
        for (String noise : detail.strippedNoise()) {
            trace.add(RuleTraceEvent.of(RuleIds.SAN_NOISE_STRIP, "sanitize", "strip", noise));
        }
        for (AdminMention m : mentions) {
            if (m.field() == null || !DETAIL_FIELD.equals(m.field())) continue;
            trace.add(RuleTraceEvent.span(RuleIds.SAN_ADMIN_STRIP, "sanitize", "strip", m.rawStart(), m.rawEnd(),
                    m.status().name() + ": " + m.text()));
        }
        for (RecognizedComponent c : recognition.components()) {
            String ruleId = switch (c.source()) {
                case KEYWORD -> RuleIds.REC_KEYWORD;
                case ABBREVIATION -> RuleIds.REC_ABBREVIATION;
                case PATTERN -> RuleIds.REC_PATTERN;
                case CONTEXT_INFERENCE -> RuleIds.REC_CONTEXT;
                case ADMIN_REFERENCE -> RuleIds.REC_ADMIN;
            };
            trace.add(RuleTraceEvent.span(ruleId, "recognize", "accept", c.rawStart(), c.rawEnd(),
                    c.type().name() + "=" + c.value()));
        }
        for (UnresolvedComponent u : recognition.unresolved()) {
            trace.add(RuleTraceEvent.span(RuleIds.REC_UNRESOLVED, "recognize", "unresolved", u.rawStart(), u.rawEnd(),
                    u.text()));
        }
        for (VadsWarning w : warnings) {
            if (w.code() == WarningCode.SLASH_STRUCTURE_UNRESOLVED) {
                trace.add(RuleTraceEvent.of(RuleIds.VAL_SLASH_UNRESOLVED, "validate", "flag", w.text()));
            } else if (w.code() == WarningCode.DUPLICATE_COMPONENT) {
                trace.add(RuleTraceEvent.of(RuleIds.VAL_DUPLICATE, "validate", "flag", w.message()));
            }
        }
        trace.add(RuleTraceEvent.of(RuleIds.VAL_STATUS, "validate", "accept", validation.status().name()));
        return List.copyOf(trace);
    }

    private SanitizedInput sanitize(String raw, SelectedAdministrativeUnit selected, String field) {
        PreprocessedText text = preprocessor.process(raw);
        List<Token> tokens = tokenizer.tokenize(text);
        return sanitizer.sanitize(text, tokens, selected, field);
    }

    private static VadsWarning mentionWarning(AdminMention m) {
        WarningCode code = switch (m.status()) {
            case MATCHES_SELECTED -> WarningCode.REDUNDANT_ADMIN_REMOVED;
            case LEGACY -> WarningCode.LEGACY_ADMIN_DETECTED;
            case CONFLICT -> WarningCode.ADMIN_INPUT_CONFLICT;
            case UNKNOWN -> WarningCode.ADMIN_MAPPING_UNRESOLVED;
        };
        return VadsWarning.of(code, m.field(), m.text());
    }
}
