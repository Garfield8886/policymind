package com.policymind.task;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {
    private final JdbcTemplate jdbc;

    TaskController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    List<Map<String, Object>> list() {
        return jdbc.queryForList("SELECT id, name, enabled, cron_expression AS cronExpression, timezone, result_limit AS resultLimit, created_at AS createdAt FROM task ORDER BY id DESC");
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable long id) {
        var tasks = jdbc.queryForList("SELECT id, name, enabled, cron_expression AS cronExpression, timezone, result_limit AS resultLimit, classification_rules_json AS classificationRules, notification_config_json AS notificationConfig FROM task WHERE id = ?", id);
        if (tasks.isEmpty()) throw new IllegalArgumentException("Task not found");
        var task = tasks.get(0);
        task.put("sourceIds", jdbc.queryForList("SELECT source_id FROM task_source WHERE task_id = ?", Long.class, id));
        task.put("keywordIds", jdbc.queryForList("SELECT keyword_id FROM task_keyword WHERE task_id = ?", Long.class, id));
        return task;
    }

    @PostMapping
    @Transactional
    Map<String, Object> create(@Valid @RequestBody TaskInput input) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("INSERT INTO task(name, cron_expression, timezone, result_limit, classification_rules_json, notification_config_json) VALUES (?, ?, ?, ?, ?, ?)", new String[]{"id"});
            ps.setString(1, input.name());
            ps.setString(2, input.cronExpression() == null ? "0 0 22 * * ?" : input.cronExpression());
            ps.setString(3, input.timezone() == null ? "Asia/Shanghai" : input.timezone());
            ps.setInt(4, input.resultLimit() == null ? 10 : input.resultLimit());
            ps.setString(5, input.classificationRules());
            ps.setString(6, input.notificationConfig());
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) throw new IllegalStateException("Task ID was not generated");
        long taskId = key.longValue();
        input.sourceIds().forEach(sourceId -> jdbc.update("INSERT INTO task_source(task_id, source_id) VALUES (?, ?)", taskId, sourceId));
        input.keywordIds().forEach(keywordId -> jdbc.update("INSERT INTO task_keyword(task_id, keyword_id) VALUES (?, ?)", taskId, keywordId));
        return Map.of("id", taskId, "created", true);
    }

    @PostMapping("/{taskId}/sources/{sourceId}")
    @Transactional
    Map<String, Object> attachSource(@PathVariable long taskId, @PathVariable long sourceId) {
        var taskCount = jdbc.queryForObject("SELECT COUNT(*) FROM task WHERE id = ?", Integer.class, taskId);
        var sourceCount = jdbc.queryForObject("SELECT COUNT(*) FROM source WHERE id = ?", Integer.class, sourceId);
        if (taskCount == null || taskCount == 0) throw new IllegalArgumentException("Task not found");
        if (sourceCount == null || sourceCount == 0) throw new IllegalArgumentException("Source not found");
        jdbc.update("INSERT IGNORE INTO task_source(task_id, source_id) VALUES (?, ?)", taskId, sourceId);
        return Map.of("taskId", taskId, "sourceId", sourceId, "attached", true);
    }

    @PatchMapping("/{id}/schedule")
    Map<String, Object> updateSchedule(@PathVariable long id, @Valid @RequestBody ScheduleInput input) {
        String[] parts = input.time().split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);
        if (hour > 23 || minute > 59) throw new IllegalArgumentException("time must be HH:mm");
        int updated = jdbc.update("UPDATE task SET cron_expression = ? WHERE id = ?", "0 " + minute + " " + hour + " * * ?", id);
        if (updated == 0) throw new IllegalArgumentException("Task not found");
        return Map.of("id", id, "cronExpression", "0 " + minute + " " + hour + " * * ?", "time", input.time());
    }

    record TaskInput(
            @NotBlank String name,
            String cronExpression,
            String timezone,
            @Positive Integer resultLimit,
            String classificationRules,
            String notificationConfig,
            @NotEmpty List<@Positive Long> sourceIds,
            @NotEmpty List<@Positive Long> keywordIds) {}

    record ScheduleInput(@jakarta.validation.constraints.Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String time) {}
}
