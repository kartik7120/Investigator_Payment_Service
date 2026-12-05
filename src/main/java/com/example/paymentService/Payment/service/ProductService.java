package com.example.paymentService.Payment.service;

import com.dodopayments.api.client.DodoPaymentsClient;
import com.dodopayments.api.models.misc.Currency;
import com.dodopayments.api.models.misc.TaxCategory;
import com.dodopayments.api.models.products.Price;
import com.dodopayments.api.models.products.Product;
import com.dodopayments.api.models.products.ProductCreateParams;
import com.example.paymentService.Models.PaymentItems;
import com.example.paymentService.Models.Payments;
import com.example.paymentService.Payment.DTO.PaymentFlightDTO;
import com.example.paymentService.Payment.DTO.PaymentSSRDTO;
import com.example.paymentService.Payment.DTO.PaymentSeatDTO;
import com.example.paymentService.Payment.DTO.ProductDTO;
import com.example.paymentService.Payment.repository.PaymentItemsRepository;
import com.example.paymentService.Payment.repository.PaymentsRepository;
import com.example.paymentService.Payment.DTO.enums.ProductType;
import kotlin.Pair;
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

            Price price = Price.ofOneTime(
                    Price.OneTimePrice.builder()
                            .price(this.getPrice(product.productID(), product.produceType(), product.productID()))
                            .currency(Currency.INR)
                            .build()
            );

            ProductCreateParams productCreateParams =
                    ProductCreateParams.builder()
                            .name(product.name())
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
            paymentItems.setPrice(BigDecimal.valueOf(product.price()));
            paymentItems.setProductName(product.name());
            paymentItems.setPayment(pts);


            paymentItems.setTotalAmount(
                    BigDecimal.valueOf(product.price())
                            .multiply(BigDecimal.valueOf(product.quantity()))
            );

            PaymentItems p = paymentItemsRepository.save(paymentItems);

            paymentItemsIDs.add(Math.toIntExact(p.getId()));

            productList.add(createdProduct);
        }

        return new Pair<>(productList, paymentItemsIDs);
    }

    private Integer getPrice(String productID, ProductType productType, String flightID) {

        URI flightServerURL = serviceInstance.getUri();
        StringBuilder stringBuilder = new StringBuilder();

        switch (productType) {
            case FLIGHT -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).toString()).retrieve().body(String.class);

                PaymentFlightDTO flightDTO = objectMapper.readValue(resp, PaymentFlightDTO.class);

                return flightDTO.price().intValue();
            }

            case SSR -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/ssr/").append(productID).toString()).retrieve().body(String.class);

                PaymentSSRDTO SSRDto = objectMapper.readValue(resp, PaymentSSRDTO.class);

                return SSRDto.price().intValue();
            }

            case SEAT -> {
                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/seat/").append(productID).toString()).retrieve().body(String.class);

                PaymentSeatDTO seatDTO = objectMapper.readValue(resp, PaymentSeatDTO.class);

                return seatDTO.price();
            }
        }

        return 0;
    }
}