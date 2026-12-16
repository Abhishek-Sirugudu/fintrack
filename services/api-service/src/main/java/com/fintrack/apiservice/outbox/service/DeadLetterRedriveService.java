package com.fintrack.apiservice.outbox.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.List;
import java.util.Map;

@Service
public class DeadLetterRedriveService {

    private static final int MAX_BATCH_SIZE = 10;

    private final SqsClient sqsClient;
    private final String transactionProcessingQueue;
    private final String transactionProcessingDlq;
    private final String importJobsQueue;
    private final String importJobsDlq;

    public DeadLetterRedriveService(
            SqsClient sqsClient,
            @Value("${fintrack.sqs.transaction-processing-queue}") String transactionProcessingQueue,
            @Value("${fintrack.sqs.transaction-processing-dlq}") String transactionProcessingDlq,
            @Value("${fintrack.sqs.import-jobs-queue}") String importJobsQueue,
            @Value("${fintrack.sqs.import-jobs-dlq}") String importJobsDlq
    ) {
        this.sqsClient = sqsClient;
        this.transactionProcessingQueue = transactionProcessingQueue;
        this.transactionProcessingDlq = transactionProcessingDlq;
        this.importJobsQueue = importJobsQueue;
        this.importJobsDlq = importJobsDlq;
    }

    public Map<String, Integer> getDeadLetterCounts() {
        return Map.of(
                "transaction-processing", getApproximateMessageCount(transactionProcessingDlq),
                "import-jobs", getApproximateMessageCount(importJobsDlq)
        );
    }

    public int redrive(String queueKey, int maxMessages) {
        QueuePair pair = resolveQueuePair(queueKey);
        String dlqUrl = sqsClient.getQueueUrl(b -> b.queueName(pair.dlqName())).queueUrl();
        String targetUrl = sqsClient.getQueueUrl(b -> b.queueName(pair.mainQueueName())).queueUrl();

        int remaining = Math.max(1, maxMessages);
        int redriven = 0;

        while (remaining > 0) {
            int batchSize = Math.min(MAX_BATCH_SIZE, remaining);
            List<Message> messages = sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                    .queueUrl(dlqUrl)
                    .maxNumberOfMessages(batchSize)
                    .waitTimeSeconds(0)
                    .build()).messages();

            if (messages.isEmpty()) {
                break;
            }

            for (Message message : messages) {
                sqsClient.sendMessage(SendMessageRequest.builder()
                        .queueUrl(targetUrl)
                        .messageBody(message.body())
                        .build());

                sqsClient.deleteMessage(DeleteMessageRequest.builder()
                        .queueUrl(dlqUrl)
                        .receiptHandle(message.receiptHandle())
                        .build());

                redriven++;
                remaining--;
            }
        }

        return redriven;
    }

    private int getApproximateMessageCount(String queueName) {
        String queueUrl = sqsClient.getQueueUrl(b -> b.queueName(queueName)).queueUrl();
        Map<QueueAttributeName, String> attrs = sqsClient.getQueueAttributes(GetQueueAttributesRequest.builder()
                .queueUrl(queueUrl)
                .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES)
                .build()).attributes();

        String raw = attrs.getOrDefault(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "0");
        return Integer.parseInt(raw);
    }

    private QueuePair resolveQueuePair(String queueKey) {
        return switch (queueKey) {
            case "transaction-processing" -> new QueuePair(transactionProcessingDlq, transactionProcessingQueue);
            case "import-jobs" -> new QueuePair(importJobsDlq, importJobsQueue);
            default -> throw new IllegalArgumentException("Unsupported dead-letter queue key: " + queueKey);
        };
    }

    private record QueuePair(String dlqName, String mainQueueName) {
    }
}
