package com.signboard.build;

import com.signboard.site.SiteResponse;
import org.springframework.web.bind.annotation.*;

/** The live editor: inline save and single-section AI rewrites. */
@RestController
@RequestMapping("/api/sites/{id}")
public class EditController {

    private final EditService edits;

    public EditController(EditService edits) {
        this.edits = edits;
    }

    /**
     * Inline save. Body (every key optional): { "copy": {field: text}, "facts": {field: text},
     * "sectionOrder": ["about", ...], "look": "garden", "publish": true }
     */
    @PutMapping("/content")
    public SiteResponse save(@PathVariable long id, @RequestBody EditService.SaveRequest body) {
        return edits.save(id, body);
    }

    /** Rewrite with AI for one section (hero, about, menu, gallery, team, contact). Returns the new wording; saves nothing. */
    @PostMapping("/regenerate/{section}")
    public EditService.RewriteResponse regenerate(@PathVariable long id, @PathVariable String section,
                                                  @RequestBody(required = false) EditService.RewriteRequest body) {
        return edits.rewrite(id, section, body == null ? null : body.current());
    }
}
