package com.example.studycoach.official;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v3/evidence")
public class OfficialEvidenceController {
    private final OfficialEvidenceService service;
    public OfficialEvidenceController(OfficialEvidenceService service) { this.service = service; }
    @GetMapping("/catalog")
    public OfficialEvidenceService.Catalog catalog() { return service.catalog(); }
    @GetMapping("/search")
    public OfficialEvidenceService.SearchResult search(@RequestParam String query,
            @RequestParam(required = false) String sourceId, @RequestParam(defaultValue = "5") int limit) {
        return service.search(query, sourceId, limit);
    }
}
