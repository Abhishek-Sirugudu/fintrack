package com.fintrack.apiservice.outbox.controller;

import com.fintrack.apiservice.outbox.dto.OutboxEventAdminResponse;
import com.fintrack.apiservice.outbox.dto.OutboxRequeueResponse;
import com.fintrack.apiservice.outbox.service.OutboxEventLifecycleService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/outbox")
@PreAuthorize("hasRole('ADMIN')")
public class OutboxAdminController {

    private final OutboxEventLifecycleService lifecycleService;

    public OutboxAdminController(OutboxEventLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @GetMapping("/failed")
    public ResponseEntity<List<OutboxEventAdminResponse>> listFailedEvents() {
        return ResponseEntity.ok(lifecycleService.listFailedEvents());
    }

    @PostMapping("/{outboxEventId}/requeue")
    public ResponseEntity<OutboxEventAdminResponse> requeueFailedEvent(@PathVariable Long outboxEventId) {
        return ResponseEntity.ok(lifecycleService.requeueFailedEvent(outboxEventId));
    }

    @PostMapping("/failed/requeue")
    public ResponseEntity<OutboxRequeueResponse> requeueAllFailedEvents() {
        return ResponseEntity.ok(new OutboxRequeueResponse(lifecycleService.requeueAllFailedEvents()));
    }
}
