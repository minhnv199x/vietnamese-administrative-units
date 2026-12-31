package vn.pmtn.vnadmin.normalization.text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.rules.AbbreviationRule;
import vn.pmtn.vnadmin.normalization.rules.AdminPrefixRule;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

/**
 * Splits preprocessed text into words and separators ({@code , ; | ( )}) while keeping character spans.
 * {@code -} / {@code _} become weak separators next to address keywords; glued markers such as {@code SỐ9}
 * and {@code NGÕ17} are split before recognition.
 */
public class VadsTokenizer {

    private static final Pattern LETTER_DOT_PREFIX = Pattern.compile("^(\\p{L}{1,3}\\.)(\\S+)$");

    private final List<String> boundaryFolds;

    public VadsTokenizer() {
        this(VadsRuleLoader.loadDefault());
    }

    public VadsTokenizer(VadsRules rules) {
        this.boundaryFolds = boundaryFolds(rules);
    }

    public List<Token> tokenize(PreprocessedText preprocessed) {
        String text = preprocessed.text();
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == ' ') {
                i++;
            } else if (isSeparator(c)) {
                tokens.add(Token.separator(String.valueOf(c), i, i + 1));
                i++;
            } else {
                int j = i;
                while (j < text.length() && text.charAt(j) != ' ' && !isSeparator(text.charAt(j))) j++;
                String word = text.substring(i, j);
                if (word.length() > 1 && word.endsWith("-")
                        && text.regionMatches(true, j, " đến cổng thì gọi kh", 0, " đến cổng thì gọi kh".length())) {
                    addWord(tokens, word.substring(0, word.length() - 1), i);
                    tokens.add(Token.separator("-", j - 1, j));
                } else if (isStandaloneDash(word)) {
                    tokens.add(Token.separator(word, i, j));
                } else {
                    addWord(tokens, stripTrailingNumberHyphen(word), i);
                }
                i = j;
            }
        }
        return tokens;
    }

    /** "P.302" → "P." + "302", "TP.HCM" → "TP." + "HCM"; "12.5A" stays whole. */
    private void addWord(List<Token> tokens, String word, int start) {
        Matcher m = LETTER_DOT_PREFIX.matcher(word);
        if (m.matches() && !m.group(2).startsWith(".")) {
            int split = m.group(1).length();
            tokens.add(Token.word(word.substring(0, split), start, start + split));
            addSplitWord(tokens, word.substring(split), start + split);
            return;
        }
        addSplitWord(tokens, word, start);
    }

    private void addSplitWord(List<Token> tokens, String word, int start) {
        List<int[]> parts = splitBoundaries(word);
        if (parts.size() == 1 && parts.get(0)[0] == 0 && parts.get(0)[1] == word.length() && parts.get(0)[2] == 0) {
            tokens.add(Token.word(word, start, start + word.length()));
            return;
        }
        for (int[] part : parts) {
            if (part[2] == 1) {
                tokens.add(Token.separator(word.substring(part[0], part[1]), start + part[0], start + part[1]));
            } else if (part[1] > part[0]) {
                tokens.add(Token.word(word.substring(part[0], part[1]), start + part[0], start + part[1]));
            }
        }
    }

    /**
     * Pieces of {@code word}: {@code [start, end, kind]} where kind 0 is a word and kind 1 is a weak separator.
     * Returns a single word piece when nothing should split.
     */
    private List<int[]> splitBoundaries(String word) {
        List<int[]> parts = new ArrayList<>();
        int i = 0;
        int pieceStart = 0;
        boolean splitAny = false;
        while (i < word.length()) {
            int keywordLen = gluedKeywordLength(word, i);
            if (keywordLen > 0 && (i == 0 || isDigit(word.charAt(i - 1)) || isWeakSep(word.charAt(i - 1)))) {
                if (i > pieceStart) parts.add(new int[] {pieceStart, i, 0});
                parts.add(new int[] {i, i + keywordLen, 0});
                i += keywordLen;
                pieceStart = i;
                splitAny = true;
                continue;
            }
            if (isWeakSep(word.charAt(i)) && i > 0 && i + 1 < word.length()
                    && weakHyphenBoundary(word, i)) {
                if (i > pieceStart) parts.add(new int[] {pieceStart, i, 0});
                parts.add(new int[] {i, i + 1, 1});
                i++;
                pieceStart = i;
                splitAny = true;
                continue;
            }
            i++;
        }
        if (!splitAny) return List.of(new int[] {0, word.length(), 0});
        if (pieceStart < word.length()) parts.add(new int[] {pieceStart, word.length(), 0});
        return parts;
    }

    private boolean weakHyphenBoundary(String word, int sep) {
        String left = lastPiece(word.substring(0, sep));
        String right = firstPiece(word.substring(sep + 1));
        return isBoundaryPiece(left) || isBoundaryPiece(right);
    }

    private boolean isBoundaryPiece(String piece) {
        if (piece.isEmpty()) return false;
        String fold = VadsText.fold(piece);
        for (String keyword : boundaryFolds) {
            if (fold.equals(keyword)) return true;
        }
        return false;
    }

    private static String lastPiece(String text) {
        int i = text.length() - 1;
        while (i >= 0 && !isWeakSep(text.charAt(i))) i--;
        return text.substring(i + 1);
    }

    private static String firstPiece(String text) {
        int i = 0;
        while (i < text.length() && !isWeakSep(text.charAt(i))) i++;
        return text.substring(0, i);
    }

    private int gluedKeywordLength(String word, int at) {
        if (at >= word.length() || !Character.isLetter(word.charAt(at))) return 0;
        String fold = VadsText.fold(word.substring(at));
        for (String keyword : boundaryFolds) {
            if (fold.length() > keyword.length() && fold.startsWith(keyword)
                    && Character.isDigit(fold.charAt(keyword.length()))) {
                return keyword.length();
            }
        }
        return 0;
    }

    private static boolean isWeakSep(char c) {
        return c == '-' || c == '_' || c == '–' || c == '—';
    }

    private static boolean isDigit(char c) {
        return Character.isDigit(c);
    }

    private static boolean isSeparator(char c) {
        return c == ',' || c == ';' || c == '|' || c == '(' || c == ')';
    }

    /** {@code " - "} / {@code " _ "} become component separators; {@code 12-15} stays one token. */
    private static boolean isStandaloneDash(String word) {
        return word.length() == 1 && isWeakSep(word.charAt(0));
    }

    /** {@code 19-} / {@code 72-} drop the trailing hyphen; {@code 12-15} and {@code BT-1A} stay intact. */
    private static String stripTrailingNumberHyphen(String word) {
        if (word.length() < 2) return word;
        char last = word.charAt(word.length() - 1);
        if (!isWeakSep(last)) return word;
        String body = word.substring(0, word.length() - 1);
        if (!VadsText.containsDigit(body)) return word;
        return body;
    }

    private static List<String> boundaryFolds(VadsRules rules) {
        Set<String> folds = new LinkedHashSet<>();
        for (KeywordRule keyword : rules.keywords()) {
            if (keyword.tokens().size() == 1) {
                String fold = keyword.tokens().get(0).fold();
                if (fold.length() >= 2) folds.add(fold);
            }
        }
        for (AbbreviationRule abbr : rules.abbreviations()) {
            if ("sn".equals(abbr.form().fold()) || "ng".equals(abbr.form().fold())) {
                folds.add(abbr.form().fold());
            }
        }
        for (AdminPrefixRule prefix : rules.adminPrefixes()) {
            if (!prefix.abbreviated() && prefix.tokens().size() == 1) {
                String fold = prefix.tokens().get(0).fold();
                if (fold.length() >= 2) folds.add(fold);
            }
        }
        List<String> sorted = new ArrayList<>(folds);
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        return List.copyOf(sorted);
    }
}
