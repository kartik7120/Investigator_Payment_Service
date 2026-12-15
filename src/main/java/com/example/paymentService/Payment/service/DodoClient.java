package com.example.paymentService.Payment.service;

import com.dodopayments.api.client.DodoPaymentsClient;
import com.dodopayments.api.models.checkoutsessions.*;

import java.util.List;

import com.dodopayments.api.models.payments.NewCustomer;
import com.dodopayments.api.models.products.Product;
import com.example.paymentService.Payment.DTO.CustomerDTO;
import com.example.paymentService.Payment.DTO.ProductDTO;
import jakarta.transaction.Transactional;
import kotlin.Pair;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.CrossOrigin;

@Service
@CrossOrigin("*")
@ConfigurationProperties(prefix = "dodo")
@Getter
@Setter
public class DodoClient {

    @Autowired
    private ProductService productService;

    private String token;

    @Autowired
    private DodoPaymentsClient client;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentAttemptsService paymentAttemptsService;

    private final Logger logger = LoggerFactory.getLogger(this.getClass());

    @Transactional
    public CheckoutSessionResponse createCheckout(List<ProductDTO> items, CustomerDTO customer, String idempotencyKey) {

        System.out.println("items : " + items);
        System.out.println("customer : " + customer);
        System.out.println("Idempotent key : " + idempotencyKey);

        Pair<List<Product>, List<Integer>> temp = productService.createProducts(items, idempotencyKey);

        List<Product> products = temp.getFirst();
        List<Integer> paymentItems = temp.getSecond();

        System.out.println("products " + products.toString());

        List<ProductItemReq> productCart = products.stream()
                .map(product -> ProductItemReq.builder()
                        .productId(product._productId())
                        .quantity(1)
                        .build())
                .toList();

        System.out.println("customer phone number : " + customer.phoneNumber());

        NewCustomer ct = NewCustomer.builder().email(customer.email()).phoneNumber("+91" + customer.phoneNumber()).build();

        CheckoutSessionRequest params = CheckoutSessionRequest.builder()
                .productCart(productCart)
                .returnUrl("http://localhost:5173/polling")
                .customer(ct)
                .build();

        CheckoutSessionResponse resp = client.checkoutSessions().create(params);

        logger.info("CheckoutSession Response: {}", resp.toString());

        paymentService.createPayment(resp.sessionId(), paymentItems, customer.email(), idempotencyKey);

//        Create PaymentAttempt and PaymentAttemptHistory

        paymentAttemptsService.createPaymentAttempt(resp.sessionId(), resp.paymentId().orElse(""));

        return resp;
    }
}
