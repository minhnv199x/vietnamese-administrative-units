package vn.pmtn.vnadmin.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

class TextNormalizerTest {

    @Test
    void replaceFromRight_onAccented_usesNormalizedMatchNotBorrowedIndex() {
        String searchText = "duong15,phuongx,huyenabc,tinhxyzTMP_HIDDEN_KEYWORD";
        String forText = "đường15,phườngx,huyệnabc,tỉnhxyzphườngthuậnhòa";
        String keyword = "huyenabc";

        String result = assertDoesNotThrow(() ->
                TextNormalizer.replaceFromRight(searchText, keyword, "", forText));

        assertEquals("đường15,phườngx,,tỉnhxyzphườngthuậnhòa", result);
    }

    @Test
    void replaceFromRight_alignedAccented_removesParallelSpan() {
        String key = "a,huyenabc,b";
        String accented = "a,huyệnabc,b";

        assertEquals("a,,b", TextNormalizer.replaceFromRight(key, "huyenabc", "", accented));
        assertEquals("a,,b", TextNormalizer.replaceFromRight(key, "huyenabc", ""));
    }
}
