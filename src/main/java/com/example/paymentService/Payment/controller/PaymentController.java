package com.example.paymentService.Payment.controller;

import com.dodopayments.api.core.UnwrapWebhookParams;
import com.dodopayments.api.core.http.Headers;
import com.dodopayments.api.models.checkoutsessions.CheckoutSessionResponse;
import com.dodopayments.api.models.checkoutsessions.CheckoutSessionStatus;
import com.dodopayments.api.models.payments.Payment;
import com.dodopayments.api.models.webhooks.UnwrapWebhookEvent;
import com.example.paymentService.AI_Backend_Client.BackendClient;
import com.example.paymentService.Models.Payments;
import com.example.paymentService.Payment.DTO.PaymentCheckOutRequest;
import com.example.paymentService.Payment.DTO.PaymentStatusRequest;
import com.example.paymentService.Payment.DTO.PaymentsDTO;
import com.example.paymentService.Payment.DTO.enums.KafkaTopics;
import com.example.paymentService.Payment.service.DodoClient;
import com.example.paymentService.Payment.service.KafkaProducerService;
import com.example.paymentService.Payment.service.PaymentService;
import com.example.paymentService.Payment.service.WebhookService;
import com.example.paymentService.Payment.DTO.enums.PaymentStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thoughtworks.xstream.mapper.Mapper;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@CrossOrigin("*")
@RequestMapping("/api/v1/payments")
public class PaymentController {

    @Autowired
    private DodoClient dodoClient;

    @Value("${dodo.webhook.key}")
    private String dodoWebhookSecret;

    @Autowired
    private KafkaProducerService kafkaProducerService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private WebhookService webhookService;

    @Autowired
    private RestClient restclient;

    @GetMapping("/")
    public ResponseEntity<String> hello() {

        return ResponseEntity.ok("Hello world");
    }

    @PostMapping("/generateIdempotentKey")
    public ResponseEntity<Map<String, String>> generateIdempotentKey() {

        String idempotencyKey = UUID.randomUUID().toString();

        paymentService.createPaymentWithIdempotentKey(idempotencyKey);

        return ResponseEntity.ok(
                Map.of("idempotentKey", idempotencyKey)
        );
    }

