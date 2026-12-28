package edu.hebut.equipment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseInitializer.class)
class InstrumentPaginationTest {
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long insertSyntheticInstrument(
            String name,
            String category,
            long unitId,
            String campus,
            String status,
            String reviewStatus,
            String openStart,
            String openEnd
    ) {
        LocalDateTime now = LocalDateTime.now(BEIJING);
        jdbc.update("""
                INSERT INTO instruments (
                    name, model, category, unit_id, lab, campus, location,
                    description, specs, image_key, status, review_status, reason,
                    open_start, open_end, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?)
                """,
                name, "SYN-MODEL", category, unitId, "合成测试实验室", campus, "实验楼 T101",
                "合成分页压力测试仪器", "测试参数", "microscope", status, reviewStatus,
                openStart, openEnd, Timestamp.valueOf(now), Timestamp.valueOf(now)
        );
        Long id = jdbc.queryForObject("SELECT MAX(id) FROM instruments", Long.class);
        return id == null ? -1L : id;
    }

    private void insertBooking(long instrumentId, long userId, LocalDate date, String start, String end, String status) {
        LocalDateTime now = LocalDateTime.now(BEIJING);
        Integer activeSlot = ("CANCELLED".equals(status) || "REJECTED".equals(status)) ? null : 1;
        jdbc.update("""
                INSERT INTO bookings (
                    instrument_id, user_id, booking_date, start_time, end_time,
                    purpose, status, reason, active_slot, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?)
                """,
                instrumentId, userId, Date.valueOf(date), start, end,
                "分页回归测试", status, activeSlot, Timestamp.valueOf(now), Timestamp.valueOf(now)
        );
    }

    private void insertRating(long bookingId, long instrumentId, long userId, int score) {
        LocalDateTime now = LocalDateTime.now(BEIJING);
        jdbc.update(
                "INSERT INTO ratings (booking_id, instrument_id, user_id, score, comment, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                bookingId, instrumentId, userId, score, "分页评分排序测试", Timestamp.valueOf(now)
        );
    }

