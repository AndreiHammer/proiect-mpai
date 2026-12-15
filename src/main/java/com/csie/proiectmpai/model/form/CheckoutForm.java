package com.csie.proiectmpai.model.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutForm {

    @NotBlank(message = "Customer name is required")
    @Size(max = 150, message = "Customer name must be at most 150 characters")
    private String customerName;

    @NotBlank(message = "Customer email is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 150, message = "Customer email must be at most 150 characters")
    private String customerEmail;

    @NotBlank(message = "Shipping address is required")
    @Size(max = 300, message = "Shipping address must be at most 300 characters")
    private String shippingAddress;

    @Builder.Default
    private Boolean payNow = Boolean.FALSE;

    public boolean isPayNow() {
        return Boolean.TRUE.equals(payNow);
    }
}
