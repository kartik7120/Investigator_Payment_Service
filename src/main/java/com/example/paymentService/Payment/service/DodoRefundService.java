package com.example.paymentService.Payment.service;

import com.dodopayments.api.models.refunds.Refund;
import com.dodopayments.api.models.refunds.RefundCreateParams;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DodoRefundService {

    @Autowired
    private DodoClient dodoClient;

    public Refund initiateRefund(String paymentID) {

        RefundCreateParams params = RefundCreateParams.builder()
                .paymentId("payment_id")
                .build();

        return dodoClient.getClient().refunds().create(params);
    }
}
