package edu.hebut.equipment.service;

import edu.hebut.equipment.config.ApiException;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.InstrumentDto;
import edu.hebut.equipment.model.Dtos.InstrumentRequest;
import edu.hebut.equipment.model.Dtos.ManageInstrumentPageResponse;
import edu.hebut.equipment.model.Dtos.PageResponse;
import edu.hebut.equipment.model.Dtos.ReviewRequest;
import edu.hebut.equipment.model.Dtos.SlotDto;
import edu.hebut.equipment.model.Dtos.UnitDto;
import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.model.PageUtils;
import edu.hebut.equipment.model.PageUtils.PageQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class InstrumentService {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private static final String INSTRUMENT_SELECT = """
            SELECT i.id, i.name, i.model, i.category, i.unit_id, u.name AS unit_name,
                   i.lab, i.campus, i.location, i.description, i.specs, i.image_key,
                   i.status, i.review_status, i.reason, i.open_start, i.open_end,
                   COALESCE((SELECT AVG(r.score * 1.0) FROM ratings r WHERE r.instrument_id = i.id), 0) AS avg_rating,
                   (SELECT COUNT(*) FROM ratings r WHERE r.instrument_id = i.id) AS review_count,
                   (SELECT COUNT(*) FROM bookings b WHERE b.instrument_id = i.id AND b.status IN ('PENDING', 'APPROVED', 'COMPLETED')) AS booking_count
            FROM instruments i
            JOIN units u ON u.id = i.unit_id
            """;

    private static final Set<String> VALID_REVIEW_STATUSES = Set.of(
            Constants.REVIEW_PENDING,
            Constants.REVIEW_APPROVED,
            Constants.REVIEW_REJECTED
    );

    private static final Set<String> VALID_PUBLIC_SORTS = Set.of("popular", "latest", "rating");

    private static final String HOURS_TABLE_SQL = """
            (
                SELECT '00:00' AS slot_start UNION ALL SELECT '01:00' UNION ALL SELECT '02:00' UNION ALL
                SELECT '03:00' UNION ALL SELECT '04:00' UNION ALL SELECT '05:00' UNION ALL
                SELECT '06:00' UNION ALL SELECT '07:00' UNION ALL SELECT '08:00' UNION ALL
                SELECT '09:00' UNION ALL SELECT '10:00' UNION ALL SELECT '11:00' UNION ALL
                SELECT '12:00' UNION ALL SELECT '13:00' UNION ALL SELECT '14:00' UNION ALL
                SELECT '15:00' UNION ALL SELECT '16:00' UNION ALL SELECT '17:00' UNION ALL
                SELECT '18:00' UNION ALL SELECT '19:00' UNION ALL SELECT '20:00' UNION ALL
                SELECT '21:00' UNION ALL SELECT '22:00' UNION ALL SELECT '23:00'
            ) hs
            """;

    private static final RowMapper<InstrumentDto> INSTRUMENT_MAPPER = (rs, i) -> {
        double rawRating = rs.getDouble("avg_rating");
        double rating = rs.getLong("review_count") == 0
                ? 0.0
                : BigDecimal.valueOf(rawRating).setScale(1, RoundingMode.HALF_UP).doubleValue();
        return new InstrumentDto(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("model"),
                rs.getString("category"),
                rs.getLong("unit_id"),
                rs.getString("unit_name"),
                rs.getString("lab"),
                rs.getString("campus"),
                rs.getString("location"),
                rs.getString("description"),
                rs.getString("specs"),
                rs.getString("image_key"),
                rs.getString("status"),
                rs.getString("review_status"),
                rs.getString("reason"),
                rs.getString("open_start"),
                rs.getString("open_end"),
                rating,
                rs.getLong("review_count"),
                rs.getLong("booking_count")
        );
    };

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public InstrumentService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public List<UnitDto> listUnits() {
        return jdbc.query(
                "SELECT id, name FROM units ORDER BY id ASC",
                (rs, i) -> new UnitDto(rs.getLong("id"), rs.getString("name"))
        );
    }

    public List<InstrumentDto> listPublic(
            String q,
            String category,
            Long unitId,
            String campus,
            String dateStr,
            String status
    ) {
        SqlFilter filter = buildPublicFilter(q, category, unitId, campus, dateStr, status);
        if (filter.alwaysEmpty()) {
            return List.of();
        }
        String sql = INSTRUMENT_SELECT + filter.whereSql() + " ORDER BY i.id ASC";
        return jdbc.query(sql, INSTRUMENT_MAPPER, filter.params().toArray());
    }

    public PageResponse<InstrumentDto> listPublicPage(
            String q,
            String category,
            Long unitId,
            String campus,
            String dateStr,
            String status,
            String sort,
            Integer pageParam,
            Integer sizeParam
    ) {
        PageQuery pq = PageUtils.validate(pageParam, sizeParam);
        String orderBy = resolvePublicOrderBy(sort);
        SqlFilter filter = buildPublicFilter(q, category, unitId, campus, dateStr, status);
        if (filter.alwaysEmpty()) {
            return new PageResponse<>(List.of(), pq.page(), pq.size(), 0L, 0);
        }

        Long totalObj = jdbc.queryForObject(
                "SELECT COUNT(*) FROM instruments i" + filter.whereSql(),
                Long.class,
                filter.params().toArray()
        );
        long total = totalObj == null ? 0L : totalObj;
        int totalPages = PageUtils.computeTotalPages(total, pq.size());
        if (total == 0 || pq.offset() >= total) {
            return new PageResponse<>(List.of(), pq.page(), pq.size(), total, totalPages);
        }

        List<Object> pageParams = new ArrayList<>(filter.params());
        pageParams.add(pq.size());
        pageParams.add(pq.offset());
        String dataSql = "SELECT * FROM (" + INSTRUMENT_SELECT + filter.whereSql() + ") t"
                + " ORDER BY " + orderBy
                + " LIMIT ? OFFSET ?";
        List<InstrumentDto> items = jdbc.query(dataSql, INSTRUMENT_MAPPER, pageParams.toArray());
        return new PageResponse<>(items, pq.page(), pq.size(), total, totalPages);
    }

    private String resolvePublicOrderBy(String sort) {
        String s = (sort == null || sort.isBlank()) ? "popular" : sort.trim();
        if (!VALID_PUBLIC_SORTS.contains(s)) {
            throw ApiException.badRequest("排序参数无效，仅支持 popular、latest 或 rating");
        }
        return switch (s) {
            case "latest" -> "t.id DESC";
            case "rating" -> "ROUND(t.avg_rating, 1) DESC, t.review_count DESC, t.id ASC";
            default -> "t.booking_count DESC, t.id ASC";
        };
    }

    private SqlFilter buildPublicFilter(
            String q,
            String category,
            Long unitId,
            String campus,
            String dateStr,
            String status
    ) {
        StringBuilder where = new StringBuilder(" WHERE i.review_status = 'APPROVED'");
        List<Object> params = new ArrayList<>();

        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim() + "%";
            where.append(" AND (i.name LIKE ? OR i.model LIKE ? OR i.description LIKE ?)");
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (category != null && !category.isBlank()) {
            where.append(" AND i.category = ?");
            params.add(category.trim());
        }
        if (unitId != null) {
            where.append(" AND i.unit_id = ?");
            params.add(unitId);
        }
        if (campus != null && !campus.isBlank()) {
            where.append(" AND i.campus = ?");
            params.add(campus.trim());
        }
        if (status != null && !status.isBlank()) {
            String s = status.trim();
            if (!Constants.VALID_INSTRUMENT_STATUSES.contains(s)) {
                throw ApiException.badRequest("仪器状态参数无效");
            }
            where.append(" AND i.status = ?");
            params.add(s);
        }
        if (dateStr != null && !dateStr.isBlank()) {
            LocalDate date = parseDate(dateStr.trim());
            LocalDateTime now = LocalDateTime.now(clock);
            LocalDate today = now.toLocalDate();
            LocalDate maxDate = today.plusDays(29);
            if (date.isBefore(today) || date.isAfter(maxDate)) {
                return new SqlFilter(where.toString(), params, true);
            }
            String minSlotStart;
            if (date.equals(today)) {
                int nextHour = now.getHour() + 1;
                if (nextHour >= 24) {
                    return new SqlFilter(where.toString(), params, true);
                }
                minSlotStart = LocalTime.of(nextHour, 0).format(TIME_FMT);
            } else {
                minSlotStart = "00:00";
            }
            where.append(" AND i.status = 'AVAILABLE'");
            where.append(" AND EXISTS (SELECT 1 FROM ").append(HOURS_TABLE_SQL)
                    .append(" WHERE hs.slot_start >= i.open_start")
                    .append(" AND hs.slot_start < i.open_end")
                    .append(" AND hs.slot_start >= ?")
                    .append(" AND NOT EXISTS (SELECT 1 FROM bookings b")
                    .append(" WHERE b.instrument_id = i.id")
                    .append(" AND b.booking_date = ?")
                    .append(" AND b.start_time = hs.slot_start")
                    .append(" AND b.status IN ('PENDING', 'APPROVED', 'COMPLETED')))");
            params.add(minSlotStart);
            params.add(Date.valueOf(date));
        }
        return new SqlFilter(where.toString(), params, false);
    }

    private record SqlFilter(String whereSql, List<Object> params, boolean alwaysEmpty) {
    }

    public InstrumentDto getById(Long id, UserDto currentUser) {
        InstrumentDto inst = findRawById(id);
        if (Constants.REVIEW_APPROVED.equals(inst.reviewStatus())) {
            return inst;
        }
        if (currentUser != null) {
            if (Constants.ROLE_ADMIN.equals(currentUser.role())) {
                return inst;
            }
            if (Constants.ROLE_UNIT.equals(currentUser.role())
                    && currentUser.unitId() != null
                    && currentUser.unitId().equals(inst.unitId())) {
                return inst;
            }
        }
        throw ApiException.notFound("仪器不存在");
    }

    public List<InstrumentDto> listManage(UserDto user) {
        if (Constants.ROLE_ADMIN.equals(user.role())) {
            return jdbc.query(INSTRUMENT_SELECT + " ORDER BY i.id DESC", INSTRUMENT_MAPPER);
        }
        if (Constants.ROLE_UNIT.equals(user.role())) {
            if (user.unitId() == null) {
                return List.of();
            }
            return jdbc.query(
                    INSTRUMENT_SELECT + " WHERE i.unit_id = ? ORDER BY i.id DESC",
                    INSTRUMENT_MAPPER,
                    user.unitId()
            );
        }
        throw ApiException.forbidden("无权查看管理仪器列表");
    }

    public ManageInstrumentPageResponse listManagePage(
            UserDto user,
            String reviewStatus,
            Integer pageParam,
            Integer sizeParam
    ) {
        boolean isAdmin = Constants.ROLE_ADMIN.equals(user.role());
        boolean isUnit = Constants.ROLE_UNIT.equals(user.role());
        if (!isAdmin && !isUnit) {
            throw ApiException.forbidden("无权查看管理仪器列表");
        }
        PageQuery pq = PageUtils.validate(pageParam, sizeParam);
        String statusFilter = null;
        if (reviewStatus != null && !reviewStatus.isBlank()) {
            String trimmed = reviewStatus.trim();
            if (!VALID_REVIEW_STATUSES.contains(trimmed)) {
                throw ApiException.badRequest("审核状态参数无效，仅支持 PENDING、APPROVED 或 REJECTED");
            }
            statusFilter = trimmed;
        }
        if (isUnit && user.unitId() == null) {
            return new ManageInstrumentPageResponse(List.of(), pq.page(), pq.size(), 0L, 0, 0L, 0L);
        }

        StringBuilder scopeWhere = new StringBuilder();
        List<Object> scopeParams = new ArrayList<>();
        if (isUnit) {
            scopeWhere.append(" WHERE i.unit_id = ?");
            scopeParams.add(user.unitId());
        }

        long[] counts = jdbc.queryForObject(
                """
                SELECT
                    COALESCE(SUM(CASE WHEN i.review_status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_count,
                    COALESCE(SUM(CASE WHEN i.review_status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS approved_count
                FROM instruments i
                """ + scopeWhere,
                (rs, i) -> new long[]{rs.getLong("pending_count"), rs.getLong("approved_count")},
                scopeParams.toArray()
        );
        long pendingCount = counts == null ? 0L : counts[0];
        long approvedCount = counts == null ? 0L : counts[1];

        StringBuilder filterWhere = new StringBuilder(scopeWhere);
        List<Object> filterParams = new ArrayList<>(scopeParams);
        if (statusFilter != null) {
            filterWhere.append(filterWhere.isEmpty() ? " WHERE " : " AND ")
                    .append("i.review_status = ?");
            filterParams.add(statusFilter);
        }

        Long totalObj = jdbc.queryForObject(
                "SELECT COUNT(*) FROM instruments i" + filterWhere,
                Long.class,
                filterParams.toArray()
        );
        long total = totalObj == null ? 0L : totalObj;
        int totalPages = PageUtils.computeTotalPages(total, pq.size());
        if (total == 0 || pq.offset() >= total) {
            return new ManageInstrumentPageResponse(
                    List.of(), pq.page(), pq.size(), total, totalPages, pendingCount, approvedCount
            );
        }

        List<Object> pageParams = new ArrayList<>(filterParams);
        pageParams.add(pq.size());
        pageParams.add(pq.offset());
        List<InstrumentDto> items = jdbc.query(
                INSTRUMENT_SELECT + filterWhere + " ORDER BY i.id DESC LIMIT ? OFFSET ?",
                INSTRUMENT_MAPPER,
                pageParams.toArray()
        );
        return new ManageInstrumentPageResponse(
                items, pq.page(), pq.size(), total, totalPages, pendingCount, approvedCount
        );
    }

    @Transactional
    public InstrumentDto create(UserDto user, InstrumentRequest req) {
        if (user.unitId() == null) {
            throw ApiException.forbidden("当前账号未绑定管理单位");
        }
        ValidatedInstrument v = validateRequest(req);
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO instruments (
                        name, model, category, unit_id, lab, campus, location,
                        description, specs, image_key, status, review_status, reason,
                        open_start, open_end, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', NULL, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setString(1, v.name());
            ps.setString(2, v.model());
            ps.setString(3, v.category());
            ps.setLong(4, user.unitId());
            ps.setString(5, v.lab());
            ps.setString(6, v.campus());
            ps.setString(7, v.location());
            ps.setString(8, v.description());
            ps.setString(9, v.specs());
            ps.setString(10, v.imageKey());
            ps.setString(11, v.status());
            ps.setString(12, v.openStart());
            ps.setString(13, v.openEnd());
            ps.setTimestamp(14, Timestamp.valueOf(now));
            ps.setTimestamp(15, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);

        Long id = keyHolder.getKey().longValue();
        return findRawById(id);
    }

    @Transactional
    public InstrumentDto update(UserDto user, Long id, InstrumentRequest req) {
        // Lock instrument row to serialize edits against concurrent admin reviews.
        List<Long> unitIds = jdbc.query(
                "SELECT unit_id FROM instruments WHERE id = ? FOR UPDATE",
                (rs, i) -> rs.getLong("unit_id"),
                id
        );
        if (unitIds.isEmpty()) {
            throw ApiException.notFound("仪器不存在");
        }
        if (user.unitId() == null || !user.unitId().equals(unitIds.get(0))) {
            throw ApiException.forbidden("只能管理本单位仪器");
        }
        ValidatedInstrument v = validateRequest(req);
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update("""
                UPDATE instruments
                SET name = ?, model = ?, category = ?, lab = ?, campus = ?, location = ?,
                    description = ?, specs = ?, image_key = ?, status = ?,
                    review_status = 'PENDING', reason = NULL,
                    open_start = ?, open_end = ?, updated_at = ?
                WHERE id = ? AND unit_id = ?
                """,
                v.name(), v.model(), v.category(), v.lab(), v.campus(), v.location(),
                v.description(), v.specs(), v.imageKey(), v.status(),
                v.openStart(), v.openEnd(), Timestamp.valueOf(now), id, user.unitId()
        );
        return findRawById(id);
    }

    @Transactional
    public InstrumentDto review(Long id, ReviewRequest req) {
        boolean approved = Boolean.TRUE.equals(req.approved());
        String reason = req.reason() == null ? null : req.reason().trim();
        if (!approved && (reason == null || reason.isEmpty())) {
            throw ApiException.badRequest("驳回时必须填写原因");
        }
        String reviewStatus = approved ? Constants.REVIEW_APPROVED : Constants.REVIEW_REJECTED;
        String finalReason = approved ? null : reason;
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = jdbc.update(
                "UPDATE instruments SET review_status = ?, reason = ?, updated_at = ? WHERE id = ? AND review_status = 'PENDING'",
                reviewStatus, finalReason, Timestamp.valueOf(now), id
        );
        if (updated == 0) {
            InstrumentDto existing = findRawById(id);
            if (!Constants.REVIEW_PENDING.equals(existing.reviewStatus())) {
                throw ApiException.badRequest("仅待审核状态的仪器可以审核，请刷新后重试");
            }
            throw ApiException.conflict("仪器状态已变更，请刷新后重试");
        }
        return findRawById(id);
    }

    @Transactional
    public InstrumentDto updateStatus(UserDto user, Long id, String status) {
        InstrumentDto existing = findRawById(id);
        requireOwnUnit(user, existing);
        String trimmed = status == null ? "" : status.trim();
        if (!Constants.VALID_INSTRUMENT_STATUSES.contains(trimmed)) {
            throw ApiException.badRequest("仪器状态仅支持 AVAILABLE 或 MAINTENANCE");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update(
                "UPDATE instruments SET status = ?, updated_at = ? WHERE id = ?",
                trimmed, Timestamp.valueOf(now), id
        );
        return findRawById(id);
    }

    public List<SlotDto> getSlots(Long id, String dateStr) {
        InstrumentDto inst = findRawById(id);
        if (!Constants.REVIEW_APPROVED.equals(inst.reviewStatus())) {
            throw ApiException.notFound("仪器不存在");
        }
        LocalDate date = parseDate(dateStr.trim());
        return computeSlots(inst, date);
    }

    public InstrumentDto findRawById(Long id) {
        List<InstrumentDto> list = jdbc.query(
                INSTRUMENT_SELECT + " WHERE i.id = ?",
                INSTRUMENT_MAPPER,
                id
        );
        if (list.isEmpty()) {
            throw ApiException.notFound("仪器不存在");
        }
        return list.get(0);
    }

    public LocalDate parseDate(String dateStr) {
        try {
            return LocalDate.parse(dateStr);
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("日期格式须为 YYYY-MM-DD");
        }
    }

    public LocalTime parseWholeHour(String timeStr, String label) {
        if (timeStr == null) {
            throw ApiException.badRequest(label + "格式须为 HH:mm");
        }
        String trimmed = timeStr.trim();
        if (!trimmed.matches("^([01]\\d|2[0-3]):00$")) {
            throw ApiException.badRequest(label + "必须为 00:00 至 23:00 之间的整点时间（如 09:00）");
        }
        try {
            return LocalTime.parse(trimmed, TIME_FMT);
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest(label + "格式须为 HH:mm");
        }
    }

    private void requireOwnUnit(UserDto user, InstrumentDto inst) {
        if (user.unitId() == null || !user.unitId().equals(inst.unitId())) {
            throw ApiException.forbidden("只能管理本单位仪器");
        }
    }

    private List<SlotDto> computeSlots(InstrumentDto inst, LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate maxDate = today.plusDays(29);
        boolean inWindow = !date.isBefore(today) && !date.isAfter(maxDate);
        boolean instrumentBookable = Constants.REVIEW_APPROVED.equals(inst.reviewStatus())
                && Constants.INSTRUMENT_AVAILABLE.equals(inst.status());

        int startHour = LocalTime.parse(inst.openStart(), TIME_FMT).getHour();
        int endHour = LocalTime.parse(inst.openEnd(), TIME_FMT).getHour();

        Set<String> occupied = new HashSet<>(jdbc.queryForList(
                "SELECT start_time FROM bookings WHERE instrument_id = ? AND booking_date = ? AND status IN ('PENDING', 'APPROVED', 'COMPLETED')",
                String.class,
                inst.id(),
                Date.valueOf(date)
        ));

        List<SlotDto> slots = new ArrayList<>();
        for (int hour = startHour; hour < endHour; hour++) {
            LocalTime slotStart = LocalTime.of(hour, 0);
            LocalTime slotEnd = LocalTime.of(hour + 1, 0);
            String startStr = slotStart.format(TIME_FMT);
            String endStr = slotEnd.format(TIME_FMT);
            boolean notPast = LocalDateTime.of(date, slotStart).isAfter(now);
            boolean available = instrumentBookable && inWindow && notPast && !occupied.contains(startStr);
            slots.add(new SlotDto(startStr, endStr, available));
        }
        return slots;
    }

    private ValidatedInstrument validateRequest(InstrumentRequest req) {
        String category = req.category().trim();
        String expectedImageKey = Constants.CATEGORY_IMAGE_MAP.get(category);
        if (expectedImageKey == null) {
            throw ApiException.badRequest("仪器分类无效");
        }
        String imageKey = (req.imageKey() == null || req.imageKey().isBlank())
                ? expectedImageKey
                : req.imageKey().trim();
        if (!Constants.VALID_IMAGE_KEYS.contains(imageKey)) {
            throw ApiException.badRequest("配图键无效");
        }
        String campus = req.campus().trim();
        if (!Constants.VALID_CAMPUSES.contains(campus)) {
            throw ApiException.badRequest("校区仅支持北辰校区或红桥校区");
        }
        String status = req.status().trim();
        if (!Constants.VALID_INSTRUMENT_STATUSES.contains(status)) {
            throw ApiException.badRequest("仪器状态仅支持 AVAILABLE 或 MAINTENANCE");
        }
        LocalTime openStart = parseWholeHour(req.openStart(), "开放开始时间");
        LocalTime openEnd = parseWholeHour(req.openEnd(), "开放结束时间");
        if (!openStart.isBefore(openEnd)) {
            throw ApiException.badRequest("开放结束时间必须晚于开始时间");
        }
        return new ValidatedInstrument(
                req.name().trim(),
                req.model().trim(),
                category,
                req.lab().trim(),
                campus,
                req.location().trim(),
                req.description().trim(),
                req.specs().trim(),
                imageKey,
                status,
                openStart.format(TIME_FMT),
                openEnd.format(TIME_FMT)
        );
    }

    private record ValidatedInstrument(
            String name,
            String model,
            String category,
            String lab,
            String campus,
            String location,
            String description,
            String specs,
            String imageKey,
            String status,
            String openStart,
            String openEnd
    ) {
    }
}
