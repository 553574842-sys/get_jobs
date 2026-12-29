package com.getjobs.application.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;

class ResumeSwissTest {
    private final ResumePdfService.Layout layout = new ResumePdfService.Layout("editorial-e01", 10.5, 1.65);

    @Test void reappliesSavedLayoutWithoutChangingTheResume(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        var db = new org.sqlite.SQLiteDataSource();
        db.setUrl("jdbc:sqlite:" + dir.resolve("sample.db"));
        var ai = org.mockito.Mockito.mock(AiService.class);
        var service = new ResumeService(db, ai);
        service.initialize();
        var doc = service.create("Sample", "Example | Editor\n## Experience\nOriginal text");
        service.saveLayout(doc.id(), layout);
        var reopened = new ResumeService(db, ai);
        reopened.initialize();
        assertEquals(layout, reopened.layout(doc.id()));
        assertEquals(doc.content(), reopened.document(doc.id()).content());
    }

    @Test void keepsEscapedContentMissingFieldsAndOrder() {
        String source = "示例｜技术编辑\neditor@example.test\n## 工作经历\n"
                + "### R&D | 编辑 | 2023–2025\n• 核对 <script> 和 $1。\n"
                + "## 教育经历\n示例高校\n## Projects\n### First | API | 2025\n"
                + "Source: https://example.test/a?b=1&c=2\n## Skills\nSQL\n## Languages\nEnglish";
        String html = ResumePdfService.html("Example", source, layout);
        assertTrue(html.contains("class=role>技术编辑"));
        assertTrue(html.contains("<time>2023–2025</time>编辑"));
        assertTrue(html.contains("R&amp;D"));
        assertTrue(html.contains("&lt;script&gt; 和 $1"));
        assertTrue(html.contains("href=\"https://example.test/a?b=1&amp;c=2\""));
        assertTrue(html.indexOf("示例高校") < html.indexOf("First"));
        assertTrue(html.contains("class=supplement"));
        assertFalse(html.contains("<img "));
        String other = ResumePdfService.html("Other", "Another Candidate\n## Projects\n### Solo\nOwn project", layout);
        assertTrue(other.contains("class=wide-name>Another Candidate"));
        assertTrue(other.contains("Own project"));
        assertFalse(other.contains("editor@example.test"));
        assertFalse(other.contains("<time>"));
    }

    @Test void preservesWebLinksAndOptionalPhoto() throws Exception {
        var withPhoto = new ResumePdfService.Layout(layout.template(), 11, 1.5, ResumeImageTemplatesTest.photo());
        String html = new ResumePdfService().webPage("Test", "Example\n## Projects\n### Alpha | Demo | 2024\n"
                + "[Case](https://example.test/story)", withPhoto, "/edit", "/download");
        assertTrue(html.contains("class=resume-photo"));
        assertTrue(html.contains("href=\"https://example.test/story\" rel=\"noreferrer\">Case</a>"));
        assertFalse(html.contains("href=\"<a"));
    }

    @Test @EnabledIfEnvironmentVariable(named="GETJOBS_BROWSER_TEST", matches="1")
    void naturalPaginationKeepsLongEntryAndLastSection() throws Exception {
        var service = new ResumePdfService();
        String start = "Example Name | Analyst\n## Experience\n### Employer | Analyst | 2025\n";
        assertEquals(1, service.pageCount(service.render("Short", start + "Short entry.", layout)));
        try (var pdf = Loader.loadPDF(service.render("Long", start
                + "• Verified a result with source material and recorded the outcome.\n".repeat(115)
                + "## Skills\nENDPROBE", layout))) {
            assertTrue(pdf.getNumberOfPages() > 1);
            String body = new PDFTextStripper().getText(pdf).replaceAll("\\s+", "");
            assertEquals(115, body.split("Verified", -1).length - 1);
            assertTrue(body.contains("ENDPROBE"));
        }
    }
}
