package vn.pmtn.vnadmin.normalization.rules;

import java.util.List;
import vn.pmtn.vnadmin.normalization.text.TextForm;

/** A component keyword with all defaults resolved. */
public record KeywordRule(
        ComponentType type,
        String text,
        List<TextForm> tokens,
        String label,
        ValueKind valueKind,
        FoldMatch foldMatch,
        boolean segmentStartOnly,
        boolean prefixAllowed,
        boolean suffixAllowed,
        boolean preserveKeywordText) {

    public String signature() {
        StringBuilder sb = new StringBuilder();
        for (TextForm t : tokens) sb.append(t.signature()).append(' ');
        return sb.toString().trim();
    }
}
