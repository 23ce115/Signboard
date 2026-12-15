package com.signboard.build;

import com.signboard.site.SiteResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/sites/{id}")
public class BuildController {

    private final BuildService builds;

    public BuildController(BuildService builds) {
        this.builds = builds;
    }

    /** Starts the build in the background. Poll GET /api/sites/{id} and read content.build for progress. */
    @PostMapping("/build")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SiteResponse build(@PathVariable long id) {
        return builds.start(id);
    }

    /** Body: { "answers": { "<conflictId>": "<chosen option value, or empty to leave blank>" } } */
    public record ResolveRequest(Map<String, String> answers) {}

    @PostMapping("/resolve")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SiteResponse resolve(@PathVariable long id, @RequestBody ResolveRequest body) {
        return builds.resolve(id, body == null ? null : body.answers());
    }

    /** Redesign with AI: a different look for a built site. The wording and facts stay as they are. */
    @PostMapping("/redesign")
    public SiteResponse redesign(@PathVariable long id) {
        return builds.redesign(id);
    }
}
