package com.example.paymentService.Payment.service;

import com.example.paymentService.AI_Backend_Client.BackendClient;
import com.example.paymentService.Payment.DTO.BookingConfirmedDTO;
import com.example.paymentService.Payment.DTO.BookingSuccessEvent;
import com.example.paymentService.Payment.DTO.enums.KafkaTopics;
import com.netflix.discovery.converters.Auto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;

@Service
public class ConfirmBookingService {

    @Autowired
    private RestClient restclient;

    @Autowired
    private KafkaProducerService kafkaProducerService;

    public String confirmBooking(BookingConfirmedDTO bookingConfirmedDTO, String paymentID) {

        URI flightServerURL = BackendClient.getBackendUri();

        StringBuilder stringBuilder = new StringBuilder();

        stringBuilder.append(flightServerURL)
                .append("/confirmBooking/")
                .append(paymentID);

        String resp = restclient.post()
                .uri(stringBuilder.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(bookingConfirmedDTO)
                .retrieve()
                .body(String.class);

        return resp;
    }

    public void PublishConfirmBooking(BookingSuccessEvent bookingSuccessEvent) {

        kafkaProducerService.Publish(String.valueOf(bookingSuccessEvent), KafkaTopics.BOOKING_SUCCESS, bookingSuccessEvent.idempotencyKey());
    }

}
