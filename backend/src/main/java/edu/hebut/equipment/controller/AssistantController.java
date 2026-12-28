package edu.hebut.equipment.controller;

import com.fasterxml.jackson.databind.JsonNode;
import edu.hebut.equipment.config.ApiException;
import edu.hebut.equipment.service.AssistantService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssistantController {
    private final AssistantService assistant;

    public AssistantController(AssistantService assistant) {
        this.assistant = assistant;
    }

    @PostMapping("/api/assistant/ask")
    public AssistantService.Reply ask(@RequestBody JsonNode body) {
        String question = body.path("question").asText("").strip();
        if (!body.path("question").isTextual() || question.isBlank() || question.codePointCount(0, question.length()) > 300) {
            throw ApiException.badRequest("问题须为 1 至 300 个字符的文本");
        }
        JsonNode id = body.get("instrumentId");
        if (id != null && (!id.isIntegralNumber() || !id.canConvertToLong() || id.longValue() <= 0)) {
            throw ApiException.badRequest("仪器编号须为正整数");
        }
        return assistant.ask(question, id == null ? null : id.longValue());
    }
}
