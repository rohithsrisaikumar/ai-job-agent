package com.example.jobautomation.application;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications")
public class ApplyController {

    private final BrowserApplicationService applicationService;

    public ApplyController(BrowserApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    public ApplyResult apply(@Valid @RequestBody ApplyRequest request) {
        return applicationService.apply(request.url(), request.answers());
    }
}
