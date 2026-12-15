package com.signboard.build;

import com.fasterxml.jackson.databind.JsonNode;
import com.signboard.common.ApiException;
import com.signboard.conflict.Conflict;
import com.signboard.conflict.ConflictRepository;
import com.signboard.design.PhotoThumbs;
import com.signboard.gemini.GeminiClient;
import com.signboard.gemini.GeminiException;
import com.signboard.gemini.GeminiRequest;
import com.signboard.gemini.GeminiResponse;
import com.signboard.reader.LinkReader;
import com.signboard.site.Site;
import com.signboard.site.SiteRepository;
import com.signboard.site.SiteResponse;
import com.signboard.site.SiteService;
import com.signboard.source.*;
import com.signboard.storage.FileInspector;
import com.signboard.storage.FileKind;
import com.signboard.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

/**
 * The build pipeline, one step at a time:
 * read menu files (vision) → read links → web research (Google Search) → extract facts and menu (JSON)
 * → detect conflicts (ask the owner if any) → assemble facts in code → write wording → pick the design.
 *
 * Golden rule: contact details and menu items are copied by code from sources and verified against
 * the source text; the AI only writes wording.
 */
@Service
public class BuildService {

    private static final Logger log = LoggerFactory.getLogger(BuildService.class);

    static final List<String[]> STEPS = List.of(
            new String[]{"read_files", "Read menu photos and PDFs"},
            new String[]{"read_links", "Read your links"},
            new String[]{"research", "Research the web"},
            new String[]{"extract", "Extract facts and menu"},
            new String[]{"conflicts", "Check for disagreements"},
            new String[]{"copy", "Write the wording"},
            new String[]{"design", "Pick the design"});

    enum Mode { FULL, RESUME }

    private final Set<Long> running = ConcurrentHashMap.newKeySet();

    private final ContentStore store;
    private final SiteService siteService;
    private final SiteRepository siteRepo;
    private final ConflictRepository conflicts;
    private final GeminiClient gemini;
    private final LinkReader linkReader;
    private final StorageService storage;
    private final CopyWriter copyWriter;
    private final DesignService designs;
    private final TaskExecutor executor;
    private final TransactionTemplate tx;

