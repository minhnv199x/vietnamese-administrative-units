package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Checks that significant tokens from a KEEP parenthetical (or other protected spans) still appear
 * in recognized components, unresolved spans, or the removed-content ledger.
 */
public final class PreservationValidator {

    private static final Pattern SIGNIFICANT = Pattern.compile("[\\p{L}\\p{Nd}][\\p{L}\\p{Nd}/.\\-]{1,}", Pattern.UNICODE_CHARACTER_CLASS);

    private PreservationValidator() {}

    public record Finding(String token, String message) {}

    /**
     * @param protectedSpans raw substrings that must remain explained (e.g. parenthetical inner text)
     */
    public static List<Finding> validate(NormalizationResult result, List<String> protectedSpans) {
        String explained = explainedText(result);
        List<Finding> findings = new ArrayList<>();
        for (String span : protectedSpans) {
            if (span == null || span.isBlank()) continue;
            Matcher m = SIGNIFICANT.matcher(span);
            while (m.find()) {
                String token = m.group();
                String fold = VadsText.foldKey(token);
                if (fold.length() <= 1) continue;
                if (isNoiseToken(fold)) continue;
                if (!containsFold(explained, fold)) {
                    findings.add(new Finding(token, "significant token not preserved: " + token));
                }
            }
        }
        return findings;
    }

    private static String explainedText(NormalizationResult result) {
        StringBuilder sb = new StringBuilder();
        if (result.normalizedDetailAddress() != null) sb.append(' ').append(result.normalizedDetailAddress());
        for (UnresolvedComponent u : result.unresolved()) sb.append(' ').append(u.text());
        for (RemovedContent r : result.removedContent()) sb.append(' ').append(r.text());
        for (SideContent s : result.sideContents()) sb.append(' ').append(s.text());
        for (VadsWarning w : result.warnings()) {
            if (w.text() != null) sb.append(' ').append(w.text());
        }
        return sb.toString();
    }

    private static boolean containsFold(String haystack, String foldToken) {
        String foldHay = VadsText.foldKey(haystack);
        return foldHay.contains(foldToken);
    }

    private static boolean isNoiseToken(String fold) {
        return fold.equals("va") || fold.equals("cua") || fold.equals("tai") || fold.equals("va");
    }
}
