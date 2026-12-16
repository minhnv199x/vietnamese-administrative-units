package vn.pmtn.vnadmin.normalization.rules;

import java.util.List;

public record ComponentRule(
        ComponentType type,
        int order,
        String label,
        ValueKind valueKind,
        boolean preserveKeywordText,
        boolean preserveValueCase,
        List<KeywordRule> keywords) {
}
