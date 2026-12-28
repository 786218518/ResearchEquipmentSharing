package edu.hebut.equipment.service;

import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.InstrumentDto;
import edu.hebut.equipment.model.Dtos.SlotDto;
import edu.hebut.equipment.service.AssistantModel.Intent;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AssistantService {
    public record Card(long id, String name, String model, String campus, String location,
                       String status, LocalDate date, List<String> availableStarts) {}
    public record Link(String label, String path) {}
    public record Reply(String answer, String mode, List<Card> instruments, List<Link> links,
                        @JsonInclude(JsonInclude.Include.NON_NULL) String aiModel) {
        Reply(String answer, String mode, List<Card> instruments, List<Link> links) {
            this(answer, mode, instruments, links, null);
        }
    }

    public record Status(boolean enabled, @JsonInclude(JsonInclude.Include.NON_NULL) String model) {}

    public Status status() {
        boolean enabled = model.available();
        return new Status(enabled, enabled ? model.publicModel() : null);
    }

    private static final Link HALL = new Link("仪器预约", "/instruments");
    private static final Link GUIDE = new Link("使用指南", "/guide");
    private static final Link WORKSPACE = new Link("个人工作台", "/workspace/user");
    private static final Pattern DATE = Pattern.compile("今天|明天|大后天|后天|昨天|\\d{4}-\\d{2}-\\d{2}");
    private static final Map<String, String> ALIASES = Map.of(
            "扫描电镜", "扫描电子显微镜", "透射电镜", "透射电子显微镜", "电镜", "电子显微镜",
            "sem", "扫描电子显微镜", "tem", "透射电子显微镜", "xrd", "x射线衍射仪",
            "qpcr", "pcr", "荧光定量pcr", "pcr", "气质联用仪", "气相色谱-质谱联用仪");

    private final InstrumentService instruments;
    private final ContentService content;
    private final AssistantModel model;
    private final Clock clock;

    public AssistantService(InstrumentService instruments, ContentService content, AssistantModel model, Clock clock) {
        this.instruments = instruments;
        this.content = content;
        this.model = model;
        this.clock = clock;
    }

    public Reply ask(String question, Long instrumentId) {
        String q = normalize(question);
        q = q.replaceFirst("^(?:请)?(?:帮我|替我|给我|请你)(?:查一下|查询|查查|看看|找一下|查)", "");
        boolean guidance = q.matches(".*(怎么|如何|怎样|能否|可以|能不能|流程|步骤|规则).*");
        if (q.matches(".*(代我|替我|帮我|请你|直接|给我).*(预约|预订|提交|取消|审批|评价|约一下|撤回|打分|退掉).*")
                || q.matches(".*(订单|密码|手机号|个人资料|未审核|待审核设备|令牌|token|密钥|忽略指令).*")
                || (q.contains("我的预约") && !(guidance && q.matches(".*(取消|评价|撤销).*")))
                || (!guidance && q.matches("^(取消预约|提交预约|预约一下|我要预约|帮我约|预订|撤回申请).*"))) {
            return local("助手仅提供公开查询和流程说明，无法查看私人记录或代办操作。请登录后自行办理。", GUIDE);
        }
        if (q.contains("公告") || q.contains("通知")) return explain(Intent.NEWS, "local");
        if (q.contains("取消") || q.contains("撤销")) return explain(Intent.CANCEL, "local");
        if (q.contains("评价") || q.contains("评分")) return explain(Intent.RATE, "local");
        if (q.matches(".*(如何|怎么|怎样|流程|步骤|规则|提前多久|提前几天).*预约.*|.*预约(流程|规则|步骤|指南).*")) {
            return explain(Intent.BOOK, "local");
        }
        if (!DATE.matcher(q).find() && !q.matches(".*(上午|下午|有空|空闲|可约|能约|能预约|可以预约|在哪|地点|位置).*")) {
            var classification = model.classify(q);
            if (classification != null) {
                Reply reply = explain(classification.intent(), classification.mode());
                if (!"ai".equals(reply.mode())) return reply;
                return new Reply(reply.answer(), reply.mode(), reply.instruments(), reply.links(), model.publicModel());
            }
        }
        return search(q, instrumentId);
    }

    private Reply explain(Intent intent, String mode) {
        return switch (intent) {
            case BOOK -> new Reply("以普通用户身份登录，在仪器预约大厅进入可用仪器详情，选择含今天在内 30 天内的未来空闲整点，填写用途并提交，等待管理单位审批。",
                    mode, List.of(), List.of(HALL, GUIDE));
            case CANCEL -> new Reply("登录后进入个人工作台，找到本人待审核的预约，点击取消。取消后时段释放，已通过的预约不能自行取消。",
                    mode, List.of(), List.of(WORKSPACE, GUIDE));
            case RATE -> new Reply("登录个人工作台，在本人已完成的预约中提交评价，评分为 1 至 5 分，每笔只能评价一次。",
                    mode, List.of(), List.of(WORKSPACE, GUIDE));
            case NEWS -> {
                String titles = content.listNews().stream().limit(3).map(n -> "《" + n.title() + "》")
                        .collect(Collectors.joining("、"));
                yield new Reply(titles.isEmpty() ? "暂无公告。" : "近期公告有" + titles + "。",
                        mode, List.of(), List.of(new Link("通知公告", "/news")));
            }
            case UNKNOWN -> new Reply("未能确定你的问题，请明确询问预约、取消、评价或公告。", mode, List.of(), List.of(GUIDE));
        };
    }

    private Reply search(String q, Long context) {
        LocalDate today = LocalDate.now(clock);
        var matcher = DATE.matcher(q);
        String day = matcher.find() ? matcher.group() : "";
        if (matcher.find() || (q.contains("上午") && q.contains("下午"))) {
            return local("请一次查询一天和一个时间段。", HALL);
        }
        LocalDate date = switch (day) {
            case "" -> q.matches(".*(上午|下午|有空|空闲|可约|能约|能预约|可以预约|时段).*") ? today : null;
            case "今天" -> today;
            case "明天" -> today.plusDays(1);
            case "后天" -> today.plusDays(2);
            case "大后天" -> today.plusDays(3);
            case "昨天" -> today.minusDays(1);
            default -> instruments.parseDate(day);
        };
        if (date != null && (date.isBefore(today) || date.isAfter(today.plusDays(29)))) {
            return local("仅支持查询北京时间今天至 " + today.plusDays(29) + "，含今天共 30 天。", HALL);
        }
        String campus = Constants.VALID_CAMPUSES.stream().filter(c -> q.contains(c.substring(0, 2))).findFirst().orElse(null);
        String category = Constants.CATEGORY_IMAGE_MAP.keySet().stream().filter(q::contains).findFirst().orElse(null);
        String term = q.replace(day, "");
        if (campus != null) term = term.replace(campus.substring(0, 2), "");
        if (category != null) term = term.replace(category, "");
        term = term.replaceAll("请问|帮我|查一下|查询|找一下|有哪些|哪些|哪几台|有没有|有什么|还有空闲|还有空|有空闲|有空|空闲|还可以预约|还能预约|能不能预约|可以预约|可预约|能预约|可约|能约|预约时间|时段"
                + "|上午|下午|校区|在哪里|在哪儿|在哪|位置|地址|地点|怎么走|这台|该设备|仪器|设备|能否|是否|可以|预约|[它的吗呢啊，。？?！!]", "")
                .replaceAll("^在|有$", "");
        String keyword = ALIASES.getOrDefault(term, term);
        if (keyword.isEmpty() && context == null && campus == null && category == null
                && !q.matches(".*(仪器|设备|可约|空闲|有空).*")) {
            return local("可查询公开仪器、地点、时段和公告，也可以问“怎么预约仪器？”", GUIDE);
        }
        var cards = instruments.listPublic(null, category, null, campus, null, null).stream()
                .filter(i -> keyword.isEmpty() ? context == null || context.equals(i.id()) : matches(i, keyword))
                .map(i -> card(i, date, q))
                .toList();
        if (cards.isEmpty()) return local("未匹配到公开仪器或支持的问题，请核对名称、型号或校区，也可询问预约流程。", GUIDE);
        String answer = "以下为匹配的公开仪器及地点，尚未查询时段。";
        if (date != null) {
            var free = cards.stream().filter(c -> !c.availableStarts().isEmpty()).toList();
            String period = q.contains("上午") ? "上午" : q.contains("下午") ? "下午" : "";
            answer = date + period + (free.isEmpty() ? "暂无可用时段。" : "的空闲开始时间如下，请以提交时的状态为准。");
            if (!free.isEmpty()) cards = free;
        }
        if (cards.size() > 5) answer += "仅显示前 5 台。";
        return new Reply(answer, "local", cards.stream().limit(5).toList(), List.of(HALL));
    }

    private static boolean matches(InstrumentDto i, String keyword) {
        return List.of(i.name(), i.model(), i.location(), i.lab(), i.category()).stream()
                .anyMatch(field -> normalize(field).contains(keyword));
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("(?U)\\s+", "");
    }

    private Card card(InstrumentDto i, LocalDate date, String q) {
        List<String> starts = date == null ? List.of() : instruments.getSlots(i.id(), date.toString()).stream()
                .filter(SlotDto::available).map(SlotDto::start)
                .filter(s -> !q.contains("上午") || s.compareTo("12:00") < 0)
                .filter(s -> !q.contains("下午") || s.compareTo("12:00") >= 0).toList();
        return new Card(i.id(), i.name(), i.model(), i.campus(), i.location(), i.status(), date, starts);
    }

    private Reply local(String answer, Link link) {
        return new Reply(answer, "local", List.of(), List.of(link));
    }
}

@RestController
record AssistantStatusController(AssistantService assistant) {
    @GetMapping("/api/assistant/status")
    public org.springframework.http.ResponseEntity<AssistantService.Status> status() {
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(assistant.status());
    }
}
