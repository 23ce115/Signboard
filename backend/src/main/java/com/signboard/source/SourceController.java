package com.signboard.source;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sites/{siteId}/sources")
public class SourceController {

    private final SourceService service;

    public SourceController(SourceService service) {
        this.service = service;
    }

    /**
     * multipart/form-data with fields:
     *  role      menu | gallery | team
     *  files     one or more files (repeat the field)
     *  captions  optional, one per file in the same order
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<SourceResponse> upload(@PathVariable long siteId,
                                       @RequestParam(required = false) String role,
                                       @RequestParam(name = "files", required = false) List<MultipartFile> files,
                                       HttpServletRequest request) {
        // Read captions raw: binding to List<String> would split a single caption on commas.
        String[] captions = request.getParameterValues("captions");
        return service.upload(siteId, role, files, captions == null ? null : Arrays.asList(captions));
    }

    @PutMapping("/{sourceId}")
    public SourceResponse caption(@PathVariable long siteId, @PathVariable long sourceId,
                                  @RequestBody Map<String, String> body) {
        return service.updateCaption(siteId, sourceId, body.get("caption"));
    }

    @DeleteMapping("/{sourceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long siteId, @PathVariable long sourceId) {
        service.delete(siteId, sourceId);
    }
}
