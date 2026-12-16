package com.fintrack.apiservice.outbox.controller;

import com.fintrack.apiservice.outbox.dto.OutboxEventAdminResponse;
import com.fintrack.apiservice.outbox.entity.OutboxEventStatus;
import com.fintrack.apiservice.outbox.exception.OutboxEventNotFoundException;
import com.fintrack.apiservice.outbox.service.OutboxEventLifecycleService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxAdminControllerTest {

    @Mock
    private OutboxEventLifecycleService lifecycleService;

    @InjectMocks
    private OutboxAdminController controller;

    @Test
    void listFailedEventsReturnsFailedOutboxEvents() {
        OutboxEventAdminResponse event = new OutboxEventAdminResponse(
                10L,
                UUID.randomUUID(),
                "FINANCIAL_TRANSACTION",
                99L,
                "TransactionCreated",
                1,
                OutboxEventStatus.FAILED,
                20,
                Instant.now(),
                "SQS unavailable",
                Instant.now(),
                Instant.now()
        );
        when(lifecycleService.listFailedEvents()).thenReturn(List.of(event));

        var response = controller.listFailedEvents();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(event);
    }

    @Test
    void requeueFailedEventReturnsRequeuedEvent() {
        OutboxEventAdminResponse requeued = new OutboxEventAdminResponse(
                10L,
                UUID.randomUUID(),
                "FINANCIAL_TRANSACTION",
                99L,
                "TransactionCreated",
                1,
                OutboxEventStatus.PENDING,
                0,
                Instant.now(),
                null,
                Instant.now(),
                Instant.now()
        );
        when(lifecycleService.requeueFailedEvent(10L)).thenReturn(requeued);

        var response = controller.requeueFailedEvent(10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(requeued);
    }

    @Test
    void requeueFailedEventPropagatesNotFoundException() {
        when(lifecycleService.requeueFailedEvent(999L)).thenThrow(new OutboxEventNotFoundException(999L));

        assertThatThrownBy(() -> controller.requeueFailedEvent(999L))
                .isInstanceOf(OutboxEventNotFoundException.class);
    }

    @Test
    void requeueAllFailedEventsReturnsRequeuedCount() {
        when(lifecycleService.requeueAllFailedEvents()).thenReturn(3);

        var response = controller.requeueAllFailedEvents();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().requeuedCount()).isEqualTo(3);
    }
}
