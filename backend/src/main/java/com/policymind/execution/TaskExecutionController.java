package com.policymind.execution;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Internal read model consumed by the collection agent; not exposed to the management UI. */
@RestController
@RequestMapping("/internal/v1/tasks")
public class TaskExecutionController {
    private final JdbcTemplate jdbc;

    TaskExecutionController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    List<Map<String, Object>> enabledTasks() {
        List<Map<String, Object>> tasks = jdbc.queryForList("SELECT id, name, cron_expression AS cronExpression, timezone, result_limit AS resultLimit FROM task WHERE enabled = 1 ORDER BY id");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> task : tasks) {
            long taskId = ((Number) task.get("id")).longValue();
            Map<String, Object> output = new LinkedHashMap<>(task);
            output.put("sources", jdbc.queryForList("SELECT s.id, s.name, s.base_url AS baseUrl, s.search_domain AS searchDomain FROM source s JOIN task_source ts ON ts.source_id = s.id WHERE ts.task_id = ? AND s.enabled = 1", taskId));
            output.put("keywords", jdbc.queryForList("SELECT k.id, k.phrase FROM keyword k JOIN task_keyword tk ON tk.keyword_id = k.id WHERE tk.task_id = ? AND k.enabled = 1", taskId));
            result.add(output);
        }
        return result;
    }

    @GetMapping("/run-requests")
    List<Map<String, Object>> queuedRuns() {
        return jdbc.queryForList("SELECT id AS runId, task_id AS taskId FROM task_run WHERE status = 'QUEUED' ORDER BY id LIMIT 10");
    }

    @PostMapping("/run-requests/{runId}/claim")
    Map<String, Object> claim(@PathVariable long runId) {
        int claimed = jdbc.update("UPDATE task_run SET status = 'RUNNING', started_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 'QUEUED'", runId);
        return Map.of("claimed", claimed == 1);
    }

    @PostMapping("/run-requests/{runId}/complete")
    Map<String, Object> complete(@PathVariable long runId, @RequestBody Map<String, Object> input) {
        String status = "SUCCEEDED".equals(input.get("status")) ? "SUCCEEDED" : "FAILED";
        jdbc.update("UPDATE task_run SET status = ?, finished_at = CURRENT_TIMESTAMP, discovered_count = ?, inserted_count = ?, duplicate_count = ?, error_message = ? WHERE id = ?",
                status, number(input, "discovered"), number(input, "created"), number(input, "duplicates"), input.get("error"), runId);
        return Map.of("id", runId, "status", status);
    }

    private int number(Map<String, Object> input, String key) {
        Object value = input.get(key);
        return value instanceof Number number ? number.intValue() : 0;
    }
}
