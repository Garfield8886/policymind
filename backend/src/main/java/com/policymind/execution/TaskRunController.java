package com.policymind.execution;

import java.sql.PreparedStatement;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Creates user-requested runs. The agent claims and executes them asynchronously. */
@RestController
@RequestMapping("/api/v1/tasks")
public class TaskRunController {
    private final JdbcTemplate jdbc;

    TaskRunController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PostMapping("/{taskId}/runs")
    Map<String, Object> queue(@PathVariable long taskId) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM task WHERE id = ? AND enabled = 1", Integer.class, taskId);
        if (exists == null || exists == 0) throw new IllegalArgumentException("Enabled task not found");
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO task_run(task_id, status) VALUES (?, 'QUEUED')", new String[]{"id"});
            ps.setLong(1, taskId);
            return ps;
        }, keys);
        Number id = keys.getKey();
        return Map.of("runId", id == null ? 0 : id.longValue(), "status", "QUEUED");
    }
}
