package vn.pmtn.vnadmin.normalization.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.api.Test;

class VadsTextPreprocessorTest {

    private final VadsTextPreprocessor preprocessor = new VadsTextPreprocessor();
    private final VadsTokenizer tokenizer = new VadsTokenizer();

    @Test
    void collapsesWhitespaceAndTrimsTrailingSeparators() {
        PreprocessedText t = preprocessor.process("  Số 12 \t ngõ   95 ,\u00A0Nguyễn Trãi ,; ");
        assertEquals("Số 12 ngõ 95 , Nguyễn Trãi", t.text());
    }

    @Test
    void keepsIdentifierPunctuationAndLeadingZeros() {
        PreprocessedText t = preprocessor.process("192/12/223, 20-1, 12.5A, Lô 04.10, 007B");
        assertEquals("192/12/223, 20-1, 12.5A, Lô 04.10, 007B", t.text());
    }

    @Test
    void composesDecomposedVietnameseAndMapsOffsetsToRaw() {
        String raw = "  " + Normalizer.normalize("Nguyễn Trãi", Normalizer.Form.NFD);
        PreprocessedText t = preprocessor.process(raw);
        assertEquals("Nguyễn Trãi", t.text());
        assertEquals(raw.trim(), t.rawSlice(0, t.text().length()));
        assertEquals(2, t.rawStart(0));
        assertEquals(raw.length(), t.rawEnd(t.text().length()));
    }

    @Test
    void tokenSpansPointIntoRawInput() {
        String raw = "Căn  hộ 2515A,Toà   Gemek 2";
        PreprocessedText t = preprocessor.process(raw);
        List<Token> tokens = tokenizer.tokenize(t);
        Token gemek = tokens.stream().filter(x -> x.text().equals("Gemek")).findFirst().orElseThrow();
        assertEquals("Gemek", raw.substring(t.rawStart(gemek.start()), t.rawEnd(gemek.end())));
        assertTrue(tokens.stream().anyMatch(Token::separator));
    }

    @Test
    void splitsLetterDotPrefixButNotNumbers() {
        List<Token> tokens = tokenizer.tokenize(preprocessor.process("P.302 TP.HCM 12.5A Ng.12"));
        assertEquals(List.of("P.", "302", "TP.", "HCM", "12.5A", "Ng.", "12"),
                tokens.stream().map(Token::text).toList());
        assertTrue(tokens.get(0).dotted());
        assertEquals("P", tokens.get(0).bare());
        assertFalse(tokens.get(4).dotted());
    }

    @Test
    void parenthesesAreSeparators() {
        List<Token> tokens = tokenizer.tokenize(preprocessor.process("Toà A (cạnh chợ)"));
        assertEquals(List.of("Toà", "A", "(", "cạnh", "chợ", ")"), tokens.stream().map(Token::text).toList());
        assertTrue(tokens.get(2).separator());
    }

    @Test
    void gluedHouseMarkersAndKeywordHyphensSplitWhileCodesStay() {
        assertEquals(List.of("SỐ", "9", "NGÕ", "17-17/2"),
                tokenizer.tokenize(preprocessor.process("SỐ9 NGÕ17-17/2")).stream().map(Token::text).toList());
        assertEquals(List.of("SN", "9"),
                tokenizer.tokenize(preprocessor.process("SN9")).stream().map(Token::text).toList());
        assertEquals(List.of("20-1", "12.5A", "N17-2"),
                tokenizer.tokenize(preprocessor.process("20-1 12.5A N17-2")).stream().map(Token::text).toList());
        List<Token> hyphen = tokenizer.tokenize(preprocessor.process("GLOBAL-NGÕ"));
        assertEquals("GLOBAL", hyphen.get(0).text());
        assertTrue(hyphen.stream().anyMatch(t -> t.separator() && "-".equals(t.text())));
        assertEquals("NGÕ", hyphen.get(hyphen.size() - 1).text());
    }
}
