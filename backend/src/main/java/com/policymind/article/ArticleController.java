package com.policymind.article;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/articles")
public class ArticleController {
    private final JdbcTemplate jdbc;

    ArticleController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    List<Map<String, Object>> list(@RequestParam(defaultValue = "100") int limit) {
        int boundedLimit = Math.min(Math.max(limit, 1), 200);
        return jdbc.queryForList("""
                SELECT a.id, a.title, a.canonical_url AS canonicalUrl, a.category, a.published_at AS publishedAt,
                       a.captured_at AS capturedAt, a.content_text AS contentText, s.name AS sourceName,
                       GROUP_CONCAT(DISTINCT k.phrase ORDER BY k.id SEPARATOR '、') AS keywords
                FROM article a LEFT JOIN source s ON s.id = a.source_id
                LEFT JOIN article_keyword ak ON ak.article_id = a.id
                LEFT JOIN keyword k ON k.id = ak.keyword_id
                GROUP BY a.id, a.title, a.canonical_url, a.category, a.published_at, a.captured_at, a.content_text, s.name
                ORDER BY a.captured_at DESC, a.id DESC LIMIT ?
                """, boundedLimit);
    }
}
