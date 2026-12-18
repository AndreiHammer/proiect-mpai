package com.csie.proiectmpai.model.form;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FormValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @Test
    void validProductFormPassesValidation() {
        ProductForm form = ProductForm.builder()
                .sku("BOOK-999")
                .name("Refactoring")
                .description("Improving the design of existing code")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("135.50"))
                .stockQuantity(0)
                .build();

        assertThat(validator.validate(form)).isEmpty();
    }

    @Test
    void invalidProductFormProducesConstraintViolations() {
        ProductForm form = ProductForm.builder()
                .sku(" ")
                .name("")
                .category(null)
                .price(new BigDecimal("0.00"))
                .stockQuantity(-1)
                .build();

        Set<ConstraintViolation<ProductForm>> violations = validator.validate(form);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("sku", "name", "category", "price", "stockQuantity");
    }

    @Test
    void validPromotionFormsPassValidation() {
        PromotionForm percentage = PromotionForm.builder()
                .name("15% Off Books")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.BOOKS)
                .discountPercentage(new BigDecimal("15.00"))
                .priority(1)
                .build();

        PromotionForm buyTwoGetOne = PromotionForm.builder()
                .name("2+1 Free")
                .type(PromotionType.BUY_TWO_GET_ONE)
                .targetCategory(ProductCategory.BOOKS)
                .priority(0)
                .build();

        PromotionForm threshold = PromotionForm.builder()
                .name("50 RON Off >= 300")
                .type(PromotionType.THRESHOLD)
                .discountAmount(new BigDecimal("50.00"))
                .minOrderAmount(new BigDecimal("300.00"))
                .priority(2)
                .build();

        assertThat(validator.validate(percentage)).isEmpty();
        assertThat(validator.validate(buyTwoGetOne)).isEmpty();
        assertThat(validator.validate(threshold)).isEmpty();
    }

    @Test
    void invalidPromotionFormsFailFieldAndCrossFieldValidation() {
        PromotionForm overHundredPercent = PromotionForm.builder()
                .name("Bad Percent")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("120.00"))
                .priority(1)
                .build();

        assertThat(validator.validate(overHundredPercent))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("discountPercentage", "discountPercentageValidForType");

        PromotionForm missingThresholdMin = PromotionForm.builder()
                .name("Bad Threshold")
                .type(PromotionType.THRESHOLD)
                .discountAmount(new BigDecimal("50.00"))
                .minOrderAmount(null)
                .priority(-1)
                .build();

        assertThat(validator.validate(missingThresholdMin))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("priority", "minOrderAmountValidForThreshold");

        PromotionForm missingThresholdDiscount = PromotionForm.builder()
                .name("Missing Threshold Discount")
                .type(PromotionType.THRESHOLD)
                .discountAmount(null)
                .minOrderAmount(new BigDecimal("200.00"))
                .priority(1)
                .build();

        assertThat(validator.validate(missingThresholdDiscount))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("discountAmountValidForType");
    }

    @Test
    void validRegistrationFormPassesValidation() {
        RegistrationForm form = RegistrationForm.builder()
                .username("new_customer.1")
                .email("new.customer@example.com")
                .fullName("New Customer")
                .password("secret123")
                .confirmPassword("secret123")
                .build();

        assertThat(validator.validate(form)).isEmpty();
    }

    @Test
    void invalidRegistrationFormFailsFieldAndPasswordMatchValidation() {
        RegistrationForm form = RegistrationForm.builder()
                .username("bad user!")
                .email("not-an-email")
                .fullName(" ")
                .password("123")
                .confirmPassword("456")
                .build();

        assertThat(validator.validate(form))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder(
                        "username", "email", "fullName", "password", "passwordsMatching");
    }
}
