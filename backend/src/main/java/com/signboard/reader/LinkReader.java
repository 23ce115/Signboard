package com.signboard.reader;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Reads a public web page the owner linked to and turns it into plain text for the AI.
 * Refuses private network addresses, follows at most 5 redirects, reads at most 3 MB,
 * and recognises the login walls that Instagram, Facebook and similar sites show.
 */
@Component
public class LinkReader {

    private static final Logger log = LoggerFactory.getLogger(LinkReader.class);
    private static final int MAX_BYTES = 3 * 1024 * 1024;
    private static final int MAX_TEXT = 40_000;
    private static final String UA = "Mozilla/5.0 (compatible; SignboardBot/1.0; +https://github.com/)";

    public record Result(boolean ok, String text, String reason) {
        static Result ok(String text) { return new Result(true, text, null); }
        static Result fail(String reason) { return new Result(false, null, reason); }
    }

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .proxy(ProxySelector.getDefault())
            .build();

    public Result read(String url) {
        String site = siteName(url);
        if (site != null && site.equals("Google Maps")) {
            return Result.fail("Google Maps pages cannot be read directly. Web research looks up your listing instead.");
        }
        try {
            URI uri = URI.create(url);
            for (int hop = 0; hop <= 5; hop++) {
                String guard = guard(uri);
                if (guard != null) return Result.fail(guard);
                HttpRequest req = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(20))
                        .header("User-Agent", UA)
                        .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5")
                        .header("Accept-Language", "en")
                        .GET().build();
                HttpResponse<InputStream> res = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                int code = res.statusCode();
                if (code >= 300 && code < 400) {
                    String loc = res.headers().firstValue("location").orElse(null);
                    res.body().close();
                    if (loc == null) return Result.fail("The page redirected without saying where to.");
                    uri = uri.resolve(loc);
                    continue;
                }
                try (InputStream in = res.body()) {
                    if (code == 401 || code == 403 || code == 429 || code == 999) {
                        return Result.fail(blockedMessage(site, uri) + " (HTTP " + code + ")");
                    }
                    if (code >= 400) return Result.fail("The page returned an error (HTTP " + code + ").");
                    String type = res.headers().firstValue("content-type").orElse("").toLowerCase(Locale.ROOT);
                    if (!type.isEmpty() && !type.contains("html") && !type.contains("text/plain")) {
                        return Result.fail("This link is not a web page (" + type.split(";")[0] + ").");
                    }
                    byte[] bytes = in.readNBytes(MAX_BYTES);
                    String text = type.contains("text/plain")
                            ? new String(bytes, java.nio.charset.StandardCharsets.UTF_8)
                            : htmlToText(Jsoup.parse(new java.io.ByteArrayInputStream(bytes), null, uri.toString()));
                    text = text.strip();
                    if (looksBlocked(site, text)) return Result.fail(blockedMessage(site, uri));
                    if (text.length() < 40) return Result.fail("The page had almost no readable text.");
                    return Result.ok(text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text);
                }
            }
            return Result.fail("The page redirected too many times.");
        } catch (java.net.http.HttpTimeoutException e) {
            return Result.fail("The page took too long to answer.");
        } catch (IllegalArgumentException e) {
            return Result.fail("This is not a valid web address.");
        } catch (IOException e) {
            log.info("Could not read {}: {}", url, e.toString());
            return Result.fail("We could not connect to this site.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.fail("Reading was interrupted.");
        }
    }


    /** Title, description, structured data, visible text, and any phone/email links. */
    static String htmlToText(Document doc) {
        StringBuilder sb = new StringBuilder();
        if (!doc.title().isBlank()) sb.append("Title: ").append(doc.title().strip()).append('\n');
        Element desc = doc.selectFirst("meta[name=description], meta[property=og:description]");
        if (desc != null && !desc.attr("content").isBlank()) sb.append("Description: ").append(desc.attr("content").strip()).append('\n');
        for (Element ld : doc.select("script[type=application/ld+json]")) {
            String json = ld.data().strip();
            if (!json.isEmpty() && json.length() < 8000) sb.append("Structured data: ").append(json.replaceAll("\\s+", " ")).append('\n');
        }
        Set<String> contacts = new LinkedHashSet<>();
        for (Element a : doc.select("a[href^=tel:], a[href^=mailto:]")) {
            contacts.add(a.attr("href").replaceFirst("^(tel|mailto):", "").split("\\?")[0].strip());
        }
        if (!contacts.isEmpty()) sb.append("Contact links: ").append(String.join(", ", contacts)).append('\n');
        doc.select("script, style, noscript, svg, iframe, template").remove();
        if (doc.body() != null) sb.append(doc.body().wholeText().replaceAll("[ \\t\\x0B\\f\\r]+", " ").replaceAll("\\n\\s*\\n+", "\n"));
        return sb.toString();
    }

    public static String siteName(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) return null;
            host = host.toLowerCase(Locale.ROOT).replaceFirst("^(www\\.|m\\.)", "");
            if (host.endsWith("instagram.com")) return "Instagram";
            if (host.endsWith("facebook.com") || host.equals("fb.com") || host.endsWith("fb.me")) return "Facebook";
            if (host.endsWith("tiktok.com")) return "TikTok";
            if (host.equals("x.com") || host.endsWith("twitter.com")) return "X (Twitter)";
            if (host.endsWith("linkedin.com")) return "LinkedIn";
            if (host.equals("maps.app.goo.gl") || host.equals("goo.gl") || (host.startsWith("google.") && url.contains("/maps"))
                    || host.startsWith("maps.google.")) return "Google Maps";
            return null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static boolean looksBlocked(String site, String text) {
        if (site == null) return false;
        String t = text.toLowerCase(Locale.ROOT);
        return text.length() < 1500 || t.contains("log in") || t.contains("login") || t.contains("sign up to see");
    }

    private static String blockedMessage(String site, URI uri) {
        String name = site != null ? site : uri.getHost();
        return name + " did not let us read this page (it usually needs a login). We used what you typed instead.";
    }

    /** Blocks localhost and private networks so a link cannot be used to probe the server's own network. */
    static String guard(URI uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) return "Only http and https links can be read.";
        String host = uri.getHost();
        if (host == null) return "This is not a valid web address.";
        try {
            for (InetAddress a : InetAddress.getAllByName(host)) {
                if (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress()
                        || a.isAnyLocalAddress() || a.isMulticastAddress() || isUniqueLocalV6(a)) {
                    return "This link points to a private network address, so it was not read.";
                }
            }
        } catch (UnknownHostException e) {
            // Name may only resolve through an outbound proxy; the request itself will fail if it is truly unknown.
        }
        return null;
    }

    private static boolean isUniqueLocalV6(InetAddress a) {
        return a instanceof Inet6Address && (a.getAddress()[0] & 0xFE) == 0xFC;
    }
}
