package com.fintrack.apiservice.outbox.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlResponse;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeadLetterRedriveServiceTest {

    @Mock
    private SqsClient sqsClient;

    private DeadLetterRedriveService redriveService;

    @BeforeEach
    void setUp() {
        redriveService = new DeadLetterRedriveService(
                sqsClient,
                "fintrack-transaction-processing",
                "fintrack-transaction-processing-dlq",
                "fintrack-import-jobs",
                "fintrack-import-jobs-dlq"
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void redriveMovesMessagesFromDlqToMainQueue() {
        when(sqsClient.getQueueUrl(any(Consumer.class))).thenReturn(
                GetQueueUrlResponse.builder().queueUrl("https://sqs/dlq").build(),
                GetQueueUrlResponse.builder().queueUrl("https://sqs/main").build()
        );

        Message dlqMessage = Message.builder()
                .messageId("m-1")
                .receiptHandle("rh-1")
                .body("{\"eventId\":\"123\"}")
                .build();

        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class))).thenReturn(
                ReceiveMessageResponse.builder().messages(dlqMessage).build(),
                ReceiveMessageResponse.builder().messages(java.util.List.of()).build()
        );

        int count = redriveService.redrive("transaction-processing", 10);

        assertThat(count).isEqualTo(1);
        verify(sqsClient).sendMessage(any(SendMessageRequest.class));
        verify(sqsClient).deleteMessage(any(DeleteMessageRequest.class));
    }
}
