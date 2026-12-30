package com.example.paymentService.Payment.service;


import com.example.paymentService.Models.OutboxEvent;
import com.example.paymentService.Payment.DTO.enums.KafkaTopics;
import com.example.paymentService.Payment.DTO.enums.OutboxStatus;
import com.example.paymentService.Payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;


@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxEventRepository outboxRepository;
    private final OutboxStatusService statusService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private KafkaProducerService kafkaProducerService;

    @Autowired
    private ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 2000)
    public void publishPendingEvents() {

        List<OutboxEvent> events =
                outboxRepository.findTop50ByStatusOrderByCreatedAtAsc(
                        OutboxStatus.PENDING
                );

        for (OutboxEvent event : events) {

            try {

                System.out.println("Payment event published");
                System.out.println("Payment event that is published : " + event.toString());

                kafkaProducerService.Publish(
                        objectMapper.writeValueAsString(event),
                        KafkaTopics.fromEventType(event.getEventType()),
                        event.getId().toString()
                );

                statusService.markAsPublished(event.getId());

            } catch (Exception e) {

                log.error(
                        "Failed to publish event: {}",
                        event.getId(),
                        e
                );

                statusService.incrementAttempts(event.getId());
            }
        }
    }
}
