package com.clearblue.novelreader;

import static org.junit.Assert.*;

import org.junit.Test;

public class TxtParagraphTest {
    @Test public void chineseLinesBecomeSeparateParagraphs() {
        String in = "第一章 开始\n第一段话。\n第二段话！\n“第三段。”\n第四段没有句号";
        String out = Txt.normalizeParagraphs(in, "zh");
        assertTrue(out.contains("第一段话。\n\n第二段话！"));
        assertTrue(out.contains("第二段话！\n\n“第三段。”"));
        assertTrue(out.contains("第一章 开始\n\n第一段话。"));
        assertFalse(out.contains("\n\n\n"));
    }

    @Test public void chineseWrappedLineIsJoined() {
        String in = "他抬头看见远处的灯，\n又低头继续赶路。\n下一段开始。";
        String out = Txt.normalizeParagraphs(in, "zh");
        assertTrue(out.contains("他抬头看见远处的灯，又低头继续赶路。"));
        assertTrue(out.contains("又低头继续赶路。\n\n下一段开始。"));
    }

    @Test public void englishWrapsAreJoinedButBlankLinesStayParagraphs() {
        String in = "This is a line\nthat wraps in the middle.\n\nSecond paragraph.";
        String out = Txt.normalizeParagraphs(in, "en");
        assertEquals("This is a line that wraps in the middle.\n\nSecond paragraph.", out);
    }

    @Test public void giantBlockSplitsAtSentenceEndsOnly() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 40; i++) sb.append("这是第").append(i).append("句话，用来检查超长正文不会一直挤成一块。");
        String out = Txt.normalizeParagraphs(sb.toString(), "zh");
        String[] blocks = out.split("\n\n");
        assertTrue("long text should produce multiple paragraphs", blocks.length > 1);
        for (String b : blocks) {
            assertTrue("no paragraph is split mid-sentence", b.endsWith("。"));
            assertTrue("paragraph stays readable", b.length() <= 420);
        }
    }

    @Test public void chaptersStillSplitAfterNormalization() {
        String in = "第一章 开始\n正文一。\n第二章 继续\n正文二。";
        String out = Txt.normalizeParagraphs(in, "zh");
        assertEquals(2, Txt.split(out).size());
        assertEquals("第一章 开始", Txt.split(out).get(0).title);
    }
}
