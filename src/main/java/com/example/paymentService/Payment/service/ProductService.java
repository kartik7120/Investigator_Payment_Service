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

            System.out.println("product type :" + product.productType());

            ApiResponse trip = this.getPrice(
                    product.productID(), product.productType(), product.productID()
            );

            BigDecimal p = null;
            String productName = "";

            System.out.println("Trip : " + trip);

            if (trip instanceof PaymentFlightDTO flight) {
                // 'flight' is already cast to PaymentFlightDTO

                for (BasePriceDTO basePriceArr : flight.basePrice()) {

                    if (basePriceArr.fareType() == product.fareType()) {

                        p = basePriceArr.basePrice().multiply(BigDecimal.valueOf(100));

                    }
                }


//                Take out the base price for the respective fare type

                productName = flight.flightNumber();

            } else if (trip instanceof PaymentSSRDTO ssrdto) {
                // 'ssrdto' is already cast to PaymentSSRDTO

                p = BigDecimal.valueOf(ssrdto.price().intValue()).multiply(BigDecimal.valueOf(100));
                productName = ssrdto.ssrType();

            } else if (trip instanceof PaymentSeatDTO seatDTO) {
                // 'third' is already cast to YourThirdDTO

                p = BigDecimal.valueOf(seatDTO.price()).multiply(BigDecimal.valueOf(100));
                productName = seatDTO.seatName();
            }

            Price price = Price.ofOneTime(
                    Price.OneTimePrice.builder()
                            .price(p.intValue())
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
            paymentItems.setPrice(p);
            paymentItems.setProductName(productName);
            paymentItems.setPayment(pts);

            paymentItems.setTotalAmount(
                    p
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

                System.out.println("flight Server URL : " + (flightServerURL + "/getFlight/" + flightID));

                String resp = restclient.get()
                        .uri(flightServerURL + "/getFlight/" + flightID)
                        .retrieve()
                        .body(String.class);

                System.out.println("flight = " + resp);
                return objectMapper.readValue(resp, PaymentFlightDTO.class);
            }

            case SSR -> {

                System.out.println("SSR Server URL : " + (flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/ssr/").append(productID).toString()));

                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/ssr/").append(productID).toString()).retrieve().body(String.class);

                System.out.println("ssr = " + resp);

                return objectMapper.readValue(resp, PaymentSSRDTO.class);
            }

            case SEAT -> {

                System.out.println("SEAT URI : " + flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/seat/").append(productID).toString());

                String resp = restclient.get().uri(flightServerURL + stringBuilder.append("/flight/").append(flightID).append("/seat/").append(productID).toString()).retrieve().body(String.class);

                System.out.println("seat = " + resp);

                return objectMapper.readValue(resp, PaymentSeatDTO.class);
            }
        }

        return null;
    }
}