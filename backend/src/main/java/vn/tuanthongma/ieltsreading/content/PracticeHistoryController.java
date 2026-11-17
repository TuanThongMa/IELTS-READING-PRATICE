package vn.tuanthongma.ieltsreading.content;

import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/reading/history")
class PracticeHistoryController {
    private static final int PAGE_SIZE = 20;
    private static final String PASSAGE_ATTEMPTS = """
            SELECT a.quiz_attempt_id AS attempt_id, 'PASSAGE' AS attempt_type,
                   a.passage_id AS content_id, p.title, CAST(p.part_number AS INTEGER) AS part_number, a.submitted_at,
                   a.mode, a.elapsed_seconds, CAST(NULL AS INTEGER) AS correct,
                   CAST(NULL AS INTEGER) AS total, CAST(NULL AS VARCHAR) AS band
            FROM quiz_attempts a
            JOIN passages p ON p.passage_id = a.passage_id
            WHERE a.user_id = ? AND a.status = 'SUBMITTED'
            """;
    private static final String FULL_TEST_ATTEMPTS = """
            SELECT a.reading_test_attempt_id AS attempt_id, 'FULL_TEST' AS attempt_type,
                   a.reading_test_id AS content_id, t.title, CAST(NULL AS INTEGER) AS part_number,
                   a.submitted_at, a.mode, a.elapsed_seconds, a.total_correct AS correct,
                   COALESCE(q.total_questions, 0) AS total, a.band_result_label AS band
            FROM reading_test_attempts a
            JOIN reading_tests t ON t.reading_test_id = a.reading_test_id
            LEFT JOIN (
                SELECT reading_test_id,
                       CAST(SUM(question_end_number - question_start_number + 1) AS INTEGER) AS total_questions
                FROM test_passages
                GROUP BY reading_test_id
            ) q ON q.reading_test_id = a.reading_test_id
            WHERE a.user_id = ? AND a.status = 'SUBMITTED'
            """;

    private final JdbcTemplate jdbc;
    private final PracticeResultController results;

    PracticeHistoryController(JdbcTemplate jdbc, PracticeResultController results) {
        this.jdbc = jdbc;
        this.results = results;
    }

    record AttemptRow(long id, String type, long contentId, String title, Integer partNumber,
                      OffsetDateTime submittedAt, String mode, int elapsedSeconds,
                      Integer correct, Integer total, String band) {}
    record Entry(long attemptId, String type, long contentId, String title, Integer partNumber,
                 OffsetDateTime submittedAt, String mode, int elapsedSeconds,
                 int correct, int total, double accuracy, String band) {}
    record Page(List<Entry> entries, int page, boolean hasMore) {}
    record PassageFilter(long id, String title, int partNumber) {}
    record TestFilter(long id, String title) {}
    record Filters(List<PassageFilter> passages, List<TestFilter> tests) {}

    @GetMapping("/filters")
    @Transactional(readOnly = true)
    Filters filters(Principal principal) {
        long userId = Long.parseLong(principal.getName());
        List<PassageFilter> passages = jdbc.query("""
                SELECT p.passage_id, p.title, p.part_number
                FROM passages p
                WHERE EXISTS (
                    SELECT 1 FROM quiz_attempts a
                    WHERE a.passage_id = p.passage_id AND a.user_id = ? AND a.status = 'SUBMITTED'
                )
                ORDER BY p.part_number, p.title, p.passage_id
                """, (row, index) -> new PassageFilter(row.getLong("passage_id"), row.getString("title"),
                row.getInt("part_number")), userId);
        List<TestFilter> tests = jdbc.query("""
                SELECT t.reading_test_id, t.title
                FROM reading_tests t
                WHERE EXISTS (
                    SELECT 1 FROM reading_test_attempts a
                    WHERE a.reading_test_id = t.reading_test_id AND a.user_id = ? AND a.status = 'SUBMITTED'
                )
                ORDER BY t.title, t.reading_test_id
                """, (row, index) -> new TestFilter(row.getLong("reading_test_id"), row.getString("title")), userId);
        return new Filters(passages, tests);
    }

    @GetMapping
    @Transactional(readOnly = true)
    Page history(@RequestParam(required = false) Long passageId,
                 @RequestParam(required = false) Long testId,
                 @RequestParam(defaultValue = "0") int page, Principal principal) {
        if (page < 0 || page > 10000 || (passageId != null && passageId <= 0)
                || (testId != null && testId <= 0) || (passageId != null && testId != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        long userId = Long.parseLong(principal.getName());
        List<Object> parameters = new ArrayList<>();
        List<String> sources = new ArrayList<>(2);
        if (testId == null) {
            String sql = PASSAGE_ATTEMPTS;
            parameters.add(userId);
            if (passageId != null) {
                sql += " AND a.passage_id = ?";
                parameters.add(passageId);
            }
            sources.add(sql);
        }
        if (passageId == null) {
            String sql = FULL_TEST_ATTEMPTS;
            parameters.add(userId);
            if (testId != null) {
                sql += " AND a.reading_test_id = ?";
                parameters.add(testId);
            }
            sources.add(sql);
        }

        String query = "SELECT history.attempt_id, history.attempt_type, history.content_id, history.title, "
                + "history.part_number, history.submitted_at, history.mode, history.elapsed_seconds, "
                + "history.correct, history.total, history.band FROM (" + String.join(" UNION ALL ", sources)
                + ") history ORDER BY history.submitted_at DESC, history.attempt_id DESC, history.attempt_type "
                + "LIMIT ? OFFSET ?";
        parameters.add(PAGE_SIZE + 1);
        parameters.add(page * PAGE_SIZE);
        List<AttemptRow> rows = jdbc.query(query, (row, index) -> new AttemptRow(
                row.getLong("attempt_id"), row.getString("attempt_type"), row.getLong("content_id"),
                row.getString("title"), row.getObject("part_number", Integer.class),
                row.getObject("submitted_at", OffsetDateTime.class), row.getString("mode"),
                row.getInt("elapsed_seconds"), row.getObject("correct", Integer.class),
                row.getObject("total", Integer.class), row.getString("band")), parameters.toArray());

        List<Entry> entries = rows.stream().limit(PAGE_SIZE).map(row -> {
            if ("PASSAGE".equals(row.type())) {
                var result = results.result(row.id(), principal);
                return new Entry(row.id(), row.type(), row.contentId(), row.title(), row.partNumber(),
                        row.submittedAt(), row.mode(), row.elapsedSeconds(), result.correct(), result.total(),
                        result.accuracy(), null);
            }
            int correct = row.correct() == null ? 0 : row.correct();
            int total = row.total() == null ? 0 : row.total();
            return new Entry(row.id(), row.type(), row.contentId(), row.title(), row.partNumber(),
                    row.submittedAt(), row.mode(), row.elapsedSeconds(), correct, total,
                    total == 0 ? 0 : correct * 100.0 / total, row.band());
        }).toList();
        return new Page(entries, page, rows.size() > PAGE_SIZE);
    }
}
