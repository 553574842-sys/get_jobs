package com.getjobs.application.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compose only the escaped HTML emitted by ResumePdfService. Keep unclassified sections intact. */
final class ResumeEditions {
    private static final Pattern SKILLS = Pattern.compile("(?i)技能|语言|skills|languages");
    private static final Pattern JOB = Pattern.compile("(?i)工作|任职|职业经历|employment|work experience");
    private static final Pattern BLOCK = Pattern.compile("<div class=item>");
    private static final String BUILDING = graphic("building");
    private static final String LAYERS = graphic("layers");
    private static final List<String> DIAGRAMS = List.of(graphic("diagram-0"), graphic("diagram-1"), graphic("diagram-2"));

    private ResumeEditions() {}

    private static String graphic(String name) {
        try (var stream = ResumeEditions.class.getResourceAsStream("/editorial/" + name + ".svg")) {
            if (stream == null) throw new IllegalStateException("Missing template graphic: " + name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Unable to load template graphic: " + name, error);
        }
    }

    static String page(String id, String header, String body, String photo, ResumeSwiss.Header extras) {
        String edition = id.substring("editorial-".length());
        String art = switch (edition) {
            case "a01" -> BUILDING;
            case "a03" -> LAYERS;
            default -> "";
        };
        String top = extras.render(ResumeSwiss.prepareTitle(header), photo, art);
        String dense = body.length() > 2800 && body.replaceAll("<[^>]+>", "").length() > 2800 ? " dense" : "";
        boolean bands = edition.equals("e01") || edition.equals("b01");
        String content = bands ? ResumeSwiss.bands(body, edition.equals("b01")) : compose(edition, body);
        return "<div class=\"resume-document editorial " + edition + (bands ? " swiss" : "") + dense
                + "\">" + top + content + "</div>";
    }

    private record Section(String title, String heading, String content) {
        boolean projects() { return ResumeSwiss.PROJECT.matcher(title).find(); }
        boolean skills() { return SKILLS.matcher(title).find(); }
        boolean job() { return JOB.matcher(title).find(); }
        String render() { return "<section>" + heading + content + "</section>"; }
    }

    private static String compose(String edition, String body) {
        var parts = new ArrayList<Section>();
        var sections = ResumeSwiss.SECTION.matcher(body);
        int end = 0;
        String intro = "";
        while (sections.find()) {
            if (sections.start() > end) intro += body.substring(end, sections.start());
            String content = ResumeSwiss.LINKS.matcher(sections.group(3)).replaceAll(m -> Matcher.quoteReplacement(
                    m.group(1) + "<a href=\"" + m.group(2) + "\" rel=\"noreferrer\">" + m.group(2) + "</a>" + m.group(3)));
            content = ResumeSwiss.ENTRY.matcher(content).replaceAll(m -> Matcher.quoteReplacement(
                    "<div class=item>" + m.group() + "</div>"));
            parts.add(new Section(sections.group(2), sections.group(1), content));
            end = sections.end();
        }
        intro += body.substring(end);
        String lead = intro.isBlank() ? "" : "<div class=lead>" + intro + "</div>";
        if (parts.isEmpty()) return lead;
        return switch (edition) {
            case "a01" -> lead + "<div class=columns>" + join(parts) + "</div>";
            case "a03" -> layers(lead, parts);
            case "c02" -> magazine(lead, parts);
            case "d02" -> numbers(lead, parts);
            default -> throw new IllegalArgumentException("Unknown edition " + edition);
        };
    }

    private static String join(List<Section> sections) {
        var html = new StringBuilder();
        sections.forEach(section -> html.append(section.render()));
        return html.toString();
    }

    private static String layers(String lead, List<Section> parts) {
        var side = new StringBuilder(lead);
        var main = new StringBuilder();
        for (var part : parts) {
            if (part.skills() || part.job() && parts.size() > 1) side.append(part.render());
            else main.append(part.render());
        }
        if (side.isEmpty() || main.isEmpty()) return lead + join(parts);
        return "<div class=layers><div>" + side + "</div><div>" + main + "</div></div>";
    }

    private static String magazine(String lead, List<Section> parts) {
        var side = new StringBuilder(lead);
        var stories = new StringBuilder();
        var features = new StringBuilder();
        var rest = new ArrayList<Section>();
        int image = 0;
        for (var part : parts) {
            if (part.projects()) {
                features.append("<section>").append(part.heading).append("<div class=features>");
                var rows = BLOCK.matcher(part.content);
                int last = 0;
                while (rows.find()) {
                    features.append(part.content, last, rows.end()).append("<figure>")
                            .append(DIAGRAMS.get(image++ % DIAGRAMS.size())).append("</figure>");
                    last = rows.end();
                }
                features.append(part.content.substring(last)).append("</div></section>");
            } else if (part.skills()) side.append(part.render());
            else if (part.job()) stories.append(part.render());
            else rest.add(part);
        }
        String opening = side.isEmpty() || stories.isEmpty() ? side.toString() + stories
                : "<div class=opening><div>" + side + "</div><div>" + stories + "</div></div>";
        return opening + features + "<div class=columns>" + join(rest) + "</div>";
    }

    // A count of actual entries has a verifiable unit even when no business metrics are supplied.
    private static String numbers(String lead, List<Section> parts) {
        var out = new StringBuilder(lead);
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            if (ResumeSwiss.SHORT.matcher(part.title).find()) {
                var start = i;
                while (i+1 < parts.size() && ResumeSwiss.SHORT.matcher(parts.get(i+1).title).find()) i++;
                out.append("<div class=closing>").append(join(parts.subList(start, i+1))).append("</div>");
                continue;
            }
            long count = BLOCK.matcher(part.content).results().count();
            if ((part.job() || part.projects()) && count > 0) {
                out.append("<div class=spread><div class=numeral><b>").append(count)
                        .append("</b>").append(part.projects() ? "个项目" : "段工作经历")
                        .append("</div>").append(part.render()).append("</div>");
            } else if (count > 1) {
                out.append("<section>").append(part.heading).append("<div class=columns>")
                        .append(part.content).append("</div></section>");
            } else out.append(part.render());
        }
        return out.toString();
    }
}