    @Test
    void publicAndManagePaginationCoverLargeDatasetSortingFiltersDateAndValidation() throws Exception {
        String userToken = login("user", "Demo@12345");
        String unit1Token = login("unit", "Demo@12345");
        String unit2Token = login("unit2", "Demo@12345");
        String adminToken = login("admin", "Demo@12345");

        // 1. Validate invalid pagination & enum parameters return 400
        mockMvc.perform(get("/api/instruments/page").param("page", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("page", "-5")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("page", "999999999999")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("sort", "unknown")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("status", "BROKEN")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/instruments/page").param("date", "2026-13-45")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/manage/instruments/page")
                .header("Authorization", "Bearer " + adminToken)
                .param("reviewStatus", "INVALID")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/manage/instruments/page")
                .header("Authorization", "Bearer " + adminToken)
                .param("size", "101")).andExpect(status().isBadRequest());

        // 2. Role isolation on manage page endpoint
        mockMvc.perform(get("/api/manage/instruments/page")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/manage/instruments/page")
                .header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());

        // 3. Legacy array endpoints still return JSON arrays
        JsonNode legacyPublic = objectMapper.readTree(
                mockMvc.perform(get("/api/instruments")).andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertThat(legacyPublic.isArray()).isTrue();
        JsonNode legacyManage = objectMapper.readTree(
                mockMvc.perform(get("/api/manage/instruments").header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertThat(legacyManage.isArray()).isTrue();

        long maxSeedInstId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM instruments", Long.class);
        long maxSeedBookingId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM bookings", Long.class);
        long maxSeedRatingId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM ratings", Long.class);
        try {
            // 4. Date filter strict parity (full / cancelled / rejected / maintenance / out of window)
        LocalDate today = LocalDate.now(BEIJING);
        LocalDate testDate = today.plusDays(12);
        long fullInstId = insertSyntheticInstrument(
                "PAG-FULL-SLOT", "显微成像", 1L, "北辰校区", "AVAILABLE", "APPROVED", "09:00", "11:00"
        );
        insertBooking(fullInstId, 1L, testDate, "09:00", "10:00", "PENDING");
        insertBooking(fullInstId, 1L, testDate, "10:00", "11:00", "APPROVED");

        long releasedInstId = insertSyntheticInstrument(
                "PAG-RELEASED-SLOT", "显微成像", 1L, "北辰校区", "AVAILABLE", "APPROVED", "09:00", "10:00"
        );
        insertBooking(releasedInstId, 1L, testDate, "09:00", "10:00", "CANCELLED");

        long rejectedInstId = insertSyntheticInstrument(
                "PAG-REJECTED-SLOT", "显微成像", 1L, "北辰校区", "AVAILABLE", "APPROVED", "09:00", "10:00"
        );
        insertBooking(rejectedInstId, 1L, testDate, "09:00", "10:00", "REJECTED");

        long maintInstId = insertSyntheticInstrument(
                "PAG-MAINT-SLOT", "显微成像", 1L, "北辰校区", "MAINTENANCE", "APPROVED", "09:00", "11:00"
        );

        // Out-of-window date returns empty with totalPages=0
        mockMvc.perform(get("/api/instruments/page")
                        .param("date", today.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(get("/api/instruments/page")
                        .param("date", today.plusDays(30).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));

        // Combined filter q=PAG- + date=testDate excludes full and maintenance, keeps cancelled & rejected
        JsonNode datePage = objectMapper.readTree(
                mockMvc.perform(get("/api/instruments/page")
                                .param("q", "PAG-")
                                .param("category", "显微成像")
                                .param("unitId", "1")
                                .param("campus", "北辰校区")
                                .param("date", testDate.toString())
                                .param("size", "1")
                                .param("page", "1"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertThat(datePage.get("total").asLong()).isEqualTo(2L);
        assertThat(datePage.get("totalPages").asInt()).isEqualTo(2);
        assertThat(datePage.get("items").size()).isEqualTo(1);

        // Parity with legacy GET /api/instruments?q=PAG-&date=testDate
        JsonNode dateLegacy = objectMapper.readTree(
                mockMvc.perform(get("/api/instruments")
                                .param("q", "PAG-")
                                .param("date", testDate.toString()))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        Set<Long> legacyIds = new HashSet<>();
        for (JsonNode n : dateLegacy) legacyIds.add(n.get("id").asLong());
        assertThat(legacyIds).containsExactlyInAnyOrder(releasedInstId, rejectedInstId);
        assertThat(legacyIds).doesNotContain(fullInstId, maintInstId);

        // 5. Rounded one-decimal rating sort tie-breaker: rounded desc, reviewCount desc, id asc
        long rateA = insertSyntheticInstrument("RATE-TIE-A", "光谱分析", 1L, "红桥校区", "AVAILABLE", "APPROVED", "09:00", "17:00");
        long rateB = insertSyntheticInstrument("RATE-TIE-B", "光谱分析", 1L, "红桥校区", "AVAILABLE", "APPROVED", "09:00", "17:00");
        // rateA: 1 rating of 4 => 4.0 (1 review)
        insertBooking(rateA, 1L, today.plusDays(1), "09:00", "10:00", "COMPLETED");
        long bA1 = jdbc.queryForObject("SELECT MAX(id) FROM bookings", Long.class);
        insertRating(bA1, rateA, 1L, 4);
        // rateB: 2 ratings of 4 and 5 => 4.5 (2 reviews) -> should rank higher than rateA
        insertBooking(rateB, 1L, today.plusDays(1), "09:00", "10:00", "COMPLETED");
        long bB1 = jdbc.queryForObject("SELECT MAX(id) FROM bookings", Long.class);
        insertBooking(rateB, 1L, today.plusDays(1), "10:00", "11:00", "COMPLETED");
        long bB2 = jdbc.queryForObject("SELECT MAX(id) FROM bookings", Long.class);
        insertRating(bB1, rateB, 1L, 4);
        insertRating(bB2, rateB, 1L, 5);

        JsonNode ratingSorted = objectMapper.readTree(
                mockMvc.perform(get("/api/instruments/page")
                                .param("q", "RATE-TIE-")
                                .param("sort", "rating")
                                .param("size", "10"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertThat(ratingSorted.get("items").get(0).get("id").asLong()).isEqualTo(rateB);
        assertThat(ratingSorted.get("items").get(0).get("rating").asDouble()).isEqualTo(4.5);
        assertThat(ratingSorted.get("items").get(1).get("id").asLong()).isEqualTo(rateA);

        // 6. Synthetic >531 dataset (550 approved + extra pending/rejected) pagination integrity
        int batchCount = 540;
        List<Object[]> batchArgs = new ArrayList<>(batchCount);
        LocalDateTime now = LocalDateTime.now(BEIJING);
        for (int i = 1; i <= batchCount; i++) {
            batchArgs.add(new Object[]{
                    "BULK-INST-" + i, "BULK-" + i, "材料表征", (i % 2 == 0) ? 2L : 1L,
                    "批量测试实验室", (i % 2 == 0) ? "红桥校区" : "北辰校区", "实验楼 B" + i,
                    "合成批量分页验证", "参数", "materials", "AVAILABLE", "APPROVED",
                    "09:00", "17:00", Timestamp.valueOf(now), Timestamp.valueOf(now)
            });
        }
        jdbc.batchUpdate("""
                INSERT INTO instruments (
                    name, model, category, unit_id, lab, campus, location,
                    description, specs, image_key, status, review_status, reason,
                    open_start, open_end, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?)
                """, batchArgs);

        JsonNode firstBulk = objectMapper.readTree(
                mockMvc.perform(get("/api/instruments/page")
                                .param("sort", "latest")
                                .param("page", "1")
                                .param("size", "100"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        long totalPublic = firstBulk.get("total").asLong();
        int totalPages = firstBulk.get("totalPages").asInt();
        assertThat(totalPublic).isGreaterThan(531L);
        assertThat(totalPages).isGreaterThanOrEqualTo(6);

        // Walk all pages and confirm zero duplicates and strict id DESC order
        Set<Long> seenIds = new HashSet<>();
        long prevId = Long.MAX_VALUE;
        for (int p = 1; p <= totalPages; p++) {
            JsonNode pageNode = objectMapper.readTree(
                    mockMvc.perform(get("/api/instruments/page")
                                    .param("sort", "latest")
                                    .param("page", String.valueOf(p))
                                    .param("size", "100"))
                            .andExpect(status().isOk())
                            .andReturn().getResponse().getContentAsString()
            );
            assertThat(pageNode.get("page").asInt()).isEqualTo(p);
            for (JsonNode item : pageNode.get("items")) {
                long id = item.get("id").asLong();
                assertThat(seenIds.add(id)).isTrue();
                assertThat(id).isLessThan(prevId);
                prevId = id;
            }
        }
        assertThat((long) seenIds.size()).isEqualTo(totalPublic);

        // Beyond last page returns requested page with empty items and accurate totals
        mockMvc.perform(get("/api/instruments/page")
                        .param("sort", "popular")
                        .param("page", String.valueOf(totalPages + 5))
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(totalPages + 5))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.total").value(totalPublic))
                .andExpect(jsonPath("$.totalPages").value(totalPages))
                .andExpect(jsonPath("$.items.length()").value(0));

        // 7. Manage pagination counts stay unaffected by reviewStatus filter and respect unit isolation
        long expectedAdminPending = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE review_status = 'PENDING'", Long.class);
        long expectedAdminApproved = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE review_status = 'APPROVED'", Long.class);
        long expectedAdminRejected = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE review_status = 'REJECTED'", Long.class);

        mockMvc.perform(get("/api/manage/instruments/page")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("reviewStatus", "REJECTED")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(expectedAdminRejected))
                .andExpect(jsonPath("$.pendingCount").value(expectedAdminPending))
                .andExpect(jsonPath("$.approvedCount").value(expectedAdminApproved));

        long expectedUnit1Pending = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE unit_id = 1 AND review_status = 'PENDING'", Long.class);
        long expectedUnit1Approved = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE unit_id = 1 AND review_status = 'APPROVED'", Long.class);
        JsonNode unit1Page = objectMapper.readTree(
                mockMvc.perform(get("/api/manage/instruments/page")
                                .header("Authorization", "Bearer " + unit1Token)
                                .param("reviewStatus", "APPROVED")
                                .param("page", "1")
                                .param("size", "20"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.pendingCount").value(expectedUnit1Pending))
                        .andExpect(jsonPath("$.approvedCount").value(expectedUnit1Approved))
                        .andReturn().getResponse().getContentAsString()
        );
        for (JsonNode item : unit1Page.get("items")) {
            assertThat(item.get("unitId").asLong()).isEqualTo(1L);
            assertThat(item.get("reviewStatus").asText()).isEqualTo("APPROVED");
        }

        // Unit 2 only sees unit 2
        long expectedUnit2Approved = jdbc.queryForObject("SELECT COUNT(*) FROM instruments WHERE unit_id = 2 AND review_status = 'APPROVED'", Long.class);
        JsonNode unit2Page = objectMapper.readTree(
                mockMvc.perform(get("/api/manage/instruments/page")
                                .header("Authorization", "Bearer " + unit2Token)
                                .param("page", "1")
                                .param("size", "20"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.approvedCount").value(expectedUnit2Approved))
                        .andReturn().getResponse().getContentAsString()
        );
            for (JsonNode item : unit2Page.get("items")) {
                assertThat(item.get("unitId").asLong()).isEqualTo(2L);
            }
        } finally {
            jdbc.update("DELETE FROM ratings WHERE id > ?", maxSeedRatingId);
            jdbc.update("DELETE FROM bookings WHERE id > ?", maxSeedBookingId);
            jdbc.update("DELETE FROM instruments WHERE id > ?", maxSeedInstId);
        }
    }
}
