package com.getjobs.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class ResumeAtlasTest {
    @Test void persistAtlasLayouts(@org.junit.jupiter.api.io.TempDir Path directory) {
        var db = new org.sqlite.SQLiteDataSource();
        db.setUrl("jdbc:sqlite:" + directory.resolve("atlas.db"));
        var service = new ResumeService(db, org.mockito.Mockito.mock(AiService.class));
        service.initialize();
        var doc = service.create("Atlas", "Test candidate\n## Experience\nOriginal text");
        for (var t : ResumeTemplates.all()) {
            if (!t.id().startsWith("atlas-")) continue;
            for (String suffix : java.util.List.of("", "~18344e~serif~14~right~band~num")) {
                var layout = new ResumePdfService.Layout(t.id() + suffix, 11, 1.5);
                service.saveLayout(doc.id(), layout);
                assertEquals(layout, service.layout(doc.id()));
            }
        }
        assertEquals(doc.content(), service.document(doc.id()).content());
    }

    @Test void atlasStructuresAndFieldBoundaries() throws Exception {
        var signatures = new HashSet<String>();
        for (var template : ResumeTemplates.all()) {
            var d = ResumeAtlas.find(template.id());
            if (d == null) continue;
            assertTrue(signatures.add(String.join("/", d.layout(), d.mast(), d.section(),
                    d.entry(), d.detail(), d.badge(), d.trim())), d.id());
            var layout = new ResumePdfService.Layout(d.id(), 10, 1.4, ResumeImageTemplatesTest.photo());
            String body = ResumePdfService.html("Test", "Candidate｜Product Manager\n## 工作经历\n"
                    + "### Team | R&D | 2024–2025\n• 原样保留 <example> $42\n## 专业技能\nSQL", layout);
            assertTrue(body.contains("class=role>Product Manager") && body.contains("class=position>R&amp;D")
                    && body.contains("2024–2025") && body.contains("SQL") && body.contains("photo-" + d.badge())
                    && body.contains("&lt;example&gt; $42"), d.id());
        }
        assertEquals(280,signatures.size());
    }


    @Test void independentTracksFollowReference() {
        String body = "<p>Overview</p><section class=resume-section><h2>工作经历</h2><p>Career</p></section>"
                + "<section class=resume-section><h2>项目</h2><p>Portfolio</p></section>"
                + "<section class=resume-section><h2>技能</h2><p>Tools</p></section>";
        var design = ResumeAtlas.find("atlas-265");
        String html = ResumeAtlas.page(design, "<h1>Name</h1>", body, null);
        assertEquals("left", design.layout());
        assertEquals(33, design.width());
        assertTrue(html.contains("divider-none"));
        int axis = html.indexOf("<main");
        assertTrue(html.indexOf("Portfolio") < axis && html.indexOf("Tools") < axis);
        assertTrue(html.indexOf("Overview") > axis && html.indexOf("Career") > axis);
        assertFalse(ResumeAtlas.page(design, "", "<p>Single</p>", null).contains("class=pair"));
        for (int id : new int[]{34,36,37,48}) {
            String pair = ResumeAtlas.page(ResumeAtlas.find("atlas-%03d".formatted(id)), "", body, null);
            assertTrue(pair.contains("divider-rule") && pair.indexOf("Overview") < pair.indexOf("class=pair"));
        }
        for (int id : new int[]{35,92,134,184,265}) {
            assertEquals("none", ResumeAtlas.find("atlas-%03d".formatted(id)).divider());
        }
        for (int id : new int[]{84,93,122,142}) {
            assertEquals("flow", ResumeAtlas.find("atlas-%03d".formatted(id)).layout());
        }
        var override = ResumeAtlas.find("atlas-265~auto~auto~auto~flow~auto~auto");
        assertFalse(ResumeAtlas.page(override, "", body, null).contains("class=pair"));
    }

    @Test void atlasDocuments() throws Exception {
        var samples = new ObjectMapper().readValue(Path.of("front/app/resume/resume-image-style-sample.json").toFile(), String[].class);
        String sample = String.join("\n", samples).replace("示例候选人", "林知远")
                .replace("示例科技团队", "示例团队").replace("知识库问答助手", "公共数据看板");
        String changed = "Alex Chen\nProduct Manager | 联系方式\n## Experience\n### Example | Product | 2025\n"
                + "• Outcome: Verified bilingual editable text and layout across multiple pages. 交付产品并完成验收。\n".repeat(38)
                + "## Skills\nTypeScript SQL\n## Projects\n### Search\n• 检查结果 ENDPROBE";
        var seen = new HashSet<String>();
        var out = Path.of("build/atlas-html");
        Files.createDirectories(out);
        for (var t : ResumeTemplates.all()) {
            if (!t.id().startsWith("atlas-")) continue;
            var html = ResumePdfService.html("示例", sample, new ResumePdfService.Layout(t.id(),10.5,1.65));
            assertTrue(seen.add(html),t.id());
            assertTrue(html.contains("林知远") && html.contains("公共数据看板"), t.id());
            var edit = ResumePdfService.html("编辑", changed, new ResumePdfService.Layout(t.id()+"~135791~serif~14~auto~auto~auto",11,1.5));
            assertTrue(edit.contains("--accent:#135791") && edit.contains("ENDPROBE") && edit.contains("font-size:11.0pt"),t.id());
            Files.writeString(out.resolve(t.id()+".html"),html);
            Files.writeString(out.resolve(t.id()+"-edit.html"),edit);
        }
        assertEquals(280,seen.size());
        assertNull(ResumeTemplates.find("atlas-001~red;url(x)~sans~14~auto~auto~auto"));
        assertNull(ResumeTemplates.find("atlas-999"));
    }
}
