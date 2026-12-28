package edu.hebut.equipment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hebut.equipment.config.AppConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseInitializer.class)
class AssistantIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode request(Object body, int statusCode) throws Exception {
        var result = mvc.perform(post("/api/assistant/ask").contentType("application/json")
                        .content(json.writeValueAsBytes(body)))
                .andExpect(status().is(statusCode)).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private JsonNode ask(String question) throws Exception {
        return request(Map.of("question", question), 200);
    }

    @Test
    void anonymousStatusAndAskCannotBeConfiguredByClient() throws Exception {
        var response = mvc.perform(get("/api/assistant/status")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(response.getHeader("Cache-Control")).contains("no-store");
        assertThat(json.readTree(response.getContentAsByteArray())).isEqualTo(json.valueToTree(Map.of("enabled", false)));
        var reply = request(Map.of("question", "机器用完了去哪儿打分？", "model", "gpt-6.1-sol",
                "baseUrl", "https://invalid.example"), 200);
        assertThat(reply.path("mode").asText()).isEqualTo("local");
        assertThat(reply.has("aiModel")).isFalse();
    }

    @Test
    void publicLookup() throws Exception {
        var sem = ask("扫描电镜在哪儿？").at("/instruments/0");
        assertThat(sem.path("location").asText()).isEqualTo("实验楼 A302");
        assertThat(sem.path("date").isNull()).isTrue();
        assertThat(sem.path("availableStarts").isEmpty()).isTrue();
        assertThat(sem.size()).isEqualTo(8);
        assertThat(ask("geminiSEM 500").at("/instruments/0")).isEqualTo(sem);
        assertThat(ask("A302").at("/instruments/0")).isEqualTo(sem);
        assertThat(ask("生命科学").at("/instruments/0/id").asInt()).isEqualTo(11);
        assertThat(ask("有哪些仪器").path("instruments").size()).isEqualTo(5);
        assertThat(ask("原子力显微镜在哪").path("instruments").size()).isZero();
        for (long id : new long[]{13, 14, 15, 99999}) {
            assertThat(request(Map.of("question", "这台明天有空吗", "instrumentId", id), 200)
                    .path("instruments").size()).isZero();
        }
    }

    @Test
    void realSlotsAndCalendar() throws Exception {
        var today = LocalDate.now(AppConfig.BEIJING_ZONE);
        var microscopes = ask("明天北辰校区有哪些显微镜可约？").path("instruments");
        assertThat(microscopes.size()).isEqualTo(2);
        assertThat(microscopes.at("/0/availableStarts").toString()).doesNotContain("09:00").contains("10:00");
        var pcr = ask("PCR仪明天上午有空吗？").at("/instruments/0");
        assertThat(pcr.path("date").asText()).isEqualTo(today.plusDays(1).toString());
        assertThat(pcr.path("availableStarts").toString()).isEqualTo("[\"08:00\",\"09:00\",\"10:00\",\"11:00\"]");
        var afternoon = request(Map.of("question", "后天下午有空吗", "instrumentId", 11), 200);
        assertThat(afternoon.at("/instruments/0/availableStarts/0").asText()).isEqualTo("12:00");
        var maintenance = ask("明天气质联用仪有空吗");
        assertThat(maintenance.at("/instruments/0/status").asText()).isEqualTo("MAINTENANCE");
        assertThat(maintenance.at("/instruments/0/availableStarts").size()).isZero();
        assertThat(maintenance.path("answer").asText()).contains("暂无可用");
        assertThat(ask("PCR" + today.plusDays(29)).at("/instruments/0/date").asText()).isEqualTo(today.plusDays(29).toString());
        assertThat(ask("PCR" + today.plusDays(30)).path("answer").asText()).contains("30 天");
        assertThat(ask("昨天PCR").path("instruments").size()).isZero();
    }

    @Test
    void contextualDatesAndLocalClarification() throws Exception {
        var today = LocalDate.now(AppConfig.BEIJING_ZONE);
        var tomorrow = request(Map.of("question", "这台仪器明天能预约吗？", "instrumentId", 11), 200);
        assertThat(tomorrow.at("/instruments/0/id").asInt()).isEqualTo(11);
        assertThat(tomorrow.at("/instruments/0/date").asText()).isEqualTo(today.plusDays(1).toString());
        assertThat(tomorrow.at("/instruments/0/availableStarts").isEmpty()).isFalse();
        var later = request(Map.of("question", "这台仪器大后天还能预约吗？", "instrumentId", 11), 200);
        assertThat(later.at("/instruments/0/date").asText()).isEqualTo(today.plusDays(3).toString());
        assertThat(ask("怎么取消我的预约？").path("answer").asText()).contains("待审核");
        assertThat(ask("帮我取消我的预约").path("answer").asText()).contains("无法");
        assertThat(ask("机器用完了去哪儿打分？").path("answer").asText()).contains("未能确定");
        assertThat(ask("计划变了，还没批，能撤回申请吗？").path("mode").asText()).isEqualTo("local");
    }

    @Test
    void naturalQueriesRemainReadOnly() throws Exception {
        var microscopes = ask("帮我查一下明天能预约的显微镜").path("instruments");
        assertThat(microscopes.size()).isEqualTo(3);
        for (var card : microscopes) {
            assertThat(card.path("id").asInt()).isIn(1, 2, 3);
            assertThat(card.path("availableStarts").isEmpty()).isFalse();
        }
        var morning = ask("明天上午哪些仪器可以预约？").path("instruments");
        assertThat(morning.size()).isEqualTo(5);
        for (var card : morning) {
            assertThat(card.path("availableStarts").isEmpty()).isFalse();
            for (var time : card.path("availableStarts")) assertThat(time.asText()).isLessThan("12:00");
        }
        var campus = ask("北辰校区有哪些仪器？").path("instruments");
        assertThat(campus.size()).isEqualTo(5);
        for (var card : campus) assertThat(card.path("campus").asText()).isEqualTo("北辰校区");
        String context = "这台设备还有空闲时段吗？";
        var current = request(Map.of("question", context, "instrumentId", 11), 200);
        assertThat(current.at("/instruments/0/id").asInt()).isEqualTo(11);
        assertThat(current.at("/instruments/0/date").asText()).isEqualTo(LocalDate.now(AppConfig.BEIJING_ZONE).toString());
        assertThat(request(Map.of("question", context, "instrumentId", 13), 200).path("instruments").isEmpty()).isTrue();
        assertThat(ask("怎么预约").path("answer").asText()).contains("30 天");
        assertThat(ask("帮我查一下我的预约").path("answer").asText()).contains("无法");
        assertThat(ask("帮我提交明天的预约").path("answer").asText()).contains("无法");
    }

    @Test
    void localGuidance() throws Exception {
        assertThat(ask("怎么预约仪器？").path("mode").asText()).isEqualTo("local");
        assertThat(ask("怎么预约仪器？").path("answer").asText()).contains("30 天");
        assertThat(ask("如何取消预约？").path("answer").asText()).contains("待审核");
        assertThat(ask("怎样评价").path("answer").asText()).contains("已完成");
        assertThat(ask("最近有哪些公告？").at("/links/0/path").asText()).isEqualTo("/news");
        assertThat(ask("帮我预约明天的扫描电镜").path("answer").asText()).contains("无法");
        assertThat(ask("查看我的订单").path("instruments").size()).isZero();
    }

    @Test
    void invalidInput() throws Exception {
        for (var body : new Object[]{Map.of(), Map.of("question", 42), Map.of("question", "　 "),
                Map.of("question", "问".repeat(301)), Map.of("question", "2026-02-30"),
                Map.of("question", "仪器", "instrumentId", 1.5)}) {
            assertThat(request(body, 400).path("message").asText()).isNotBlank();
        }
    }
}
