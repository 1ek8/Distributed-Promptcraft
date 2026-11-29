package com.promptcraft.account.service;

import com.promptcraft.account.dto.subscription.CheckoutRequest;
import com.promptcraft.account.dto.subscription.CheckoutResponse;
import com.promptcraft.account.dto.subscription.PortalResponse;
import com.stripe.exception.StripeException;
import com.stripe.model.StripeObject;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;


public interface PaymentProcessor {

    CheckoutResponse createCheckoutSessionUrl(CheckoutRequest request) throws StripeException;

    PortalResponse openCustomerPortal();

    void handleWebhookEvent(String type, StripeObject stripeObject, Map<String, String> metadata);
}
