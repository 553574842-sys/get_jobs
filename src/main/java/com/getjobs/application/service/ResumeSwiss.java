package com.getjobs.application.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.ArrayList;

import static com.getjobs.application.service.ResumePdfService.escape;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** E01 uses the existing renderer's escaped sections. No candidate data or fixed page cuts. */
final class ResumeSwiss {
    private static final Pattern NAME = Pattern.compile("<h1[^>]*>[^<]+</h1>(?:<div class=role>[^<]+</div>)?");
    static final Pattern SECTION = Pattern.compile(
            "<section class=resume-section>(<h2[^>]*>(.*?)</h2>)(.*?)</section>", Pattern.DOTALL);
    static final Pattern ENTRY = Pattern.compile(
            "(<h3[^>]*>)(.*?)</h3>(.*?)(?=<h3|\\z)", Pattern.DOTALL);
    private static final Pattern FIELDS = Pattern.compile(
            "<span>([^<]+)</span><span class=project-meta>([^<]+)</span>");
    static final Pattern SHORT = Pattern.compile(
            "(?i)^(教育|学历|技能|专业技能|语言|课外|校园|证书|荣誉|education|skills|languages|activities|extracurricular|certifications)");
    static final Pattern PROJECT = Pattern.compile("(?i)项目|作品|projects?|portfolio");
    private static final Pattern LEAD = Pattern.compile("(<p(?: class=project-point)?>• )([\\p{IsHan}]{2,8})　");
    private static final Pattern TOPIC = Pattern.compile(
            "^<(p|h4)(?: class=experience-project)?>([^<>。！？；：:•]{1,42})</\\1>(?=<p[ >])");
    private static final Pattern DATE = Pattern.compile(".*(?:19|20)\\d{2}.*");
    static final Pattern LINKS = Pattern.compile("(<p[^>]*>[^<]*?)(https?://[^\\s<>，。；、（）]+)(</p>)");
    private static final Pattern TITLE = Pattern.compile("<h1>([^<|｜]+?)\\s*[|｜]\\s*([^<]+)</h1>");
    private static final Pattern ROLE = Pattern.compile("<p>(?:求职意向|目标岗位|应聘岗位)[:：]\\s*([^<]+)</p>");

    private ResumeSwiss() {}

    /** Optional lines belong to one render only. Invalid or duplicate fields stay in the source flow. */
    static final class Header {
        private static final Pattern INPUT = Pattern.compile("^(能力矩阵|作品集|Portfolio)\\s*[:：]\\s*(.+)$",
                Pattern.CASE_INSENSITIVE);
        private String matrix = "";
        private String url = "";

        boolean read(String line) {
            var field = INPUT.matcher(line);
            if (!field.matches()) return false;
            String value = field.group(2).strip();
            if (field.group(1).equals("能力矩阵")) {
                if (!matrix.isEmpty() || value.length() > 400) return false;
                String[] groups = value.split("[|｜]", -1);
                if (groups.length > 5) return false;
                StringBuilder grid = new StringBuilder("<div class=abilities>");
                for (String group : groups) {
                    String[] items = group.split("、", -1);
                    if (items.length > 3) return false;
                    grid.append("<div>");
                    for (String item : items) {
                        if (item.isBlank()) return false;
                        grid.append("<span>").append(escape(item.strip())).append("</span>");
                    }
                    grid.append("</div>");
                }
                matrix = grid.append("</div>").toString();
            } else {
                if (!url.isEmpty() || value.length() > 1024) return false;
                try {
                    URI uri = URI.create(value);
                    if (uri.getHost() == null || uri.getUserInfo() != null
                            || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) return false;
                } catch (IllegalArgumentException invalid) {
                    return false;
                }
                url = value;
            }
            return true;
        }