    @PostMapping("/getPaymentStatus")
    public ResponseEntity<PaymentStatus> getPaymentStatus(@RequestBody PaymentStatusRequest request) {

        PaymentStatus paymentStatus = paymentService.getPaymentStatus(request.idempotentKey());

        return ResponseEntity.ok(paymentStatus);
    }
    @GetMapping("/getPayment/{idempotentKey}")
    public ResponseEntity<PaymentsDTO> getPayment(
            @PathVariable("idempotentKey") String idempotentKey) {

        return paymentService.getPaymentByIdempotentKey(idempotentKey)
                .map(payment -> ResponseEntity.ok(
                        new PaymentsDTO(
                                payment.getId(),
                                payment.getEmail(),
                                payment.getPaymentId(),
                                payment.getAmount(),
                                payment.getDiscountAmount(),
                                payment.getPaymentStatus().name(),
                                payment.getSessionID(),
                                payment.getIdempotencyKey()
                        )
                ))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
    @PostMapping("/checkoutSessionRequest")
    public ResponseEntity<String> createPaymentCheckoutSession(
            @RequestBody PaymentCheckOutRequest paymentInitiateDTO,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {

        System.out.println("payment initiate DTO : " + paymentInitiateDTO);

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Invalid Idempotency-Key");
        }

        if (paymentInitiateDTO == null) {
            return ResponseEntity.badRequest()
                    .body("Payment request body is required");
        }

        try {
            log.info("Creating checkout session for idempotency key: {}", idempotencyKey);

            // 1. Find the existing payment record
            Payments payment = paymentService
                    .getPaymentWithIdempotentKey(idempotencyKey);

            if (payment == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Payment record not found for the provided Idempotency-Key");
            }

            // 2. Check whether a Dodo checkout session already exists
            String dodoSessionID = payment.getSessionID();

            if (dodoSessionID != null && !dodoSessionID.isBlank()) {
                log.info("Existing Dodo checkout session found: {}", dodoSessionID);

                try {
                    CheckoutSessionStatus sessionStatus = dodoClient
                            .getClient()
                            .checkoutSessions()
                            .retrieve(dodoSessionID);

                    String paymentStatus = sessionStatus.paymentStatus()
                            .map(Object::toString)
                            .orElse("");

                    log.info("Existing checkout session status: {}", paymentStatus);

                    // 3. If payment is processing, return the existing payment link
                    if ("processing".equalsIgnoreCase(paymentStatus)) {

                        String dodoPaymentID = sessionStatus.paymentId()
                                .orElse(null);

                        if (dodoPaymentID == null || dodoPaymentID.isBlank()) {
                            return ResponseEntity.status(HttpStatus.CONFLICT)
                                    .body("Checkout session exists but payment ID is unavailable");
                        }

                        Payment existingPayment = dodoClient
                                .getClient()
                                .payments()
                                .retrieve(dodoPaymentID);

                        String paymentLink = existingPayment.paymentLink()
                                .orElse(null);

                        if (paymentLink != null && !paymentLink.isBlank()) {
                            return ResponseEntity.status(HttpStatus.SEE_OTHER)
                                    .location(URI.create(paymentLink))
                                    .build();
                        }
                    }

                } catch (com.dodopayments.api.errors.NotFoundException ex) {
                    // The stored session ID is invalid or unavailable in this environment.
                    log.warn(
                            "Stored Dodo checkout session {} was not found. Creating a new session.",
                            dodoSessionID
                    );

                    // Do not silently create another session until you verify
                    // why the stored ID cannot be retrieved.
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body("Stored checkout session could not be found. Please verify the session ID and Dodo environment.");
                }
            }

            // 4. Create a new checkout session
            CheckoutSessionResponse response = dodoClient.createCheckout(
                    paymentInitiateDTO.productCart(),
                    paymentInitiateDTO.customer(),
                    idempotencyKey
            );

            String checkoutUrl = response.checkoutUrl().orElse(null);

            if (checkoutUrl == null || checkoutUrl.isBlank()) {
                log.error("Dodo returned a checkout response without a checkout URL");
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body("Unable to obtain checkout URL from payment provider");
            }

            log.info("Checkout session created successfully. Session ID: {}",
                    response.sessionId());

            // 5. Redirect the client to Dodo checkout
            return ResponseEntity.ok()
                    .body(response.checkoutUrl().orElse(""));

        } catch (Exception ex) {
            log.error("Error creating checkout session", ex);

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("An error occurred while creating the checkout session");
        }
    }

    @PostMapping("/webhook")
    @Transactional
    public ResponseEntity<Void> webhookHandler(@RequestBody String webhookBody, @RequestHeader HttpHeaders headers) {

//        Webhooks have a 30-second timeout for both connection and read operations. Process webhooks asynchronously by returning a 200 status code immediately, then handle the event in the background.

//        Verify the webhook signature

        System.out.println("Webhook hit");

        String webhookID = headers.getFirst("webhook-id");
        String webhookTimeStamp = headers.getFirst("webhook-timestamp");
        String webHookSignature = headers.getFirst("webhook-signature");
        log.info("Webhook id: {}", webhookID);
        log.info("Webhook timestamp: {}", webhookTimeStamp);
        log.info("Webhook key: {}", dodoWebhookSecret);
        log.info("Webhook Body: {}", webhookBody);

//        First verify the payload using the SDK helper functions

        try {
            Map<String, List<String>> headersMap = new HashMap<>();
            assert webhookID != null;
            assert webhookTimeStamp != null;
            assert webHookSignature != null;
            headersMap.put("webhook-id", List.of(webhookID));
            headersMap.put("webhook-signature", List.of(webHookSignature));
            headersMap.put("webhook-timestamp", List.of(webhookTimeStamp));
            Headers WebHookValidationHeaders = Headers.builder().putAll(headersMap).build();
            UnwrapWebhookParams params = UnwrapWebhookParams.builder().headers(
                    WebHookValidationHeaders).body(webhookBody).secret(dodoWebhookSecret).build();

            UnwrapWebhookEvent event = dodoClient.getClient().webhooks().unwrap(
                    params
            );

            boolean isPaymentSucceeded = event.isPaymentSucceeded();

            JsonNode root;
            try {
                root = objectMapper.readTree(webhookBody);

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }

            String paymentId = root
                    .path("data")
                    .path("payment_id")
                    .asText();

            if (isPaymentSucceeded) {
//          Handle if the webhook payload is not valid
                boolean inserted = webhookService.saveWebhook(
                        webhookID,
                        KafkaTopics.PAYMENT_SUCCESS.getKafkaTopicName(),
                        objectMapper.writeValueAsString(event)
                );

                if (!inserted) {
                    log.info("Duplicate webhook: {}", webhookID);
                }

                log.info("Payment succeeded");

//            Send the webhook object in thr producer
                log.info("Payment ID: {}", paymentId);

//                kafkaProducerService.Publish(event.toString(), KafkaTopics.PAYMENT_SUCCESS, paymentId);
            } else {
                boolean inserted = webhookService.saveWebhook(
                        webhookID,
                        KafkaTopics.PAYMENT_FAILED.getKafkaTopicName(),
                        event.toString()
                );

                if (!inserted) {
                    log.info("Duplicate webhook: {}", webhookID);
                }

//                kafkaProducerService.Publish(event.toString(), KafkaTopics.PAYMENT_FAILED, paymentId);
                log.error("Payment not succeeded");
            }
        } catch (Exception e) {
            log.error("Webhook Payload Invalid");

            throw new RuntimeException(e);
        }


//        Need to store this and add idempotency check since the webhook can be retried multiple times and only need to permanently store the id when all the operations are successful.
        // Handle different webhook events using Kafka

        return ResponseEntity.ok().build();
    }

    @GetMapping("/test")
    public String getHelloTesting() {

        System.out.println("Service Instance = " + BackendClient.getBackendUri());

        return restclient.get()
                .uri(BackendClient.getBackendUri() + "/hello")
                .retrieve()
                .body(String.class);
    }
}
