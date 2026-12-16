package vn.pmtn.vnadmin.normalization.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Splits preprocessed text into words and separators ({@code , ; | ( )}) while keeping character spans. */
public class VadsTokenizer {

    private static final Pattern LETTER_DOT_PREFIX = Pattern.compile("^(\\p{L}{1,3}\\.)(\\S+)$");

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
                addWord(tokens, text.substring(i, j), i);
                i = j;
            }
        }
        return tokens;
    }

    /** "P.302" → "P." + "302", "TP.HCM" → "TP." + "HCM"; "12.5A" stays whole. */
    private static void addWord(List<Token> tokens, String word, int start) {
        Matcher m = LETTER_DOT_PREFIX.matcher(word);
        if (m.matches() && !m.group(2).startsWith(".")) {
            int split = m.group(1).length();
            tokens.add(Token.word(word.substring(0, split), start, start + split));
            tokens.add(Token.word(word.substring(split), start + split, start + word.length()));
            return;
        }
        tokens.add(Token.word(word, start, start + word.length()));
    }

    private static boolean isSeparator(char c) {
        return c == ',' || c == ';' || c == '|' || c == '(' || c == ')';
    }
}
