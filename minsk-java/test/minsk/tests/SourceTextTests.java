package minsk.tests;

import static minsk.tests.Assert.assertEquals;

import minsk.codeanalysis.text.SourceText;

final class SourceTextTests {
    @Test
    void sourceTextIncludesLastLine() {
        assertEquals(1, SourceText.from(".").lines().size());
        assertEquals(2, SourceText.from(".\r\n").lines().size());
        assertEquals(3, SourceText.from(".\r\n\r\n").lines().size());
    }
}
