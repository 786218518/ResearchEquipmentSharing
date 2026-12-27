package edu.hebut.equipment.controller;

import edu.hebut.equipment.config.AuthContext;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.FeedbackDto;
import edu.hebut.equipment.model.Dtos.FeedbackReplyRequest;
import edu.hebut.equipment.model.Dtos.FeedbackRequest;
import edu.hebut.equipment.model.Dtos.NewsDto;
import edu.hebut.equipment.model.Dtos.NewsRequest;
import edu.hebut.equipment.model.Dtos.StatsDto;
import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.service.ContentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ContentController {
    private final ContentService contentService;

    public ContentController(ContentService contentService) {
        this.contentService = contentService;
    }

    @GetMapping("/news")
    public List<NewsDto> listNews() {
        return contentService.listNews();
    }

    @PostMapping("/news")
    public ResponseEntity<NewsDto> createNews(
            HttpServletRequest request,
            @Valid @RequestBody NewsRequest req
    ) {
        AuthContext.requireRole(request, Constants.ROLE_ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED).body(contentService.createNews(req));
    }

    @PostMapping("/feedback")
    public ResponseEntity<FeedbackDto> createFeedback(
            HttpServletRequest request,
            @Valid @RequestBody FeedbackRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_USER, Constants.ROLE_UNIT);
        return ResponseEntity.status(HttpStatus.CREATED).body(contentService.createFeedback(user, req));
    }

    @GetMapping("/feedback")
    public List<FeedbackDto> listFeedback(HttpServletRequest request) {
        UserDto user = AuthContext.requireUser(request);
        return contentService.listFeedback(user);
    }

    @PostMapping("/feedback/{id}/reply")
    public FeedbackDto replyFeedback(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody FeedbackReplyRequest req
    ) {
        AuthContext.requireRole(request, Constants.ROLE_ADMIN);
        return contentService.replyFeedback(id, req);
    }

    @GetMapping("/stats")
    public StatsDto getStats() {
        return contentService.getStats();
    }
}
