package com.example.paymentService.Payment.service;

import com.dodopayments.api.client.DodoPaymentsClient;
import com.dodopayments.api.models.misc.Currency;
import com.dodopayments.api.models.misc.TaxCategory;
import com.dodopayments.api.models.products.Price;
import com.dodopayments.api.models.products.Product;
import com.dodopayments.api.models.products.ProductCreateParams;
import com.example.paymentService.Models.PaymentItems;
import com.example.paymentService.Models.Payments;
import com.example.paymentService.Payment.DTO.*;
import com.example.paymentService.Payment.repository.PaymentItemsRepository;
import com.example.paymentService.Payment.repository.PaymentsRepository;
import com.example.paymentService.Payment.DTO.enums.ProductType;
import kotlin.Pair;
import kotlin.Triple;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final DodoPaymentsClient client;
    private final PaymentItemsRepository paymentItemsRepository;
    private final PaymentsRepository paymentsRepository;


    @Autowired
    private RestClient restclient;

    @Autowired
    @Qualifier("demoServiceInstance")
    private ServiceInstance serviceInstance;

    @Autowired
    private ObjectMapper objectMapper;

    public Pair<List<Product>, List<Integer>> createProducts(List<ProductDTO> products, String idempotentKey) {

        List<Product> productList = new ArrayList<>();
        List<Integer> paymentItemsIDs = new ArrayList<>();

        for (ProductDTO product : products) {

//            Instead of taking the price from the product in the body, we get the price from the database

//            Retrieve price and also add the product type in the products class so we know from which table get price from

            ApiResponse trip = this.getPrice(
                    product.productID(), product.produceType(), product.productID()
            );

            int p = 0;
            String productName = "";

            if (trip instanceof PaymentFlightDTO flight) {
                // 'flight' is already cast to PaymentFlightDTO

                p = flight.price().intValue();
                productName = flight.name();

            } else if (trip instanceof PaymentSSRDTO ssrdto) {
                // 'ssrdto' is already cast to PaymentSSRDTO

                p = ssrdto.price().intValue();
                productName = ssrdto.ssrType();

            } else if (trip instanceof PaymentSeatDTO seatDTO) {
                // 'third' is already cast to YourThirdDTO

                p = seatDTO.price();
                productName = seatDTO.seatName();
            }

            Price price = Price.ofOneTime(
                    Price.OneTimePrice.builder()
                            .price(p)
                            .currency(Currency.INR)
                            .build()
            );

            ProductCreateParams productCreateParams =
                    ProductCreateParams.builder()
                            .name(productName)
                            .price(price)
                            .taxCategory(TaxCategory.DIGITAL_PRODUCTS)
                            .build();

            Product createdProduct =
                    client.products().create(productCreateParams);

            Payments pts = paymentsRepository.findByIdempotencyKey(idempotentKey).orElse(null);

            // Save payment item in database
            PaymentItems paymentItems = new PaymentItems();

            paymentItems.setProductId(product.productID());
            paymentItems.setQuantity(product.quantity());
            paymentItems.setPrice(BigDecimal.valueOf(p));
            paymentItems.setProductName(productName);
            paymentItems.setPayment(pts);

            paymentItems.setTotalAmount(
                    BigDecimal.valueOf(p)
                            .multiply(BigDecimal.valueOf(product.quantity()))
            );

            PaymentItems pt = paymentItemsRepository.save(paymentItems);

            paymentItemsIDs.add(Math.toIntExact(pt.getId()));

            productList.add(createdProduct);
        }

        return new Pair<>(productList, paymentItemsIDs);
    }


    private ApiResponse getPrice(String productID, ProductType productType, String flightID) {

        URI flightServerURL = serviceInstance.getUri();
        StringBuilder stringBuilder = new StringBuilder();

        switch (productType) {
            case FLIGHT -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).toString()).retrieve().body(String.class);

                return objectMapper.readValue(resp, PaymentFlightDTO.class);
            }

            case SSR -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/ssr/").append(productID).toString()).retrieve().body(String.class);

                return objectMapper.readValue(resp, PaymentSSRDTO.class);
            }

            case SEAT -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/seat/").append(productID).toString()).retrieve().body(String.class);

                return objectMapper.readValue(resp, PaymentSeatDTO.class);
            }
        }

        return null;
    }
}