package com.policymind.article;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/articles")
public class ArticleIngestController {
    private final JdbcTemplate jdbc;

    ArticleIngestController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    List<Map<String, Object>> list(@RequestParam(defaultValue = "100") int limit) {
        int boundedLimit = Math.min(Math.max(limit, 1), 200);
        return jdbc.queryForList("""
                SELECT a.id, a.title, a.canonical_url AS canonicalUrl, a.category, a.published_at AS publishedAt,
                       a.captured_at AS capturedAt, a.content_text AS contentText, s.name AS sourceName
                FROM article a LEFT JOIN source s ON s.id = a.source_id
                ORDER BY a.captured_at DESC, a.id DESC LIMIT ?
                """, boundedLimit);
    }

    @PostMapping
    @Transactional
    Map<String, Object> ingest(@Valid @RequestBody ArticleInput input) {
        String canonicalUrl = normalize(input.canonicalUrl());
        String urlHash = sha256(canonicalUrl);
        var existing = jdbc.queryForList("SELECT id FROM article WHERE url_hash = ?", Long.class, urlHash);
        if (!existing.isEmpty()) {
            linkKeyword(existing.get(0), input.keywordId());
            return Map.of("id", existing.get(0), "status", "DUPLICATE");
        }
        String contentHash = input.contentText() == null ? null : sha256(input.contentText().trim());
        jdbc.update("INSERT INTO article(source_id, canonical_url, url_hash, content_hash, title, content_text, content_markdown, category, metadata_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                input.sourceId(), canonicalUrl, urlHash, contentHash, input.title(), input.contentText(), input.contentMarkdown(), input.category() == null ? "UNCLASSIFIED" : input.category(), input.metadata());
        Long id = jdbc.queryForObject("SELECT id FROM article WHERE url_hash = ?", Long.class, urlHash);
        linkKeyword(id, input.keywordId());
        return Map.of("id", id, "status", "CREATED");
    }

    private void linkKeyword(Long articleId, Long keywordId) {
        if (keywordId != null) jdbc.update("INSERT IGNORE INTO article_keyword(article_id, keyword_id) VALUES (?, ?)", articleId, keywordId);
    }

    private static String normalize(String url) {
        try {
            URI uri = URI.create(url.trim());
            if (uri.getScheme() == null || uri.getHost() == null) throw new IllegalArgumentException("canonicalUrl must be an absolute URL");
            return new URI(uri.getScheme().toLowerCase(), uri.getAuthority().toLowerCase(), uri.getPath(), uri.getQuery(), null).toString();
        } catch (Exception ex) { throw new IllegalArgumentException("canonicalUrl must be an absolute URL"); }
    }

    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    record ArticleInput(Long sourceId, Long keywordId, @NotBlank String canonicalUrl, String title, String contentText, String contentMarkdown, String category, String metadata) {}
}