    public BuildService(ContentStore store, SiteService siteService, SiteRepository siteRepo,
                        ConflictRepository conflicts, GeminiClient gemini, LinkReader linkReader,
                        StorageService storage, CopyWriter copyWriter, DesignService designs,
                        @Qualifier("buildExecutor") TaskExecutor executor, TransactionTemplate tx) {
        this.store = store;
        this.siteService = siteService;
        this.siteRepo = siteRepo;
        this.conflicts = conflicts;
        this.gemini = gemini;
        this.linkReader = linkReader;
        this.storage = storage;
        this.copyWriter = copyWriter;
        this.designs = designs;
        this.executor = executor;
        this.tx = tx;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedBuilds() {
        int n = siteRepo.failRunningBuilds("The server restarted while this site was building. Press Build again.");
        if (n > 0) log.info("Marked {} interrupted build(s) as failed", n);
    }

    public boolean isRunning(long siteId) {
        return running.contains(siteId);
    }

    // ------------------------------------------------------------------ entry points

    public SiteResponse start(long siteId) {
        store.site(siteId);
        launch(siteId, Mode.FULL);
        return siteService.get(siteId);
    }

    /** answers: conflict id -> chosen option value, or "" to leave the fact blank. */
    public SiteResponse resolve(long siteId, Map<String, String> answers) {
        store.site(siteId);
        if (running.contains(siteId)) throw new ApiException(HttpStatus.CONFLICT, "This site is still building. Wait for it to finish.");
        Map<String, String> given = answers == null ? Map.of() : answers;
        boolean identityChanged = tx.execute(s -> {
            List<Conflict> open = conflicts.findBySiteIdOrderByIdAsc(siteId).stream()
                    .filter(c -> c.getResolvedValue() == null).toList();
            if (open.isEmpty()) throw ApiException.badRequest("There are no open questions for this site.");
            boolean identity = false;
            for (Conflict c : open) {
                String answer = given.get(String.valueOf(c.getId()));
                if (answer == null) throw ApiException.badRequest("Please answer every question before continuing.");
                boolean valid = answer.isEmpty() || c.getOptions().stream()
                        .anyMatch(o -> answer.equals(String.valueOf(o.get("value"))));
                if (!valid) throw ApiException.badRequest("That answer is not one of the options for " + c.getField() + ".");
                c.setResolvedValue(answer);
                conflicts.save(c);
                if (c.getField().equals("identity")) identity = true;
            }
            return identity;
        });
        launch(siteId, Boolean.TRUE.equals(identityChanged) ? Mode.FULL : Mode.RESUME);
        return siteService.get(siteId);
    }

    /** Redesign with AI: a new look for a built site, keeping its wording and facts. Runs while the owner waits. */
    public SiteResponse redesign(long siteId) {
        Map<String, Object> content = store.content(siteId);
        if (running.contains(siteId)) throw new ApiException(HttpStatus.CONFLICT, "This site is still building. Wait for it to finish.");
        if (!(content.get("copy") instanceof Map<?, ?>)) throw ApiException.badRequest("Build the site before choosing a design.");
        gemini.checkConfigured();
        String current = content.get("design") instanceof Map<?, ?> d ? (String) d.get("look") : null;
        Map<String, Object> design = designs.pick(siteId, current, true);
        // A section order the owner set in the editor survives a new look.
        if (content.get("design") instanceof Map<?, ?> old && "owner".equals(old.get("sectionOrderBy"))
                && old.get("sectionOrder") instanceof List<?> order) {
            design.put("sectionOrder", order);
            design.put("sectionOrderBy", "owner");
        }
        store.update(siteId, c -> c.put("design", design));
        return siteService.get(siteId);
    }

    private void launch(long siteId, Mode mode) {
        if (!running.add(siteId)) throw new ApiException(HttpStatus.CONFLICT, "This site is already building.");
        try {
            begin(siteId, mode);
            try {
                gemini.checkConfigured();
            } catch (GeminiException e) {
                fail(siteId, e.getMessage());
                running.remove(siteId);
                return;
            }
            executor.execute(() -> {
                try {
                    if (mode == Mode.FULL) full(siteId); else finish(siteId);
                } catch (GeminiException e) {
                    fail(siteId, e.getMessage());
                } catch (ApiException e) {
                    fail(siteId, e.getMessage());
                } catch (Exception e) {
                    log.error("Build failed for site {}", siteId, e);
                    fail(siteId, "Something went wrong while building (" + e.getClass().getSimpleName() + "). Please try again.");
                } finally {
                    running.remove(siteId);
                }
            });
        } catch (RejectedExecutionException e) {
            running.remove(siteId);
            fail(siteId, "The server is busy with other builds. Try again in a minute.");
        } catch (RuntimeException e) {
            running.remove(siteId);
            throw e;
        }
    }

    // ------------------------------------------------------------------ pipeline

    private void full(long siteId) throws Exception {
        Site site = store.site(siteId);
        String name = site.getBusinessName();
        String city = site.getCity();
        List<String> warnings = new ArrayList<>();
        Map<String, String> prior = priorChoices(siteId);
        String identity = prior.get("identity");

        // 1. Menu photos and PDFs -> text, with Gemini vision.
        step(siteId, "read_files", "running", null);
        List<Source> menuFiles = store.sources(siteId).stream()
                .filter(s -> s.getType() == SourceType.file && s.getRole() == SourceRole.menu && s.getStatus() != SourceStatus.ok)
                .toList();
        int read = 0;
        for (Source s : menuFiles) {
            FileKind kind = FileKind.fromExtension(FileInspector.extension(s.getPath()));
            Path path = storage.resolve(s.getPath());
            if (kind == null || path == null || !Files.isRegularFile(path)) {
                store.saveSource(s.getId(), SourceStatus.failed, null);
                warnings.add("The file “" + s.getLabel() + "” is missing, so it was skipped.");
                continue;
            }
            String mime = kind.contentType.split(";")[0];
            byte[] data = Files.readAllBytes(path);
            // Phone photos are often 5 to 10 MB; a 2048px copy keeps every price readable and uploads far faster.
            if (kind.isImage() && data.length > 1_500_000) {
                PhotoThumbs.Thumb small = PhotoThumbs.thumb(path, 2048);
                if (small != null && small.data().length < data.length) {
                    mime = small.mimeType();
                    data = small.data();
                }
            }
            String text;
            try {
                text = gemini.generate(GeminiRequest.of(Prompts.MENU_VISION).inline(mime, data)
                        .temperature(0)).text().strip();
            } catch (GeminiException e) {
                if (!e.isQuota()) throw e;
                // Out of quota: keep going with the other sources; this file is read on the next build.
                store.saveSource(s.getId(), SourceStatus.pending, null);
                warnings.add("“" + s.getLabel() + "” was not read: " + e.getMessage());
                continue;
            }
            if (text.equals("NOT_A_MENU") || text.equals("UNREADABLE")) {
                store.saveSource(s.getId(), SourceStatus.failed, null);
                warnings.add("“" + s.getLabel() + "” " + (text.equals("NOT_A_MENU")
                        ? "does not look like a menu or price list, so it was skipped."
                        : "could not be read. A sharper, well-lit photo may help."));
            } else {
                store.saveSource(s.getId(), SourceStatus.ok, text);
                read++;
            }
            step(siteId, "read_files", "running", "Read " + read + " of " + menuFiles.size());
        }
        step(siteId, "read_files", "done", menuFiles.isEmpty() ? "No menu photos or PDFs to read"
                : "Read " + read + " of " + menuFiles.size() + " file" + (menuFiles.size() == 1 ? "" : "s"));

        // 2. Links the owner gave.
        step(siteId, "read_links", "running", null);
        List<Source> links = store.sources(siteId).stream().filter(s -> s.getType() == SourceType.link).toList();
        int linksOk = 0;
        for (Source s : links) {
            LinkReader.Result r = linkReader.read(s.getLabel());
            if (r.ok()) {
                store.saveSource(s.getId(), SourceStatus.ok, r.text());
                linksOk++;
            } else {
                store.saveSource(s.getId(), SourceStatus.failed, "");
                warnings.add(r.reason() + " — " + s.getLabel());
            }
            step(siteId, "read_links", "running", "Read " + linksOk + " of " + links.size());
        }
        step(siteId, "read_links", "done", links.isEmpty() ? "No links given"
                : "Read " + linksOk + " of " + links.size() + " link" + (links.size() == 1 ? "" : "s"));

        // 3. Web research with Google Search grounding.
        Map<String, Object> research = null;
        if ("".equals(identity)) {
            step(siteId, "research", "skipped", "Skipped: none of the businesses found online was yours");
        } else {
            step(siteId, "research", "running", "Searching Google for " + name + ", " + city);
            List<String> linkUrls = links.stream().map(Source::getLabel).toList();
            GeminiResponse res;
            try {
                res = gemini.generate(GeminiRequest.of(Prompts.research(name, city, linkUrls, identity))
                        .googleSearch().temperature(0.1));
            } catch (GeminiException e) {
                // Google Search grounding has the smallest free quota. The site can still be built from the
                // owner's own sources, so the build carries on with a clear warning instead of stopping.
                if (!e.isQuota()) throw e;
                res = null;
                warnings.add("Web research was skipped: " + e.getMessage()
                        + " The site was built from your own notes, links and files.");
            }
            if (res == null) {
                step(siteId, "research", "skipped", "Skipped: Gemini's free quota for web search ran out");
            } else {
                boolean notFound = res.text().strip().toUpperCase(Locale.ROOT).startsWith("NOT FOUND");
                research = new LinkedHashMap<>();
                research.put("text", notFound ? "" : res.text());
                research.put("sources", res.webSources().stream().map(w -> Map.of("title", w.title(), "uri", w.uri())).toList());
                if (notFound) warnings.add("Web research could not find this business online, so only your own sources were used.");
                Map<String, Object> researchFinal = research;
                store.update(siteId, c -> c.put("research", researchFinal));
                step(siteId, "research", "done", notFound ? "Nothing found online"
                        : "Found " + res.webSources().size() + " web source" + (res.webSources().size() == 1 ? "" : "s"));
            }
        }

        // 4. Extract facts and menu as JSON, then verify every value against its source text.
        step(siteId, "extract", "running", null);
        Corpus corpus = corpus(siteId, research);
        Map<String, Object> extraction;
        if (corpus.isEmpty()) {
            extraction = emptyExtraction();
            warnings.add("There was nothing to read yet. Add notes, links or files for a richer site.");
        } else {
            JsonNode json = gemini.generateJson(GeminiRequest.of(Prompts.extract(name, city, corpus.render()))
                    .system(Prompts.EXTRACT_SYSTEM).json(Prompts.EXTRACT_SCHEMA).temperature(0).light());
            extraction = Extraction.verify(json, corpus, name, links.stream().map(Source::getLabel).toList(), warnings);
        }
        store.update(siteId, c -> {
            c.put("extraction", extraction);
            c.put("warnings", warnings);
        });
        step(siteId, "extract", "done", Extraction.summary(extraction));

        // 5. Conflicts.
        step(siteId, "conflicts", "running", null);
        boolean needsInput = tx.execute(s -> detectAndStore(siteId, extraction, prior));
        if (needsInput) {
            step(siteId, "conflicts", "waiting", "Your sources disagree. Please choose.");
            setState(siteId, "needs_input", null);
            return;
        }
        finish(siteId);
    }

    /** After conflicts are settled: assemble facts and menu in code, then write the wording. */
    private void finish(long siteId) {
        Site site = store.site(siteId);
        Map<String, Object> content = store.content(siteId);
        @SuppressWarnings("unchecked")
        Map<String, Object> extraction = (Map<String, Object>) content.getOrDefault("extraction", emptyExtraction());
        step(siteId, "conflicts", "running", null);

        Map<String, String> chosen = new HashMap<>();
        for (Conflict c : conflicts.findBySiteIdOrderByIdAsc(siteId)) {
            if (c.getResolvedValue() == null) throw ApiException.badRequest("Some questions are still unanswered.");
            chosen.put(c.getField(), c.getResolvedValue());
        }
        Map<String, Object> facts = new LinkedHashMap<>();
        Map<String, Object> factSources = new LinkedHashMap<>();
        ConflictDetector.Result det = ConflictDetector.detect(Extraction.fields(extraction));
        for (String field : Facts.FIELDS) {
            if (chosen.containsKey(field)) {
                String v = chosen.get(field);
                if (v.isEmpty()) continue;
                facts.put(field, v);
                factSources.put(field, sourcesFor(det, extraction, field, v));
            } else if (det.agreed().containsKey(field)) {
                facts.put(field, det.agreed().get(field).value());
                factSources.put(field, det.agreed().get(field).sources());
            }
        }
        Extraction.ownerLinks(site, facts);
        List<TextTidy.Section> menu = TextTidy.menu(Extraction.menu(extraction));
        int conflictCount = chosen.size();
        step(siteId, "conflicts", "done", conflictCount == 0 ? "All sources agree" : "Used your " + conflictCount
                + " choice" + (conflictCount == 1 ? "" : "s"));

        // 6. Wording (AI), cleaned in code.
        step(siteId, "copy", "running", null);
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("Business name (use exactly)", site.getBusinessName());
        ctx.put("City", site.getCity());
        ctx.put("Business type", extraction.getOrDefault("businessType", ""));
        ctx.put("What the sources say", extraction.getOrDefault("description", ""));
        ctx.put("Menu or price list sections", menu.isEmpty() ? "none" : String.join(", ", menu.stream().map(TextTidy.Section::title).toList()));
        boolean hasGallery = store.sources(siteId).stream().anyMatch(s -> s.getRole() == SourceRole.gallery);
        boolean hasTeam = store.sources(siteId).stream().anyMatch(s -> s.getRole() == SourceRole.team);
        ctx.put("Has gallery photos", hasGallery);
        ctx.put("Has team photos", hasTeam);
        Map<String, String> copy = copyWriter.write(site.getBusinessName(), ctx, Prompts.COPY_FIELDS,
                Extraction.otherNames(extraction, site.getBusinessName()));
        step(siteId, "copy", "done", "“" + copy.get("heroHeadline") + "”");

        Object plainMenu = store.toPlain(menu);
        store.update(siteId, c -> {
            c.put("facts", facts);
            c.put("factSources", factSources);
            c.put("menu", Map.of("sections", plainMenu));
            c.put("copy", copy);
            c.put("businessType", extraction.getOrDefault("businessType", ""));
        });

        // 7. Design: Gemini picks from the fixed looks, code validates. Never fails the build.
        step(siteId, "design", "running", null);
        Map<String, Object> design = designs.pick(siteId, null, false);
        store.update(siteId, c -> c.put("design", design));
        step(siteId, "design", "done", design.get("lookLabel") + " look"
                + ("fallback".equals(design.get("source")) ? ", chosen by code because the AI was unavailable" : ""));
        setState(siteId, "ready", null);
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, String> priorChoices(long siteId) {
        Map<String, String> prior = new HashMap<>();
        for (Conflict c : conflicts.findBySiteIdOrderByIdAsc(siteId)) {
            if (c.getResolvedValue() != null) prior.put(c.getField(), c.getResolvedValue());
        }
        return prior;
    }

    /** Stores the questions for the owner. Earlier answers are applied again when they still fit. */
    private boolean detectAndStore(long siteId, Map<String, Object> extraction, Map<String, String> prior) {
        Site site = store.site(siteId);
        List<Conflict> existing = conflicts.findBySiteIdOrderByIdAsc(siteId);
        boolean keepIdentity = prior.containsKey("identity");
        for (Conflict c : existing) {
            if (!(keepIdentity && c.getField().equals("identity"))) conflicts.delete(c);
        }
        conflicts.flush();

        if (!keepIdentity) {
            List<Map<String, Object>> businesses = Extraction.businesses(extraction);
            if (businesses.size() >= 2) {
                conflicts.save(new Conflict(site, "identity", businesses));
                return true; // ask "which one is yours?" first; the other facts depend on it
            }
        }

        ConflictDetector.Result det = ConflictDetector.detect(Extraction.fields(extraction));
        boolean open = false;
        for (ConflictDetector.Detected d : det.conflicts()) {
            List<Map<String, Object>> options = d.options().stream()
                    .map(o -> Map.<String, Object>of("value", o.value(), "sources", o.sources())).toList();
            Conflict c = new Conflict(site, d.field(), options);
            String p = prior.get(d.field());
            if (p != null) {
                if (p.isEmpty()) c.setResolvedValue("");
                else d.options().stream().filter(o -> Facts.sameFact(d.field(), o.value(), p)).findFirst()
                        .ifPresent(o -> c.setResolvedValue(o.value()));
            }
            if (c.getResolvedValue() == null) open = true;
            conflicts.save(c);
        }
        return open;
    }

    private static List<String> sourcesFor(ConflictDetector.Result det, Map<String, Object> extraction, String field, String value) {
        return ConflictDetector.group(field, Extraction.fields(extraction).getOrDefault(field, List.of())).stream()
                .filter(o -> o.value().equals(value)).findFirst().map(ConflictDetector.Option::sources).orElse(List.of());
    }

    private Corpus corpus(long siteId, Map<String, Object> research) {
        Corpus corpus = new Corpus();
        for (Source s : store.sources(siteId)) {
            if (s.getStatus() != SourceStatus.ok || s.getText() == null || s.getText().isBlank()) continue;
            String label = switch (s.getType()) {
                case note -> "Your notes";
                case link -> "Your link (" + host(s.getLabel()) + ")";
                case file -> "Menu file “" + s.getLabel() + "”";
            };
            String body = s.getType() == SourceType.link ? "URL: " + s.getLabel() + "\n" + s.getText() : s.getText();
            corpus.add("S" + s.getId(), label, body);
        }
        if (research != null) corpus.add("R1", "Web research", String.valueOf(research.getOrDefault("text", "")));
        return corpus;
    }

    static String host(String url) {
        try {
            String h = URI.create(url).getHost();
            return h == null ? url : h.replaceFirst("^www\\.", "");
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    private static Map<String, Object> emptyExtraction() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("businessType", "");
        m.put("description", "");
        m.put("namesUsed", List.of());
        m.put("businesses", List.of());
        m.put("fields", Map.of());
        m.put("menu", List.of());
        return m;
    }

    // ------------------------------------------------------------------ progress in content.build

    private void begin(long siteId, Mode mode) {
        store.update(siteId, c -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> old = (Map<String, Object>) c.get("build");
            List<Map<String, Object>> steps = new ArrayList<>();
            for (String[] s : STEPS) {
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("key", s[0]);
                step.put("label", s[1]);
                step.put("state", "pending");
                step.put("detail", null);
                // When resuming after the owner's answers, the earlier steps keep their results.
                if (mode == Mode.RESUME && old != null && old.get("steps") instanceof List<?> prev) {
                    for (Object o : prev) {
                        if (o instanceof Map<?, ?> p && s[0].equals(p.get("key")) && List.of("read_files", "read_links", "research", "extract").contains(s[0])) {
                            step.put("state", p.get("state"));
                            step.put("detail", p.get("detail"));
                        }
                    }
                }
                steps.add(step);
            }
            Map<String, Object> build = new LinkedHashMap<>();
            build.put("state", "running");
            build.put("steps", steps);
            build.put("error", null);
            build.put("startedAt", Instant.now().toString());
            build.put("finishedAt", null);
            build.put("model", gemini.model());
            c.put("build", build);
            if (mode == Mode.FULL) c.put("warnings", new ArrayList<>());
        });
    }

    @SuppressWarnings("unchecked")
    private void step(long siteId, String key, String state, String detail) {
        store.update(siteId, c -> {
            Map<String, Object> build = (Map<String, Object>) c.computeIfAbsent("build", k -> new LinkedHashMap<>());
            for (Object o : (List<Object>) build.getOrDefault("steps", List.of())) {
                Map<String, Object> s = (Map<String, Object>) o;
                if (key.equals(s.get("key"))) {
                    s.put("state", state);
                    if (detail != null || !"running".equals(state)) s.put("detail", detail);
                }
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void setState(long siteId, String state, String error) {
        store.update(siteId, c -> {
            Map<String, Object> build = (Map<String, Object>) c.computeIfAbsent("build", k -> new LinkedHashMap<>());
            build.put("state", state);
            build.put("error", error);
            build.put("finishedAt", Instant.now().toString());
            if ("failed".equals(state)) {
                for (Object o : (List<Object>) build.getOrDefault("steps", List.of())) {
                    Map<String, Object> s = (Map<String, Object>) o;
                    if ("running".equals(s.get("state"))) s.put("state", "failed");
                }
            }
        });
    }

    private void fail(long siteId, String message) {
        log.info("Build for site {} failed: {}", siteId, message);
        try {
            setState(siteId, "failed", message);
        } catch (Exception e) {
            log.error("Could not record build failure for site {}", siteId, e);
        }
    }
}
