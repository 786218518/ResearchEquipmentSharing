package edu.hebut.equipment.controller;

import edu.hebut.equipment.config.AuthContext;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.InstrumentDto;
import edu.hebut.equipment.model.Dtos.InstrumentRequest;
import edu.hebut.equipment.model.Dtos.ManageInstrumentPageResponse;
import edu.hebut.equipment.model.Dtos.PageResponse;
import edu.hebut.equipment.model.Dtos.RatingDto;
import edu.hebut.equipment.model.Dtos.ReviewRequest;
import edu.hebut.equipment.model.Dtos.SlotDto;
import edu.hebut.equipment.model.Dtos.StatusUpdateRequest;
import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.service.BookingService;
import edu.hebut.equipment.service.InstrumentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class InstrumentController {
    private final InstrumentService instrumentService;
    private final BookingService bookingService;

    public InstrumentController(InstrumentService instrumentService, BookingService bookingService) {
        this.instrumentService = instrumentService;
        this.bookingService = bookingService;
    }

    @GetMapping("/instruments")
    public List<InstrumentDto> listPublic(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) String campus,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String status
    ) {
        return instrumentService.listPublic(q, category, unitId, campus, date, status);
    }

    @GetMapping("/instruments/page")
    public PageResponse<InstrumentDto> listPublicPage(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) String campus,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        return instrumentService.listPublicPage(q, category, unitId, campus, date, status, sort, page, size);
    }

    @GetMapping("/instruments/{id}")
    public InstrumentDto getById(HttpServletRequest request, @PathVariable Long id) {
        return instrumentService.getById(id, AuthContext.getUser(request));
    }

    @GetMapping("/manage/instruments")
    public List<InstrumentDto> listManage(HttpServletRequest request) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT, Constants.ROLE_ADMIN);
        return instrumentService.listManage(user);
    }

    @GetMapping("/manage/instruments/page")
    public ManageInstrumentPageResponse listManagePage(
            HttpServletRequest request,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT, Constants.ROLE_ADMIN);
        return instrumentService.listManagePage(user, reviewStatus, page, size);
    }

    @PostMapping("/instruments")
    public ResponseEntity<InstrumentDto> create(
            HttpServletRequest request,
            @Valid @RequestBody InstrumentRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT);
        return ResponseEntity.status(HttpStatus.CREATED).body(instrumentService.create(user, req));
    }

    @PutMapping("/instruments/{id}")
    public InstrumentDto update(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody InstrumentRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT);
        return instrumentService.update(user, id, req);
    }

    @PostMapping("/instruments/{id}/review")
    public InstrumentDto review(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest req
    ) {
        AuthContext.requireRole(request, Constants.ROLE_ADMIN);
        return instrumentService.review(id, req);
    }

    @PatchMapping("/instruments/{id}/status")
    public InstrumentDto updateStatus(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT);
        return instrumentService.updateStatus(user, id, req.status());
    }

    @GetMapping("/instruments/{id}/slots")
    public List<SlotDto> getSlots(@PathVariable Long id, @RequestParam String date) {
        return instrumentService.getSlots(id, date);
    }

    @GetMapping("/instruments/{id}/ratings")
    public List<RatingDto> getRatings(@PathVariable Long id) {
        return bookingService.listInstrumentRatings(id);
    }
}
