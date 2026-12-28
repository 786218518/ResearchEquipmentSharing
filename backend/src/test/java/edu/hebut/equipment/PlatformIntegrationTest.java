package edu.hebut.equipment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseInitializer.class)
class PlatformIntegrationTest {
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void publicEndpointsHideUnapprovedInstrumentsAndReturnStats() throws Exception {
        MvcResult listRes = mockMvc.perform(get("/api/instruments"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(list.size()).isGreaterThanOrEqualTo(12);
        for (JsonNode item : list) {
            assertThat(item.get("reviewStatus").asText()).isEqualTo("APPROVED");
        }

        // Seed contains PENDING (id 13, 14) and REJECTED (id 15) instruments invisible to public
        String unitToken = login("unit", "Demo@12345");
        String adminToken = login("admin", "Demo@12345");
        MvcResult manageRes = mockMvc.perform(get("/api/manage/instruments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode allInst = objectMapper.readTree(manageRes.getResponse().getContentAsString());
        long hiddenId = -1;
        for (JsonNode item : allInst) {
            if (!"APPROVED".equals(item.get("reviewStatus").asText())) {
                hiddenId = item.get("id").asLong();
                break;
            }
        }
        assertThat(hiddenId).isPositive();

        mockMvc.perform(get("/api/instruments/" + hiddenId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").isNotEmpty());
        mockMvc.perform(get("/api/instruments/" + hiddenId + "/slots")
                        .param("date", LocalDate.now(BEIJING).plusDays(2).toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/instruments/" + hiddenId + "/ratings"))
                .andExpect(status().isNotFound());

        // Unit manages own instruments (including unapproved)
        mockMvc.perform(get("/api/manage/instruments")
                        .header("Authorization", "Bearer " + unitToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unitId").value(1));

        // Units and stats
        mockMvc.perform(get("/api/units"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        mockMvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instrumentCount").value(list.size()))
                .andExpect(jsonPath("$.categories").isArray())
                .andExpect(jsonPath("$.topInstruments").isArray())
                .andExpect(jsonPath("$.trend.length()").value(30))
                .andExpect(jsonPath("$.trend[29].date").value(LocalDate.now(BEIJING).toString()))
                .andExpect(jsonPath("$.unitUsage").isArray())
                .andExpect(jsonPath("$.statusCounts.length()").value(2))
                .andExpect(jsonPath("$.statusCounts[0].name").value("AVAILABLE"))
                .andExpect(jsonPath("$.statusCounts[1].name").value("MAINTENANCE"));
    }

    @Test
    void instrumentLifecycleReviewAndCrossUnitAuthorization() throws Exception {
        String unit1Token = login("unit", "Demo@12345");
        String unit2Token = login("unit2", "Demo@12345");
        String adminToken = login("admin", "Demo@12345");
        String userToken = login("user", "Demo@12345");

        Map<String, Object> createBody = Map.ofEntries(
                Map.entry("name", "测试拉曼成像仪"),
                Map.entry("model", "LabRAM-Test"),
                Map.entry("category", "光谱分析"),
                Map.entry("lab", "测试光学实验室"),
                Map.entry("campus", "北辰校区"),
                Map.entry("location", "理学楼 B208"),
                Map.entry("description", "用于材料拉曼光谱映射测试"),
                Map.entry("specs", "激光波长 532nm / 785nm"),
                Map.entry("imageKey", "spectroscopy"),
                Map.entry("status", "AVAILABLE"),
                Map.entry("openStart", "09:00"),
                Map.entry("openEnd", "17:00")
        );

        // USER cannot create instrument
        mockMvc.perform(post("/api/instruments")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isForbidden());

        // UNIT 1 creates instrument -> PENDING and unitId inferred as 1
        MvcResult createdRes = mockMvc.perform(post("/api/instruments")
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.unitId").value(1))
                .andReturn();
        long instId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asLong();

        // Invisible to public before approval
        mockMvc.perform(get("/api/instruments/" + instId)).andExpect(status().isNotFound());

        // UNIT 2 cannot modify or toggle status of UNIT 1's instrument
        mockMvc.perform(put("/api/instruments/" + instId)
                        .header("Authorization", "Bearer " + unit2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/instruments/" + instId + "/status")
                        .header("Authorization", "Bearer " + unit2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "MAINTENANCE"))))
                .andExpect(status().isForbidden());

        // ADMIN reject without reason -> 400
        mockMvc.perform(post("/api/instruments/" + instId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", false, "reason", "  "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // ADMIN reject with reason -> REJECTED, still invisible to public
        mockMvc.perform(post("/api/instruments/" + instId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", false, "reason", "参数信息需补充"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("REJECTED"))
                .andExpect(jsonPath("$.reason").value("参数信息需补充"));
        mockMvc.perform(get("/api/instruments/" + instId)).andExpect(status().isNotFound());

        // UNIT 1 re-edits rejected instrument -> back to PENDING so ADMIN can review again
        mockMvc.perform(put("/api/instruments/" + instId)
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"));

        // ADMIN approve -> visible to public
        mockMvc.perform(post("/api/instruments/" + instId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));
        mockMvc.perform(get("/api/instruments/" + instId)).andExpect(status().isOk());

        // Re-reviewing an already APPROVED instrument is rejected until re-edited back to PENDING
        mockMvc.perform(post("/api/instruments/" + instId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", false, "reason", "重复审核拦截"))))
                .andExpect(status().isBadRequest());

        // UNIT 1 edits approved instrument -> back to PENDING and hidden from public
        mockMvc.perform(put("/api/instruments/" + instId)
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"));
        mockMvc.perform(get("/api/instruments/" + instId)).andExpect(status().isNotFound());
    }

    @Test
    void bookingFlowCancelRejectCompleteRatingAndConcurrency() throws Exception {
        String userToken = login("user", "Demo@12345");
        String user2Token = login("zhangwei", "Demo@12345");
        String unit1Token = login("unit", "Demo@12345");
        String unit2Token = login("unit2", "Demo@12345");

        LocalDate date = LocalDate.now(BEIJING).plusDays(10);
        LocalDate day29 = LocalDate.now(BEIJING).plusDays(29);
        LocalDate day30 = LocalDate.now(BEIJING).plusDays(30);

        // Slots window: +29 has available slots, +30 has all unavailable
        MvcResult slots29Res = mockMvc.perform(get("/api/instruments/1/slots").param("date", day29.toString()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(slots29Res.getResponse().getContentAsString()).get(0).get("available").asBoolean()).isTrue();
        MvcResult slots30Res = mockMvc.perform(get("/api/instruments/1/slots").param("date", day30.toString()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(slots30Res.getResponse().getContentAsString()).get(0).get("available").asBoolean()).isFalse();

        // Reject past date, +30 (outside 30-day window including today), and invalid hours like 24:00 or 09:30
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", LocalDate.now(BEIJING).minusDays(1).toString(),
                                "start", "10:00",
                                "purpose", "过去日期测试"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", day30.toString(),
                                "start", "10:00",
                                "purpose", "超期30天边界测试"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", day29.toString(),
                                "start", "24:00",
                                "purpose", "非法24点测试"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", day29.toString(),
                                "start", "09:30",
                                "purpose", "非整点测试"
                        ))))
                .andExpect(status().isBadRequest());

        // Blank purpose rejected with 400
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", day29.toString(),
                                "start", "10:00",
                                "purpose", "   "
                        ))))
                .andExpect(status().isBadRequest());

        // +29 booking succeeds (30th day inclusive)
        MvcResult day29Booking = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", day29.toString(),
                                "start", "10:00",
                                "purpose", "第30天边界预约"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long day29BookingId = objectMapper.readTree(day29Booking.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/bookings/" + day29BookingId + "/cancel")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        // Create booking on instrument 1 (owned by unit 1)
        MvcResult createRes = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", date.toString(),
                                "start", "10:00",
                                "purpose", "纳米颗粒形貌观察"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.end").value("11:00"))
                .andReturn();
        long bookingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate booking blocked
        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + user2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", date.toString(),
                                "start", "10:00",
                                "purpose", "冲突测试"
                        ))))
                .andExpect(status().isConflict());

        // Other user cannot cancel
        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isForbidden());

        // Cross-unit review blocked
        mockMvc.perform(post("/api/bookings/" + bookingId + "/review")
                        .header("Authorization", "Bearer " + unit2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true))))
                .andExpect(status().isForbidden());

        // Reject without reason -> 400
        mockMvc.perform(post("/api/bookings/" + bookingId + "/review")
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", false, "reason", ""))))
                .andExpect(status().isBadRequest());

        // Owner cancels PENDING -> releases slot
        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Slots endpoint immediately reflects the released 10:00 slot as available again
        MvcResult afterCancelSlotsRes = mockMvc.perform(get("/api/instruments/1/slots").param("date", date.toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode afterCancelSlots = objectMapper.readTree(afterCancelSlotsRes.getResponse().getContentAsString());
        boolean released = false;
        for (JsonNode s : afterCancelSlots) {
            if ("10:00".equals(s.get("start").asText())) {
                released = s.get("available").asBoolean();
                break;
            }
        }
        assertThat(released).isTrue();

        // Reviewing a cancelled booking is rejected (atomic state guard)
        mockMvc.perform(post("/api/bookings/" + bookingId + "/review")
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true))))
                .andExpect(status().isBadRequest());

        // Re-book same slot succeeds, approve -> complete -> rate once
        MvcResult rebookRes = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "instrumentId", 1,
                                "date", date.toString(),
                                "start", "10:00",
                                "purpose", "重约测试"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long rebookId = objectMapper.readTree(rebookRes.getResponse().getContentAsString()).get("id").asLong();

        // Approve
        mockMvc.perform(post("/api/bookings/" + rebookId + "/review")
                        .header("Authorization", "Bearer " + unit1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("approved", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Cannot rate before completion
        mockMvc.perform(post("/api/bookings/" + rebookId + "/rating")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("score", 5, "comment", "提前评价"))))
                .andExpect(status().isBadRequest());

        // Complete
        mockMvc.perform(post("/api/bookings/" + rebookId + "/complete")
                        .header("Authorization", "Bearer " + unit1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Rate succeeds
        mockMvc.perform(post("/api/bookings/" + rebookId + "/rating")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("score", 5, "comment", "成像清晰，老师指导细致"))))
                .andExpect(status().isCreated());

        // Duplicate rating blocked
        mockMvc.perform(post("/api/bookings/" + rebookId + "/rating")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("score", 4, "comment", "重复"))))
                .andExpect(status().isConflict());

        // Concurrent booking race: 6 threads compete for same slot -> exactly 1 gets 201, others 409
        LocalDate raceDate = LocalDate.now(BEIJING).plusDays(15);
        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            tasks.add(() -> {
                ready.countDown();
                startGate.await();
                MvcResult r = mockMvc.perform(post("/api/bookings")
                                .header("Authorization", "Bearer " + (idx % 2 == 0 ? userToken : user2Token))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "instrumentId", 1,
                                        "date", raceDate.toString(),
                                        "start", "14:00",
                                        "purpose", "并发抢占测试"
                                ))))
                        .andReturn();
                return r.getResponse().getStatus();
            });
        }
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> task : tasks) {
            futures.add(pool.submit(task));
        }
        ready.await();
        startGate.countDown();
        long createdCount = 0;
        long conflictCount = 0;
        for (Future<Integer> f : futures) {
            int status = f.get();
            if (status == 201) createdCount++;
            else if (status == 409) conflictCount++;
        }
        pool.shutdown();
        assertThat(createdCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(threads - 1);
    }

    @Test
    void registerDisableTokenRevocationNewsAndFeedback() throws Exception {
        String adminToken = login("admin", "Demo@12345");

        // Register fixed as USER
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "temp_student",
                                "password", "Test@12345",
                                "name", "赵测试"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"))
                .andReturn();
        long newUserId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("id").asLong();

        String studentToken = login("temp_student", "Test@12345");

        // Feedback create by student, visible only to self and ADMIN
        MvcResult fbRes = mockMvc.perform(post("/api/feedback")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("content", "建议增加周末开放时段"))))
                .andExpect(status().isCreated())
                .andReturn();
        long fbId = objectMapper.readTree(fbRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/feedback/" + fbId + "/reply")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reply", "已收到，正在协调排班"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("已收到，正在协调排班"));

        // News create by ADMIN, public readable
        mockMvc.perform(post("/api/news")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "测试公告",
                                "content", "系统将于本周日例行维护。"
                        ))))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/news"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("测试公告"));

        // Disable user immediately invalidates token and blocks login
        mockMvc.perform(patch("/api/users/" + newUserId + "/enabled")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "temp_student",
                                "password", "Test@12345"
                        ))))
                .andExpect(status().isForbidden());

        // Logout invalidates token
        String userToken = login("user", "Demo@12345");
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());
    }
}
