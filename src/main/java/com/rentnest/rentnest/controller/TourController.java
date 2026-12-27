package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.service.TourService;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/tours")
@RequiredArgsConstructor
public class TourController {
    private final TourService tourService;

    @GetMapping
    public List<String> seen() {
        return tourService.seen();
    }

    @PutMapping("/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markSeen(@PathVariable @Pattern(regexp = "[a-z-]{1,40}") String key) {
        tourService.markSeen(key);
    }
}
