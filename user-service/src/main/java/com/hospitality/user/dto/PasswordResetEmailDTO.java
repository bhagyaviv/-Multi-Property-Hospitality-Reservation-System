package com.hospitality.user.dto;

public class PasswordResetEmailDTO {
    private String recipientEmail;
    private String customerName;
    private String resetLink;
    private int expiryMinutes;

    public PasswordResetEmailDTO() {
    }

    public PasswordResetEmailDTO(String recipientEmail, String customerName, String resetLink, int expiryMinutes) {
        this.recipientEmail = recipientEmail;
        this.customerName = customerName;
        this.resetLink = resetLink;
        this.expiryMinutes = expiryMinutes;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public void setRecipientEmail(String recipientEmail) {
        this.recipientEmail = recipientEmail;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getResetLink() {
        return resetLink;
    }

    public void setResetLink(String resetLink) {
        this.resetLink = resetLink;
    }

    public int getExpiryMinutes() {
        return expiryMinutes;
    }

    public void setExpiryMinutes(int expiryMinutes) {
        this.expiryMinutes = expiryMinutes;
    }
}
