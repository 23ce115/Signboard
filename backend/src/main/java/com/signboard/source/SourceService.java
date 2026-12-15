package com.signboard.source;

import com.signboard.common.ApiException;
import com.signboard.config.AppProperties;
import com.signboard.site.Site;
import com.signboard.site.SiteService;
import com.signboard.storage.FileInspector;
import com.signboard.storage.FileKind;
import com.signboard.storage.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class SourceService {

    public static final int MAX_FILES_PER_REQUEST = 20;
    public static final int MAX_FILES_PER_SITE = 60;
    private static final int HEAD_BYTES = 8192;

    private final SiteService sites;
    private final SourceRepository sources;
    private final StorageService storage;
    private final AppProperties props;

    public SourceService(SiteService sites, SourceRepository sources, StorageService storage, AppProperties props) {
        this.sites = sites;
        this.sources = sources;
        this.storage = storage;
        this.props = props;
    }

    /** Which file kinds each role accepts. */
    public static Set<FileKind> allowed(SourceRole role) {
        return role == SourceRole.menu ? Set.of(FileKind.values()) : FileKind.IMAGES;
    }

    public static String allowedText(SourceRole role) {
        return role == SourceRole.menu ? "JPG, PNG, WEBP, PDF, TXT or CSV" : "JPG, PNG or WEBP";
    }

    public static SourceRole parseRole(String role) {
        if (role == null) throw ApiException.badRequest("Role is required: menu, gallery or team.");
        try {
            return SourceRole.valueOf(role.trim().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Role must be one of menu, gallery or team.");
        }
    }

    private record Checked(MultipartFile file, FileKind kind, String label, String caption, String text) {}

    /**
     * Validates every file first (type by content, size), then stores them all.
     * Either all files in the request are saved or none are.
     */
    @Transactional
    public List<SourceResponse> upload(long siteId, String roleParam, List<MultipartFile> files, List<String> captions) {
        Site site = sites.find(siteId);
        SourceRole role = parseRole(roleParam);
        List<MultipartFile> list = files == null ? List.of()
                : files.stream().filter(f -> f != null && f.getOriginalFilename() != null
                && !f.getOriginalFilename().isBlank()).toList();
        if (list.isEmpty()) throw ApiException.badRequest("Choose at least one file to upload.");
        if (list.size() > MAX_FILES_PER_REQUEST) {
            throw ApiException.badRequest("Upload at most " + MAX_FILES_PER_REQUEST + " files at a time.");
        }
        long existing = sources.countBySiteIdAndType(siteId, SourceType.file);
        if (existing + list.size() > MAX_FILES_PER_SITE) {
            throw ApiException.badRequest("A site can have at most " + MAX_FILES_PER_SITE + " files. Remove some first.");
        }

        List<String> errors = new ArrayList<>();
        List<Checked> checked = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            MultipartFile f = list.get(i);
            String label = FileInspector.displayName(f.getOriginalFilename());
            if (f.isEmpty()) { errors.add(label + " is empty"); continue; }
            if (f.getSize() > props.maxFileBytes()) { errors.add(label + " is larger than 10 MB"); continue; }
            try {
                byte[] head;
                try (InputStream in = f.getInputStream()) { head = in.readNBytes(HEAD_BYTES); }
                FileKind kind = FileInspector.detect(f.getOriginalFilename(), head);
                if (kind == null || !allowed(role).contains(kind)) {
                    errors.add(label + " is not a " + allowedText(role) + " file");
                    continue;
                }
                String text = null;
                if (kind.isText()) {
                    text = new String(f.getBytes(), StandardCharsets.UTF_8).replaceFirst("^﻿", "").strip();
                }
                String caption = captions != null && i < captions.size() ? trimCaption(captions.get(i)) : null;
                checked.add(new Checked(f, kind, label, caption, text));
            } catch (IOException e) {
                errors.add(label + " could not be read");
            }
        }
        if (!errors.isEmpty()) {
            throw ApiException.badRequest("Nothing was uploaded. " + String.join("; ", errors) + ".");
        }

        List<String> saved = new ArrayList<>();
        // If the database transaction rolls back, remove the files we wrote.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) saved.forEach(storage::deleteQuietly);
                }
            });
        }

        List<SourceResponse> out = new ArrayList<>();
        for (Checked c : checked) {
            String path;
            try (InputStream in = c.file().getInputStream()) {
                path = storage.save(siteId, FileInspector.sanitize(c.file().getOriginalFilename(), c.kind()), in);
            } catch (IOException e) {
                throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                        "Could not save " + c.label() + ". Please try again.");
            }
            saved.add(path);
            Source s = new Source(site, SourceType.file);
            s.setRole(role);
            s.setLabel(c.label());
            s.setPath(path);
            s.setCaption(c.caption());
            if (c.text() != null) {
                s.setText(c.text());
                s.setStatus(SourceStatus.ok);       // text files are already readable
            } else {
                s.setStatus(SourceStatus.pending);  // photos and PDFs are read with Gemini during the build
            }
            out.add(SourceResponse.from(sources.save(s)));
        }
        return out;
    }

    @Transactional
    public SourceResponse updateCaption(long siteId, long sourceId, String caption) {
        Source s = sources.findByIdAndSiteId(sourceId, siteId).orElseThrow(() -> ApiException.notFound("Source"));
        s.setCaption(trimCaption(caption));
        return SourceResponse.from(sources.save(s));
    }

    @Transactional
    public void delete(long siteId, long sourceId) {
        Source s = sources.findByIdAndSiteId(sourceId, siteId).orElseThrow(() -> ApiException.notFound("Source"));
        if (s.getType() != SourceType.file) {
            throw ApiException.badRequest("Links and notes are changed by editing the site details.");
        }
        String path = s.getPath();
        sources.delete(s);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.deleteQuietly(path);
            }
        });
    }

    private static String trimCaption(String c) {
        if (c == null) return null;
        String t = c.strip();
        if (t.isEmpty()) return null;
        return t.length() > 500 ? t.substring(0, 500) : t;
    }
}
