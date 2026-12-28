package com.getjobs.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Atlas styles are trusted bundled data. Only finite, validated overrides cross the API. */
final class ResumeAtlas {
    record Design(String id, String name, String group, String layout, String header, String heading,
                  String accent, String banner, double margin, double width, double nameSize, double gap,
                  String font, String decor, boolean solid, boolean roundPhoto, String source,
                  String mast, String section, String entry, String detail, boolean spanning,
                  String badge, String trim, String railMode, String routing, String divider, String panel, boolean railPortrait) {
        ResumeTemplates.Template template() {
            return new ResumeTemplates.Template(id, name, group, layout, header, heading, accent, banner);
        }
    }

    private static final List<Design> DESIGNS = load();
    private static final Map<String, Design> INDEX = DESIGNS.stream().collect(Collectors.toUnmodifiableMap(Design::id, d -> d));
    // Persist overrides in the existing layout key so drafts, saved versions and exports round-trip identically.
    private static final Pattern KEY = Pattern.compile(
            "(atlas-[0-9]{3})(?:~(auto|[a-fA-F0-9]{6})~(auto|sans|serif)~(auto|10|14|18)~(auto|left|right|index|flow|mix|axis|duo|form)~(auto|center|band|plain|split)~(auto|line|tab|tint|bare|num))?");
    private static final Pattern SECTION = Pattern.compile("<section class=resume-section>.*?</section>", Pattern.DOTALL);
    private static final Pattern SHORT = Pattern.compile("(?i).*(教育|学历|技能|语言|证书|荣誉|奖项|education|skills|languages|awards|certifications).*");
    private static final Pattern PROJECT = Pattern.compile("(?i)项目|作品|projects?|portfolio");
    private static final Pattern SKILL = Pattern.compile("(?i)技能|语言|skills|languages");
    private static final Pattern SCHOOL = Pattern.compile("(?i)教育|学历|education");
    private static final Pattern OTHER = Pattern.compile("(?i)课外|校园|社团|志愿|activities|volunteer|interests");
    private static final Pattern INTRO = Pattern.compile("(?i)简介|概述|个人总结|个人优势|summary|profile|objective");
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final String CSS = readCss();

