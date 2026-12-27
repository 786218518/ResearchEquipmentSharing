package edu.hebut.equipment.service;

import edu.hebut.equipment.config.ApiException;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.CategoryStatDto;
import edu.hebut.equipment.model.Dtos.FeedbackDto;
import edu.hebut.equipment.model.Dtos.FeedbackReplyRequest;
import edu.hebut.equipment.model.Dtos.FeedbackRequest;
import edu.hebut.equipment.model.Dtos.NameCountDto;
import edu.hebut.equipment.model.Dtos.NewsDto;
import edu.hebut.equipment.model.Dtos.NewsRequest;
import edu.hebut.equipment.model.Dtos.StatsDto;
import edu.hebut.equipment.model.Dtos.TopInstrumentDto;
import edu.hebut.equipment.model.Dtos.TrendPointDto;
import edu.hebut.equipment.model.Dtos.UserDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ContentService {
    private final JdbcTemplate jdbc;
    private final AuthService authService;
    private final Clock clock;

    public ContentService(JdbcTemplate jdbc, AuthService authService, Clock clock) {
        this.jdbc = jdbc;
        this.authService = authService;
        this.clock = clock;
    }

    public List<UserDto> listUsers() {
        return jdbc.query("""
                SELECT u.id, u.username, u.name, u.role, u.unit_id, un.name AS unit_name, u.enabled
                FROM users u
                LEFT JOIN units un ON un.id = u.unit_id
                ORDER BY u.id ASC
                """, (rs, i) -> new UserDto(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("name"),
                rs.getString("role"),
                rs.getObject("unit_id") == null ? null : rs.getLong("unit_id"),
                rs.getString("unit_name"),
                rs.getBoolean("enabled")
        ));
    }

    @Transactional
    public UserDto setUserEnabled(UserDto operator, Long targetId, boolean enabled) {
        UserDto target = authService.getUserById(targetId);
        if (Constants.ROLE_ADMIN.equals(target.role())) {
            throw ApiException.forbidden("不能修改主管部门账号状态");
        }
        if (operator.id().equals(targetId) && !enabled) {
            throw ApiException.badRequest("不能禁用当前登录账号");
        }
        jdbc.update("UPDATE users SET enabled = ? WHERE id = ?", enabled ? 1 : 0, targetId);
        if (!enabled) {
            // Immediately revoke all active tokens for disabled account.
            jdbc.update("DELETE FROM auth_tokens WHERE user_id = ?", targetId);
        }
        return authService.getUserById(targetId);
    }

    public List<NewsDto> listNews() {
        return jdbc.query(
                "SELECT id, title, content, created_at FROM news ORDER BY id DESC",
                (rs, i) -> new NewsDto(
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getString("content"),
                        BookingService.formatIso(rs.getTimestamp("created_at").toLocalDateTime())
                )
        );
    }

    @Transactional
    public NewsDto createNews(NewsRequest req) {
        String title = req.title().trim();
        String content = req.content().trim();
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO news (title, content, created_at) VALUES (?, ?, ?)",
                    new String[]{"id"}
            );
            ps.setString(1, title);
            ps.setString(2, content);
            ps.setTimestamp(3, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);
        return new NewsDto(keyHolder.getKey().longValue(), title, content, BookingService.formatIso(now));
    }

    @Transactional
    public FeedbackDto createFeedback(UserDto user, FeedbackRequest req) {
        String content = req.content().trim();
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO feedback (user_id, content, reply, created_at, replied_at) VALUES (?, ?, NULL, ?, NULL)",
                    new String[]{"id"}
            );
            ps.setLong(1, user.id());
            ps.setString(2, content);
            ps.setTimestamp(3, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);
        return new FeedbackDto(keyHolder.getKey().longValue(), user.name(), content, null, BookingService.formatIso(now));
    }

    public List<FeedbackDto> listFeedback(UserDto user) {
        String base = """
                SELECT f.id, u.name AS user_name, f.content, f.reply, f.created_at
                FROM feedback f
                JOIN users u ON u.id = f.user_id
                """;
        if (Constants.ROLE_ADMIN.equals(user.role())) {
            return jdbc.query(base + " ORDER BY f.id DESC", (rs, i) -> new FeedbackDto(
                    rs.getLong("id"),
                    rs.getString("user_name"),
                    rs.getString("content"),
                    rs.getString("reply"),
                    BookingService.formatIso(rs.getTimestamp("created_at").toLocalDateTime())
            ));
        }
        return jdbc.query(base + " WHERE f.user_id = ? ORDER BY f.id DESC", (rs, i) -> new FeedbackDto(
                rs.getLong("id"),
                rs.getString("user_name"),
                rs.getString("content"),
                rs.getString("reply"),
                BookingService.formatIso(rs.getTimestamp("created_at").toLocalDateTime())
        ), user.id());
    }

    @Transactional
    public FeedbackDto replyFeedback(Long id, FeedbackReplyRequest req) {
        String reply = req.reply().trim();
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = jdbc.update(
                "UPDATE feedback SET reply = ?, replied_at = ? WHERE id = ?",
                reply, Timestamp.valueOf(now), id
        );
        if (updated == 0) {
            throw ApiException.notFound("反馈记录不存在");
        }
        return jdbc.queryForObject("""
                SELECT f.id, u.name AS user_name, f.content, f.reply, f.created_at
                FROM feedback f
                JOIN users u ON u.id = f.user_id
                WHERE f.id = ?
                """, (rs, i) -> new FeedbackDto(
                rs.getLong("id"),
                rs.getString("user_name"),
                rs.getString("content"),
                rs.getString("reply"),
                BookingService.formatIso(rs.getTimestamp("created_at").toLocalDateTime())
        ), id);
    }

    public StatsDto getStats() {
        long instrumentCount = count("SELECT COUNT(*) FROM instruments WHERE review_status = 'APPROVED'");
        long unitCount = count("SELECT COUNT(*) FROM units");
        long bookingCount = count("SELECT COUNT(*) FROM bookings");
        long completedCount = count("SELECT COUNT(*) FROM bookings WHERE status = 'COMPLETED'");

        List<CategoryStatDto> categories = jdbc.query("""
                SELECT category AS name, COUNT(*) AS cnt
                FROM instruments
                WHERE review_status = 'APPROVED'
                GROUP BY category
                ORDER BY cnt DESC, category ASC
                """, (rs, i) -> new CategoryStatDto(rs.getString("name"), rs.getLong("cnt")));

        List<TopInstrumentDto> topInstruments = jdbc.query("""
                SELECT i.id, i.name, COUNT(b.id) AS cnt
                FROM instruments i
                LEFT JOIN bookings b ON b.instrument_id = i.id AND b.status IN ('PENDING', 'APPROVED', 'COMPLETED')
                WHERE i.review_status = 'APPROVED'
                GROUP BY i.id, i.name
                ORDER BY cnt DESC, i.id ASC
                LIMIT 5
                """, (rs, i) -> new TopInstrumentDto(rs.getLong("id"), rs.getString("name"), rs.getLong("cnt")));

        LocalDate today = LocalDate.now(clock);
        LocalDate startDay = today.minusDays(29);
        Map<String, Long> trendMap = new HashMap<>();
        jdbc.query("""
                SELECT b.booking_date AS d, COUNT(*) AS cnt
                FROM bookings b
                JOIN instruments i ON i.id = b.instrument_id
                WHERE i.review_status = 'APPROVED'
                  AND b.status IN ('PENDING', 'APPROVED', 'COMPLETED')
                  AND b.booking_date >= ?
                  AND b.booking_date <= ?
                GROUP BY b.booking_date
                """, rs -> {
            trendMap.put(rs.getDate("d").toLocalDate().toString(), rs.getLong("cnt"));
        }, Date.valueOf(startDay), Date.valueOf(today));

        List<TrendPointDto> trend = new ArrayList<>(30);
        for (int offset = 0; offset < 30; offset++) {
            String key = startDay.plusDays(offset).toString();
            trend.add(new TrendPointDto(key, trendMap.getOrDefault(key, 0L)));
        }

        List<NameCountDto> unitUsage = jdbc.query("""
                SELECT u.name AS name, COUNT(b.id) AS cnt
                FROM units u
                LEFT JOIN instruments i ON i.unit_id = u.id AND i.review_status = 'APPROVED'
                LEFT JOIN bookings b ON b.instrument_id = i.id AND b.status IN ('PENDING', 'APPROVED', 'COMPLETED')
                GROUP BY u.id, u.name
                ORDER BY cnt DESC, u.id ASC
                """, (rs, i) -> new NameCountDto(rs.getString("name"), rs.getLong("cnt")));

        Map<String, Long> statusMap = new HashMap<>();
        jdbc.query("""
                SELECT status, COUNT(*) AS cnt
                FROM instruments
                WHERE review_status = 'APPROVED'
                GROUP BY status
                """, rs -> {
            statusMap.put(rs.getString("status"), rs.getLong("cnt"));
        });
        List<NameCountDto> statusCounts = List.of(
                new NameCountDto(Constants.INSTRUMENT_AVAILABLE, statusMap.getOrDefault(Constants.INSTRUMENT_AVAILABLE, 0L)),
                new NameCountDto(Constants.INSTRUMENT_MAINTENANCE, statusMap.getOrDefault(Constants.INSTRUMENT_MAINTENANCE, 0L))
        );

        return new StatsDto(
                instrumentCount,
                unitCount,
                bookingCount,
                completedCount,
                categories,
                topInstruments,
                trend,
                unitUsage,
                statusCounts
        );
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }
}
