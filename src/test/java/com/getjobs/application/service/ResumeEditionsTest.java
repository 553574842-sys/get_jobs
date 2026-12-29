package com.getjobs.application.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResumeEditionsTest {
    private static final String SAMPLE = """
            示例｜信息设计师
            sample@example.org
            ## 工作经历
            ### Studio | Editor | 2025
            • Checked <notes> & sources.
            ## 实习经历
            ### Workshop | Intern | 2024
            • Index checked.
            ## 项目经历
            ### Museum | Maps | 2023
            • Legend verified.
            ## 专业技能
            Typesetting
            """;

    @Test void sixLayoutsUseCurrentContentAndDistinctStructures() {
        var cues = Map.of("a01", "class=columns", "a03", "class=layers", "b01", "b01 swiss",
                "c02", "<figure><svg", "d02", "class=numeral><b>1</b>个项目", "e01", "e01 swiss");
        cues.forEach((code, cue) -> {
            var layout = new ResumePdfService.Layout("editorial-" + code, 10.5, 1.65);
            var html = ResumePdfService.html("Sample", SAMPLE, layout);
            assertTrue(html.contains("resume-document editorial " + code), code);
            assertTrue(html.contains(cue), code);
            assertTrue(html.contains("<header class=classic>"), code);
            for (String token : new String[]{"Studio", "Workshop", "Museum", "Typesetting", "&lt;notes&gt; &amp; sources"}) {
                assertEquals(2, html.split(token, -1).length, code + " " + token);
            }
            var other = ResumePdfService.html("Next", "Other\n## Skills\nDrawing", layout);
            assertTrue(other.contains("Drawing"));
            assertFalse(other.contains("sample@example.org"));
            assertFalse(other.contains("class=numeral>"));
        });
    }

    @Test void compactHeaderKeepsTheAddressAndOnlyAChineseCaption() {
        var layout = new ResumePdfService.Layout("editorial-e01", 10.5, 1.65);
        String url = "https://example.org/work?a=1&b=2";
        String text = "示例｜编辑\n能力矩阵：排版、校对 | 阅读、写作\n作品集：" + url + "\n## Skills\nTypesetting";
        var html = ResumePdfService.html("Sample", text, layout);
        assertTrue(html.contains("<header class=compact-head>"));
        assertTrue(html.contains("<div class=abilities><div><span>排版</span><span>校对</span></div>"));
        assertEquals(3, html.split("href=\"https://example.org/work\\?a=1&amp;b=2\"", -1).length);
        assertTrue(html.contains("</svg>作品集</a>"));
        assertTrue(html.contains(">https://example.org/work?a=1&amp;b=2</a>"));
        var longLink = ResumePdfService.html("Long", text.replace(url, url + "x".repeat(270)), layout);
        assertTrue(longLink.contains("<a class=address"));
        assertFalse(longLink.contains("<a class=portfolio"));
        var invalid = ResumePdfService.html("Invalid", "示例\n作品集：javascript:alert(1)\n能力矩阵：一、二、三、四\n## Skills\nText", layout);
        assertFalse(invalid.contains("<a class=portfolio"));
        assertFalse(invalid.contains("<div class=abilities>"));
        assertTrue(invalid.contains("能力矩阵：一、二、三、四"));
        assertTrue(invalid.contains("作品集：javascript:alert(1)"));
    }
}