    private static List<Design> load() {
        try (var in = ResumeAtlas.class.getResourceAsStream("/atlas-resume.json")) {
            return new ObjectMapper().readValue(in, new TypeReference<List<Design>>() {});
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    private static String readCss() {
        try (var in = ResumeAtlas.class.getResourceAsStream("/atlas-resume.css")) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    static List<ResumeTemplates.Template> templates() { return DESIGNS.stream().map(Design::template).toList(); }

    static Design find(String key) {
        if (key == null || !key.startsWith("atlas-")) return null;
        var m = KEY.matcher(key);
        if (!m.matches()) return null;
        var d = INDEX.get(m.group(1));
        if (d == null || m.group(2) == null) return d;
        boolean color = !m.group(2).equals("auto");
        return new Design(d.id, d.name, d.group, pick(m.group(5), d.layout), pick(m.group(6), d.header),
                pick(m.group(7), d.heading), color ? "#" + m.group(2) : d.accent, color ? "#" + m.group(2) : d.banner,
                m.group(4).equals("auto") ? d.margin : Double.parseDouble(m.group(4)), d.width, d.nameSize, d.gap,
                pick(m.group(3), d.font), d.decor, d.solid, d.roundPhoto, d.source,
                pick(m.group(6), d.mast), pick(m.group(7), d.section), d.entry, d.detail,
                d.spanning || "band".equals(m.group(6)) || "split".equals(m.group(6)), d.badge, d.trim, d.railMode,
                m.group(5).equals("auto") ? d.routing : "standard",
                m.group(5).equals("auto") ? d.divider : "none",
                m.group(5).equals("auto") ? d.panel : "soft",
                m.group(5).equals("auto") && m.group(6).equals("auto") && d.railPortrait);
    }
    private static String pick(String value, String base) { return value.equals("auto") ? base : value; }

    static String css(Design d) {
        int c = Integer.parseInt(d.banner.substring(1), 16);
        boolean light = (c >> 16) * 299 + ((c >> 8) & 255) * 587 + (c & 255) * 114 > 151000;
        return CSS + "@page{margin:" + d.margin + "mm}.atlas{--accent:" + d.accent + ";--banner:" + d.banner
                + ";--on:" + (light ? "#18212b" : "white") + ";--rail:" + d.width + "%;--tracks:" + d.width + "fr " + (100 - d.width)
                + "fr;--reverse:" + (100 - d.width) + "fr " + d.width + "fr;--name:" + d.nameSize
                + "pt;--gap:" + d.gap + "pt}";
    }

    static String page(Design d, String header, String body, String photo) {
        String portrait = photo == null ? "" : "<img class=resume-photo alt=证件照 src=\"" + photo + "\">";
        // Split identity and contact rows only at actual field boundaries, never on escaped HTML.
        header = header.replaceFirst("<h1>([^<|｜]+)[|｜]([^<]+)</h1>",
                "<h1>$1<span class=role>$2</span></h1>");
        if (header.contains("｜") || header.contains(" | ")) {
            header = header.replace("｜", "<wbr>｜").replace(" | ", "<wbr> | ");
        }
        String title = "<header class=\"resume-header" + (photo == null ? "" : " has-photo") + "\">" + header + portrait + "</header>";
        boolean side = d.layout.equals("left") || d.layout.equals("right") || d.layout.equals("duo");
        boolean mix = d.layout.equals("mix");
        String inner = title + main(body);
        if (side || mix) {
            var primary = new java.util.ArrayList<String>();
            var secondary = new StringBuilder();
            var intro = new StringBuilder();
            var footer = new StringBuilder();
            var matcher = SECTION.matcher(body);
            int end = 0;
            while (matcher.find()) {
                if (matcher.start() > end) intro.append(body, end, matcher.start());
                String part = matcher.group();
                int stop = part.indexOf("</h2>");
                String heading = stop < 0 ? "" : TAG.matcher(part.substring(0, stop)).replaceAll("");
                if (primary.isEmpty() && secondary.isEmpty() && INTRO.matcher(heading).find()) intro.append(part);
                else if ("bottomSkills".equals(d.routing) && SKILL.matcher(heading).find()) footer.append(part);
                else if (inRail(d, heading)) secondary.append(part);
                else primary.add(part);
                end = matcher.end();
            }
            if (end < body.length()) primary.add(body.substring(end));
            boolean railHeader = side && d.mast.equals("rail") && !d.spanning;
            boolean bodyHeader = side && d.mast.equals("body");
            if (mix && !primary.isEmpty()) {
                inner = title + main(intro + String.join("", primary)) + aside(secondary.toString()) + footer;
            } else if (side && !primary.isEmpty() && (!secondary.isEmpty() || railHeader)) {
                boolean separatePhoto = d.railPortrait && photo != null;
                if (separatePhoto) title = "<header class=resume-header>" + header + "</header>";
                boolean fullIntro = d.railMode.equals("summary") || d.layout.equals("duo");
                String lead = fullIntro || intro.isEmpty() ? "" : intro.toString();
                if (!lead.isEmpty() && d.routing.startsWith("portfolio") && !lead.contains("<h2")) {
                    lead = "<section class=\"resume-section overview\"><h2>个人简介</h2>" + lead + "</section>";
                }
                String rail = (separatePhoto ? portrait : "") + (railHeader ? title : "") + aside(secondary.toString());
                String start = (bodyHeader ? title : "") + lead;
                int cut = columnEnd(d, primary, start, rail);
                String tail = String.join("", primary.subList(cut, primary.size())) + footer;
                inner = (railHeader || bodyHeader ? "" : title)
                        + (fullIntro && !intro.isEmpty() ? "<div class=lead>" + intro + "</div>" : "")
                        + "<div class=pair><div class=rail>" + rail + "</div>"
                        + main(start + String.join("", primary.subList(0, cut))) + "</div>"
                        + (tail.isEmpty() ? "" : "<div class=continuation>" + tail + "</div>");
            } else side = false; // No usable second column. Preserve source order at full width.
        }
        inner = entries(inner);
        return "<div class=\"resume-document atlas a-" + d.layout + " m-" + d.mast + " s-" + d.section
                + " e-" + d.entry + " b-" + d.detail + " photo-" + d.badge + " trim-" + d.trim
                + " mode-" + d.railMode + " " + d.id
                + " d-" + d.decor + " f-" + d.font + (side ? " side panel-" + d.panel + " divider-" + d.divider : "")
                + (d.solid ? " solid" : "") + (weight(body) > 3000 ? " long-copy" : "")
                + "\">" + inner + "</div>";
    }

    private static String main(String body) { return "<main class=resume-content>" + body + "</main>"; }
    private static String aside(String body) { return body.isEmpty() ? "" : "<aside>" + body + "</aside>"; }

    // Only whole sections move between columns. Never flow a paragraph from one track into the other.
    private static boolean inRail(Design d, String heading) {
        boolean auxiliary = SHORT.matcher(heading).matches();
        return switch (d.routing) {
            case "portfolioPlus", "workFirst" -> PROJECT.matcher(heading).find() || SKILL.matcher(heading).find() || OTHER.matcher(heading).find();
            case "portfolio" -> PROJECT.matcher(heading).find() || SKILL.matcher(heading).find();
            case "projects" -> PROJECT.matcher(heading).find() || auxiliary || OTHER.matcher(heading).find();
            case "bottomSkills", "schoolOnly" -> SCHOOL.matcher(heading).find();
            case "skillsOnly" -> SKILL.matcher(heading).find();
            default -> auxiliary || (!d.layout.equals("mix") && OTHER.matcher(heading).find());
        };
    }

    // Estimate the balanced boundary in text units. A photo's data URI must not count as copy.
    private static int weight(String html) {
        String plain = TAG.matcher(html).replaceAll("");
        int weight = 0;
        for (int i = 0; i < plain.length(); i++) weight += plain.charAt(i) < 128 ? 1 : 2;
        return weight / 2 + 12 * (html.split("</p>", -1).length - 1)
                + 28 * (html.split("</h[123]>", -1).length - 1);
    }

    private static int columnEnd(Design d, List<String> parts, String lead, String rail) {
        double target = (weight(rail) + (rail.contains("<header") ? 75 : 0)) * (100 - d.width) / d.width;
        int used = weight(lead);
        int cut = 0;
        for (String part : parts) {
            int add = weight(part);
            if (cut > 0 && used + add * .5 > target) break;
            used += add;
            cut++;
        }
        return cut;
    }

    // Only restructure the renderer's escaped entry spans. Preserve the underlying document and punctuation.
    private static final Pattern META = Pattern.compile("<span class=project-meta>([^<]+)</span>");
    private static final Pattern DATE = Pattern.compile("^(.*?)(\\s+[|｜]\\s+)((?:19|20)\\d{2}[^<]*)$");
    private static String entries(String html) {
        return META.matcher(html).replaceAll(m -> {
            var fields = DATE.matcher(m.group(1));
            if (!fields.matches()) return java.util.regex.Matcher.quoteReplacement(m.group());
            return java.util.regex.Matcher.quoteReplacement("<span class=position>" + fields.group(1)
                    + "</span><span class=project-meta><span class=separator>" + fields.group(2)
                    + "</span>" + fields.group(3) + "</span>");
        });
    }
}
