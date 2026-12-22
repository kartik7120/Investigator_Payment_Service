package com.example.paymentService.Payment.service;

import com.example.paymentService.Models.OutboxEvent;
import com.example.paymentService.Models.Payments;
import com.example.paymentService.Payment.DTO.BookingFailedDTO;
import com.example.paymentService.Payment.DTO.BookingSuccessEvent;
import com.example.paymentService.Payment.DTO.PaymentEvent;
import com.example.paymentService.Payment.DTO.enums.PaymentStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class KafkaConsumerService {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentAttemptsService paymentAttemptsService;

    @Autowired
    private PaymentItemsService paymentItemsService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DodoClient dodoClient;

    @Autowired
    private PaymentEventProcessor paymentEventProcessor;

    @Autowired
    private DodoRefundService dodoRefundService;

    @KafkaListener(
            topics = "booking.failed",
            groupId = "payment-service"
    )
    @Transactional
    public void BookingFailed(
            String message,
            Acknowledgment acknowledgment
    ) {

        BookingFailedDTO bookingFailedDTO = null;

        try {
            bookingFailedDTO = objectMapper.readValue(message, BookingFailedDTO.class);
        } catch (Exception e) {
            log.error("failed to convert msg to bookingFailed");
        }

        Payments payments = paymentService.getPaymentByIdempotentKey(bookingFailedDTO.idempotentKey()).orElse(null);

        if (payments != null) {

            payments.setPaymentStatus(PaymentStatus.FAILED);

//            Need to refund the payment using dodopayment api

            dodoRefundService.initiateRefund(payments.getPaymentId());

            paymentService.save(payments);

            acknowledgment.acknowledge();
        }
    }

    @KafkaListener(
            topics = "payment.succeeded",
            groupId = "payment-service"
    )
    public void PaymentSuccessConsumer(
            String message,
            Acknowledgment acknowledgment
    ) {

        log.info("Payment event received for payment.succeeded: {}", message);

        try {
            System.out.println("Outbox message event: " + message);

            OutboxEvent event = objectMapper.readValue(
                    message,
                    OutboxEvent.class
            );

            PaymentEvent paymentEvent = new PaymentEvent();
            paymentEvent.setEventId(event.getId());
            paymentEvent.setEventType(event.getEventType());
            paymentEvent.setPayload(objectMapper.valueToTree(event.getPayload()));

            // Transaction completes before this method returns.
            paymentEventProcessor.processPaymentSuccess(paymentEvent);

            // Acknowledge only after successful processing.
            acknowledgment.acknowledge();

        } catch (Exception e) {

            log.error("Payment event processing failed", e);

            // Do not acknowledge.
            // Allow Kafka retry/error handling to handle the message.
            throw new RuntimeException(e);
        }
    }

    @KafkaListener(
            topics = "payment.failed",
            groupId = "payment-service"
    )
    public void PaymentFailedConsumer(
            String message,
            Acknowledgment acknowledgment
    ) {

        log.info("Payment failed event received: {}", message);

        try {

            OutboxEvent event = objectMapper.readValue(
                    message,
                    OutboxEvent.class
            );


            PaymentEvent paymentEvent = new PaymentEvent();
            paymentEvent.setEventId(event.getId());
            paymentEvent.setEventType(event.getEventType());
            paymentEvent.setPayload(objectMapper.valueToTree(event.getPayload()));

            // Transaction completes before this method returns.
            paymentEventProcessor.processPaymentFailed(paymentEvent);

            acknowledgment.acknowledge();

        } catch (Exception e) {

            log.error("Failed to process payment.failed event", e);

            throw new RuntimeException(e);
        }
    }

}
