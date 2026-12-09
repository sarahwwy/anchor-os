package com.anchoros.calendar;

import com.anchoros.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 统一日历 GET /api/calendar/events?from=&to=&types=REMINDER,FOLLOW_UP
 */
@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping("/events")
    public ApiResponse<List<CalendarService.CalendarEvent>> events(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "types", required = false) String types
    ) {
        Set<String> typeSet = new LinkedHashSet<>();
        if (types != null && !types.isBlank()) {
            Arrays.stream(types.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(typeSet::add);
        }
        return ApiResponse.ok(calendarService.events(from, to, typeSet));
    }
}
