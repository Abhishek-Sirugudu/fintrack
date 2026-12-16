package com.fintrack.apiservice.outbox.controller;

import com.fintrack.apiservice.outbox.service.DeadLetterRedriveService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/dlq")
@PreAuthorize("hasRole('ADMIN')")
public class DeadLetterAdminController {

    private final DeadLetterRedriveService deadLetterRedriveService;

    public DeadLetterAdminController(DeadLetterRedriveService deadLetterRedriveService) {
        this.deadLetterRedriveService = deadLetterRedriveService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Integer>> getDeadLetterCounts() {
        return ResponseEntity.ok(deadLetterRedriveService.getDeadLetterCounts());
    }

    @PostMapping("/{queueKey}/redrive")
    public ResponseEntity<Map<String, Integer>> redrive(
            @PathVariable String queueKey,
            @RequestParam(defaultValue = "100") int maxMessages
    ) {
        int redrivenCount = deadLetterRedriveService.redrive(queueKey, maxMessages);
        return ResponseEntity.ok(Map.of("redrivenCount", redrivenCount));
    }
}
