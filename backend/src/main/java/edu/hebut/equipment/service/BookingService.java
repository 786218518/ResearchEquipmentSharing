package edu.hebut.equipment.service;

import edu.hebut.equipment.config.ApiException;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.BookingDto;
import edu.hebut.equipment.model.Dtos.CreateBookingRequest;
import edu.hebut.equipment.model.Dtos.RatingDto;
import edu.hebut.equipment.model.Dtos.RatingRequest;
import edu.hebut.equipment.model.Dtos.ReviewRequest;
import edu.hebut.equipment.model.Dtos.UserDto;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class BookingService {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final ZoneOffset BEIJING_OFFSET = ZoneOffset.ofHours(8);

    private static final String BOOKING_SELECT = """
            SELECT b.id, b.instrument_id, i.name AS instrument_name, u.name AS unit_name,
                   usr.name AS user_name, b.booking_date, b.start_time, b.end_time,
                   b.purpose, b.status, b.reason,
                   CASE WHEN EXISTS (SELECT 1 FROM ratings r WHERE r.booking_id = b.id) THEN 1 ELSE 0 END AS reviewed
            FROM bookings b
            JOIN instruments i ON i.id = b.instrument_id
            JOIN units u ON u.id = i.unit_id
            JOIN users usr ON usr.id = b.user_id
            """;

    private static final RowMapper<BookingDto> BOOKING_MAPPER = (rs, i) -> new BookingDto(
            rs.getLong("id"),
            rs.getLong("instrument_id"),
            rs.getString("instrument_name"),
            rs.getString("unit_name"),
            rs.getString("user_name"),
            rs.getDate("booking_date").toLocalDate().toString(),
            rs.getString("start_time"),
            rs.getString("end_time"),
            rs.getString("purpose"),
            rs.getString("status"),
            rs.getString("reason"),
            rs.getInt("reviewed") == 1
    );

    private final JdbcTemplate jdbc;
    private final InstrumentService instrumentService;
    private final Clock clock;

    public BookingService(JdbcTemplate jdbc, InstrumentService instrumentService, Clock clock) {
        this.jdbc = jdbc;
        this.instrumentService = instrumentService;
        this.clock = clock;
    }

    @Transactional
    public BookingDto create(UserDto user, CreateBookingRequest req) {
        LocalDate date = instrumentService.parseDate(req.date().trim());
        LocalTime start = instrumentService.parseWholeHour(req.start(), "预约开始时段");
        LocalTime end = start.plusHours(1);
        String purpose = req.purpose().trim();
        if (purpose.isEmpty()) {
            throw ApiException.badRequest("请填写预约用途");
        }

        // Row-level lock on instrument serializes concurrent bookings for the same instrument.
        List<LockedInstrument> locked = jdbc.query(
                "SELECT id, unit_id, status, review_status, open_start, open_end FROM instruments WHERE id = ? FOR UPDATE",
                (rs, i) -> new LockedInstrument(
                        rs.getLong("id"),
                        rs.getLong("unit_id"),
                        rs.getString("status"),
                        rs.getString("review_status"),
                        rs.getString("open_start"),
                        rs.getString("open_end")
                ),
                req.instrumentId()
        );
        if (locked.isEmpty()) {
            throw ApiException.notFound("仪器不存在");
        }
        LockedInstrument inst = locked.get(0);
        if (!Constants.REVIEW_APPROVED.equals(inst.reviewStatus())) {
            throw ApiException.badRequest("该仪器尚未审核通过，暂不可预约");
        }
        if (!Constants.INSTRUMENT_AVAILABLE.equals(inst.status())) {
            throw ApiException.badRequest("该仪器正在维护中，暂不可预约");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate maxDate = today.plusDays(29);
        if (date.isBefore(today) || date.isAfter(maxDate)) {
            throw ApiException.badRequest("仅支持预约今天起含今天共30天内的时段");
        }
        if (!LocalDateTime.of(date, start).isAfter(now)) {
            throw ApiException.badRequest("该时段已过去，请选择未开始的时段");
        }

        LocalTime openStart = LocalTime.parse(inst.openStart(), TIME_FMT);
        LocalTime openEnd = LocalTime.parse(inst.openEnd(), TIME_FMT);
        if (start.isBefore(openStart) || !end.isAfter(start) || end.isAfter(openEnd)) {
            throw ApiException.badRequest("所选时段不在仪器开放时间内");
        }

        String startStr = start.format(TIME_FMT);
        String endStr = end.format(TIME_FMT);
        Integer conflicts = jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE instrument_id = ? AND booking_date = ? AND start_time = ? AND status IN ('PENDING', 'APPROVED', 'COMPLETED')",
                Integer.class,
                inst.id(), Date.valueOf(date), startStr
        );
        if (conflicts != null && conflicts > 0) {
            throw ApiException.conflict("该时段已被预约，请选择其他时段");
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement("""
                        INSERT INTO bookings (
                            instrument_id, user_id, booking_date, start_time, end_time,
                            purpose, status, reason, active_slot, created_at, updated_at
                        ) VALUES (?, ?, ?, ?, ?, ?, 'PENDING', NULL, 1, ?, ?)
                        """, new String[]{"id"});
                ps.setLong(1, inst.id());
                ps.setLong(2, user.id());
                ps.setDate(3, Date.valueOf(date));
                ps.setString(4, startStr);
                ps.setString(5, endStr);
                ps.setString(6, purpose);
                ps.setTimestamp(7, Timestamp.valueOf(now));
                ps.setTimestamp(8, Timestamp.valueOf(now));
                return ps;
            }, keyHolder);
        } catch (DuplicateKeyException ex) {
            throw ApiException.conflict("该时段已被预约，请选择其他时段");
        }

        Long bookingId = keyHolder.getKey().longValue();
        return findById(bookingId);
    }

    public List<BookingDto> listForUser(UserDto user) {
        if (Constants.ROLE_ADMIN.equals(user.role())) {
            return jdbc.query(BOOKING_SELECT + " ORDER BY b.id DESC", BOOKING_MAPPER);
        }
        if (Constants.ROLE_UNIT.equals(user.role())) {
            if (user.unitId() == null) {
                return List.of();
            }
            return jdbc.query(
                    BOOKING_SELECT + " WHERE i.unit_id = ? ORDER BY b.id DESC",
                    BOOKING_MAPPER,
                    user.unitId()
            );
        }
        return jdbc.query(
                BOOKING_SELECT + " WHERE b.user_id = ? ORDER BY b.id DESC",
                BOOKING_MAPPER,
                user.id()
        );
    }

    @Transactional
    public BookingDto review(UserDto user, Long id, ReviewRequest req) {
        BookingMeta meta = findMetaForUpdate(id);
        if (user.unitId() == null || !user.unitId().equals(meta.unitId())) {
            throw ApiException.forbidden("只能审批本单位仪器的预约");
        }
        if (!Constants.BOOKING_PENDING.equals(meta.status())) {
            throw ApiException.badRequest("当前状态不可审批");
        }
        boolean approved = Boolean.TRUE.equals(req.approved());
        String reason = req.reason() == null ? null : req.reason().trim();
        if (!approved && (reason == null || reason.isEmpty())) {
            throw ApiException.badRequest("拒绝预约时必须填写原因");
        }

        String nextStatus = approved ? Constants.BOOKING_APPROVED : Constants.BOOKING_REJECTED;
        Integer activeSlot = approved ? 1 : null;
        String finalReason = approved ? null : reason;
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = jdbc.update(
                "UPDATE bookings SET status = ?, reason = ?, active_slot = ?, updated_at = ? WHERE id = ? AND status = 'PENDING'",
                nextStatus, finalReason, activeSlot, Timestamp.valueOf(now), id
        );
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变更，请刷新后重试");
        }
        return findById(id);
    }

    @Transactional
    public BookingDto cancel(UserDto user, Long id) {
        BookingMeta meta = findMetaForUpdate(id);
        if (!meta.userId().equals(user.id())) {
            throw ApiException.forbidden("只能取消本人的预约");
        }
        if (!Constants.BOOKING_PENDING.equals(meta.status())) {
            throw ApiException.badRequest("仅待审批预约可以取消");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = jdbc.update(
                "UPDATE bookings SET status = 'CANCELLED', active_slot = NULL, updated_at = ? WHERE id = ? AND user_id = ? AND status = 'PENDING'",
                Timestamp.valueOf(now), id, user.id()
        );
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变更，请刷新后重试");
        }
        return findById(id);
    }

    @Transactional
    public BookingDto complete(UserDto user, Long id) {
        BookingMeta meta = findMetaForUpdate(id);
        if (user.unitId() == null || !user.unitId().equals(meta.unitId())) {
            throw ApiException.forbidden("只能确认本单位仪器的预约完成");
        }
        if (!Constants.BOOKING_APPROVED.equals(meta.status())) {
            throw ApiException.badRequest("仅已通过预约可以确认完成");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = jdbc.update(
                "UPDATE bookings SET status = 'COMPLETED', updated_at = ? WHERE id = ? AND status = 'APPROVED'",
                Timestamp.valueOf(now), id
        );
        if (updated == 0) {
            throw ApiException.conflict("预约状态已变更，请刷新后重试");
        }
        return findById(id);
    }

    @Transactional
    public RatingDto rate(UserDto user, Long id, RatingRequest req) {
        BookingMeta meta = findMeta(id);
        if (!meta.userId().equals(user.id())) {
            throw ApiException.forbidden("只能评价本人的预约");
        }
        if (!Constants.BOOKING_COMPLETED.equals(meta.status())) {
            throw ApiException.badRequest("仅已完成的预约可以评价");
        }
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ratings WHERE booking_id = ?",
                Integer.class,
                id
        );
        if (exists != null && exists > 0) {
            throw ApiException.conflict("该预约已评价，不可重复评价");
        }
        String comment = req.comment() == null ? "" : req.comment().trim();
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO ratings (booking_id, instrument_id, user_id, score, comment, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                        new String[]{"id"}
                );
                ps.setLong(1, id);
                ps.setLong(2, meta.instrumentId());
                ps.setLong(3, user.id());
                ps.setInt(4, req.score());
                ps.setString(5, comment);
                ps.setTimestamp(6, Timestamp.valueOf(now));
                return ps;
            }, keyHolder);
        } catch (DuplicateKeyException ex) {
            throw ApiException.conflict("该预约已评价，不可重复评价");
        }
        Long ratingId = keyHolder.getKey().longValue();
        return new RatingDto(ratingId, user.name(), req.score(), comment, formatIso(now));
    }

    public List<RatingDto> listInstrumentRatings(Long instrumentId) {
        var inst = instrumentService.findRawById(instrumentId);
        if (!Constants.REVIEW_APPROVED.equals(inst.reviewStatus())) {
            throw ApiException.notFound("仪器不存在");
        }
        return jdbc.query("""
                SELECT r.id, u.name AS user_name, r.score, r.comment, r.created_at
                FROM ratings r
                JOIN users u ON u.id = r.user_id
                WHERE r.instrument_id = ?
                ORDER BY r.id DESC
                """, (rs, i) -> new RatingDto(
                rs.getLong("id"),
                rs.getString("user_name"),
                rs.getInt("score"),
                rs.getString("comment"),
                formatIso(rs.getTimestamp("created_at").toLocalDateTime())
        ), instrumentId);
    }

    private BookingDto findById(Long id) {
        List<BookingDto> list = jdbc.query(BOOKING_SELECT + " WHERE b.id = ?", BOOKING_MAPPER, id);
        if (list.isEmpty()) {
            throw ApiException.notFound("预约记录不存在");
        }
        return list.get(0);
    }

    private BookingMeta findMetaForUpdate(Long id) {
        List<BookingMeta> list = jdbc.query("""
                SELECT b.id, b.instrument_id, i.unit_id, b.user_id, b.status
                FROM bookings b
                JOIN instruments i ON i.id = b.instrument_id
                WHERE b.id = ?
                FOR UPDATE
                """, (rs, i) -> new BookingMeta(
                rs.getLong("id"),
                rs.getLong("instrument_id"),
                rs.getLong("unit_id"),
                rs.getLong("user_id"),
                rs.getString("status")
        ), id);
        if (list.isEmpty()) {
            throw ApiException.notFound("预约记录不存在");
        }
        return list.get(0);
    }

    private BookingMeta findMeta(Long id) {
        List<BookingMeta> list = jdbc.query("""
                SELECT b.id, b.instrument_id, i.unit_id, b.user_id, b.status
                FROM bookings b
                JOIN instruments i ON i.id = b.instrument_id
                WHERE b.id = ?
                """, (rs, i) -> new BookingMeta(
                rs.getLong("id"),
                rs.getLong("instrument_id"),
                rs.getLong("unit_id"),
                rs.getLong("user_id"),
                rs.getString("status")
        ), id);
        if (list.isEmpty()) {
            throw ApiException.notFound("预约记录不存在");
        }
        return list.get(0);
    }

    public static String formatIso(LocalDateTime dt) {
        return OffsetDateTime.of(dt, BEIJING_OFFSET).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private record LockedInstrument(
            Long id,
            Long unitId,
            String status,
            String reviewStatus,
            String openStart,
            String openEnd
    ) {
    }

    private record BookingMeta(Long id, Long instrumentId, Long unitId, Long userId, String status) {
    }
}
