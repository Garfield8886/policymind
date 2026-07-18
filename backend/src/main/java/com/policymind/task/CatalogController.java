package com.policymind.task;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final JdbcClient jdbc;

    CatalogController(JdbcClient jdbc) { this.jdbc = jdbc; }

    @GetMapping("/sources")
    List<Map<String, Object>> sources() {
        return jdbc.sql("SELECT id, name, base_url AS baseUrl, search_domain AS searchDomain, source_type AS sourceType, enabled FROM source ORDER BY id DESC")
                .query().listOfRows();
    }

    @PostMapping("/sources")
    Map<String, Object> createSource(@Valid @RequestBody SourceInput input) {
        var id = jdbc.sql("INSERT INTO source(name, base_url, search_domain) VALUES (:name, :url, :domain)")
                .param("name", input.name()).param("url", input.baseUrl()).param("domain", input.searchDomain()).update();
        return Map.of("created", id == 1);
    }

    @GetMapping("/keywords")
    List<Map<String, Object>> keywords() {
        return jdbc.sql("SELECT id, phrase, enabled FROM keyword ORDER BY id DESC").query().listOfRows();
    }

    @PostMapping("/keywords")
    Map<String, Object> createKeyword(@Valid @RequestBody KeywordInput input) {
        var updated = jdbc.sql("INSERT INTO keyword(phrase) VALUES (:phrase)").param("phrase", input.phrase()).update();
        return Map.of("created", updated == 1);
    }

    record SourceInput(@NotBlank String name, @NotBlank String baseUrl, String searchDomain) {}
    record KeywordInput(@NotBlank String phrase) {}
}
