package edu.hebut.equipment.controller;

import edu.hebut.equipment.config.AuthContext;
import edu.hebut.equipment.model.Constants;
import edu.hebut.equipment.model.Dtos.BookingDto;
import edu.hebut.equipment.model.Dtos.CreateBookingRequest;
import edu.hebut.equipment.model.Dtos.RatingDto;
import edu.hebut.equipment.model.Dtos.RatingRequest;
import edu.hebut.equipment.model.Dtos.ReviewRequest;
import edu.hebut.equipment.model.Dtos.UserDto;
import edu.hebut.equipment.service.BookingService;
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
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingDto> create(
            HttpServletRequest request,
            @Valid @RequestBody CreateBookingRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_USER);
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.create(user, req));
    }

    @GetMapping
    public List<BookingDto> list(HttpServletRequest request) {
        UserDto user = AuthContext.requireUser(request);
        return bookingService.listForUser(user);
    }

    @PostMapping("/{id}/review")
    public BookingDto review(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT);
        return bookingService.review(user, id, req);
    }

    @PostMapping("/{id}/cancel")
    public BookingDto cancel(HttpServletRequest request, @PathVariable Long id) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_USER);
        return bookingService.cancel(user, id);
    }

    @PostMapping("/{id}/complete")
    public BookingDto complete(HttpServletRequest request, @PathVariable Long id) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_UNIT);
        return bookingService.complete(user, id);
    }

    @PostMapping("/{id}/rating")
    public ResponseEntity<RatingDto> rate(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody RatingRequest req
    ) {
        UserDto user = AuthContext.requireRole(request, Constants.ROLE_USER);
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.rate(user, id, req));
    }
}
