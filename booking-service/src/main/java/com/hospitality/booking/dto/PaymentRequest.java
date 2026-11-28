package com.hospitality.booking.dto;

public class PaymentRequest {
    private Boolean simulateFailure = false;
    private String paymentMethod = "SIMULATED_CARD";

    public PaymentRequest() {}

    public PaymentRequest(Boolean simulateFailure, String paymentMethod) {
        this.simulateFailure = simulateFailure;
        this.paymentMethod = paymentMethod;
    }

    public Boolean getSimulateFailure() { return simulateFailure; }
    public void setSimulateFailure(Boolean simulateFailure) { this.simulateFailure = simulateFailure; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
}
