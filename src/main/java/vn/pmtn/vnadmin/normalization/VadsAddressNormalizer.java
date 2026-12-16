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
    private final VadsTokenizer tokenizer = new VadsTokenizer();
    private final AdministrativeSuffixSanitizer sanitizer;
    private final VadsAddressSegmenter segmenter;
    private final VadsComponentRecognizer recognizer;
    private final VadsAddressValidator validator = new VadsAddressValidator();
    private final VadsAddressFormatter formatter;

    public VadsAddressNormalizer(VadsRules rules, AdministrativeNameIndex index) {
        KeywordScanner scanner = new KeywordScanner(rules);
        this.sanitizer = new AdministrativeSuffixSanitizer(rules, scanner, index);
        this.segmenter = new VadsAddressSegmenter(rules, scanner);
        this.recognizer = new VadsComponentRecognizer(rules, scanner);
        this.formatter = new VadsAddressFormatter(rules);
    }

    public NormalizationResult normalize(String detailAddress, String fullAddress, SelectedAdministrativeUnit selected) {
        SanitizedInput detail = sanitize(detailAddress, selected, DETAIL_FIELD);
        List<Segment> segments = segmenter.segment(detail.tokens(), detail.removed());
        RecognitionResult recognition = recognizer.recognize(detail.text(), detail.tokens(), segments,
                selected.provinceCode());

        List<VadsWarning> warnings = new ArrayList<>();
        List<AdminMention> mentions = new ArrayList<>(detail.mentions());
        Set<String> seen = new HashSet<>();
        for (AdminMention m : detail.mentions()) {
            warnings.add(mentionWarning(m));
            seen.add(VadsText.foldKey(m.text()));
        }
        for (String note : detail.strippedNotes()) {
            warnings.add(VadsWarning.of(WarningCode.PARENTHETICAL_NOTE_REMOVED, DETAIL_FIELD, note));
        }
        for (String noise : detail.strippedNoise()) {
            warnings.add(VadsWarning.of(WarningCode.INSTRUCTION_NOISE_REMOVED, DETAIL_FIELD, noise));
        }

        if (fullAddress != null && !fullAddress.isBlank()) {
            SanitizedInput full = sanitize(fullAddress, selected, FULL_FIELD);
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
                warnings.add(VadsWarning.of(WarningCode.PARENTHETICAL_NOTE_REMOVED, FULL_FIELD, note));
            }
            for (String noise : full.strippedNoise()) {
                if (!seen.add(VadsText.foldKey(noise))) continue;
                warnings.add(VadsWarning.of(WarningCode.INSTRUCTION_NOISE_REMOVED, FULL_FIELD, noise));
            }
        }

        warnings.addAll(recognition.warnings());
        VadsAddressValidator.Validation validation = validator.validate(recognition);
        warnings.addAll(validation.warnings());
        RecognitionResult enriched = new RecognitionResult(validation.components(), recognition.unresolved(),
                recognition.warnings());
        VadsAddressFormatter.Formatted formatted = formatter.format(enriched, selected);

        List<String> legacy = new ArrayList<>();
        for (AdminMention m : mentions) {
            if (m.status() == MentionStatus.LEGACY) legacy.add(m.text());
        }
        return new NormalizationResult(
                detailAddress,
                fullAddress,
                formatted.detailAddress(),
                formatted.fullAddress(),
                validation.status(),
                formatted.components(),
                formatted.unresolved(),
                List.copyOf(warnings),
                selected,
                List.copyOf(mentions),
                legacy.isEmpty() ? NormalizationResult.NOT_REQUIRED : NormalizationResult.CONVERTED_BY_WARD_CODE,
                legacy.isEmpty() ? null : String.join(", ", legacy));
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