        // Local vector QR. Never send a candidate URL to an image service.
        private String portfolio() {
            if (url.isEmpty() || url.getBytes(StandardCharsets.UTF_8).length > 256) return "";
            try {
                var bits = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1, 1,
                        Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
                int n = bits.getWidth();
                var path = new StringBuilder();
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        if (bits.get(x, y)) path.append("M").append(x).append(" ").append(y).append("h1v1h-1z");
                    }
                }
                return "<a class=portfolio rel=\"noreferrer\" href=\"" + escape(url)
                        + "\"><svg aria-hidden=\"true\" viewBox=\"0 0 " + n + " " + n
                        + "\" shape-rendering=\"crispEdges\"><path d=\"" + path + "\"/></svg>作品集</a>";
            } catch (WriterException failure) {
                return ""; // Keep the visible link even when encoding is unavailable.
            }
        }

        String render(String header, String photo, String art) {
            var name = NAME.matcher(header);
            String title = name.find() ? name.group() : "";
            header = name.replaceFirst("");
            var role = ROLE.matcher(header);
            if (role.find()) {
                title += "<div class=role>" + role.group() + "</div>";
                header = role.replaceFirst("");
            }
            String image = photo == null ? "" : "<img class=resume-photo alt=\"证件照\" src=\"" + photo + "\">";
            String visible = url.isEmpty() ? "" : "<a class=address rel=\"noreferrer\" href=\"" + escape(url)
                    + "\">" + escape(url) + "</a>";
            String contacts = "<div class=contacts>" + header + visible + "</div>";
            String mode = matrix.isEmpty() && url.isEmpty() ? "classic" : "compact-head";
            return "<header class=" + mode + "><div class=identity>" + title + "</div><div class=profile>"
                    + matrix + contacts + "</div>" + art + image + portfolio() + "</header>";
        }
    }

    static String prepareTitle(String header) {
        var title = TITLE.matcher(header);
        if (title.find()) header = title.replaceFirst("<h1>$1</h1><div class=role>$2</div>");
        header = header.replaceFirst("<h1>([^<]{4,})</h1>", "<h1 class=wide-name>$1</h1>");
        return header.replaceFirst("<h1>([^<]{1,2})</h1>", "<h1 class=short-name>$1</h1>");
    }

    static String bands(String body, boolean brand) {
        var result = new StringBuilder();

        var tail = new ArrayList<String>();
        var sections = SECTION.matcher(body);
        int end = 0;
        while (sections.find()) {
            if (sections.start() > end) {
                flush(result, tail);
                String lead = body.substring(end, sections.start());
                if (!lead.isBlank()) result.append("<div class=intro>").append(lead).append("</div>");
            }
            end = sections.end();
            String heading = sections.group(2).strip();
            if (SHORT.matcher(heading).find()) {
                tail.add(sections.group());
                continue;
            }
            flush(result, tail);
            boolean projects = PROJECT.matcher(heading).find();
            String rows = ENTRY.matcher(sections.group(3)).replaceAll(m ->
                    Matcher.quoteReplacement(entry(m.group(1), m.group(2), m.group(3), projects || brand)));
            String label = sections.group(1);
            String start = "<div class=\"entry split\"><div class=facts>";
            if (!brand && !projects && rows.startsWith(start)) {
                // Keep the section label and its first date together even at a page boundary.
                rows = start + label + rows.substring(start.length());
                label = "";
            }
            result.append(projects ? "<section class=projects>" : "<section class=history>")
                    .append(label).append(rows)
                    .append("</section>");
        }
        flush(result, tail);
        return result.append(end == 0 ? "<div class=intro>" + body + "</div>" : body.substring(end)).toString();
    }

    // Only group adjacent supporting sections. Never move a section past another one.
    private static void flush(StringBuilder out, ArrayList<String> parts) {
        if (parts.isEmpty()) return;
        if (parts.size() > 1) out.append("<div class=supplement>");
        parts.forEach(out::append);
        if (parts.size() > 1) out.append("</div>");
        parts.clear();
    }

    private static String entry(String tag, String title, String content, boolean project) {
        var fields = FIELDS.matcher(title);
        if (!fields.matches()) return "<div class=entry>" + tag + title + "</h3>" + content + "</div>";
        String name = tag + fields.group(1) + "</h3>";
        String meta = fields.group(2);
        int cut = Math.max(meta.lastIndexOf(" | "), meta.lastIndexOf(" ｜ "));
        String date = cut < 0 ? meta : meta.substring(cut + 3);
        if (DATE.matcher(date).matches()) {
            meta = "<time>" + date + "</time>" + (cut < 0 ? "" : meta.substring(0, cut));
        }
        if (project) {
            content = LINKS.matcher(content).replaceAll(m -> Matcher.quoteReplacement(
                    m.group(1) + "<a href=\"" + m.group(2) + "\" rel=\"noreferrer\">" + m.group(2) + "</a>" + m.group(3)));
        } else {
            var topic = TOPIC.matcher(content);
            if (topic.find()) {
                meta += "<div class=topic>" + topic.group() + "</div>";
                content = content.substring(topic.end());
            }
        }
        if (project && content.startsWith("<p>") && content.indexOf("<a ") > 0
                && content.indexOf("<a ") < content.indexOf("</p>")) {
            int linkEnd = content.indexOf("</p>") + 4;
            meta += content.substring(0, linkEnd);
            content = content.substring(linkEnd);
        }
        content = LEAD.matcher(content).replaceAll("$1<strong>$2</strong>　");
        return "<div class=\"entry split\"><div class=facts>" + (project ? name : "") + meta
                + "</div><div>" + (project ? "" : name) + content + "</div></div>";
    }
}
