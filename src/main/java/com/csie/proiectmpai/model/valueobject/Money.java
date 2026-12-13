package com.csie.proiectmpai.model.valueobject;

import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Money implements Comparable<Money> {

    public static final int DEFAULT_SCALE = 2;
    public static final RoundingMode DEFAULT_ROUNDING_MODE = RoundingMode.HALF_UP;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(length = 3)
    private CurrencyCode currencyCode;

    private Money(BigDecimal amount, CurrencyCode currencyCode) {
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(currencyCode, "Currency code must not be null");
        this.amount = amount.setScale(DEFAULT_SCALE, DEFAULT_ROUNDING_MODE);
        this.currencyCode = currencyCode;
    }

    public static Money of(BigDecimal amount, CurrencyCode currencyCode) {
        return new Money(amount, currencyCode);
    }

    public static Money ofRon(BigDecimal amount) {
        return new Money(amount, CurrencyCode.RON);
    }

    public static Money zero(CurrencyCode currencyCode) {
        return new Money(BigDecimal.ZERO, currencyCode);
    }

    public static Money zeroRon() {
        return new Money(BigDecimal.ZERO, CurrencyCode.RON);
    }

    private void requireSameCurrency(Money other) {
        if (other == null) {
            throw new IllegalArgumentException("Other money must not be null");
        }
        if (this.currencyCode == null || other.currencyCode == null) {
            throw new IllegalArgumentException("Currency code must not be null");
        }
        if (this.currencyCode != other.currencyCode) {
            throw new IllegalArgumentException(
                    "Currency mismatch: expected " + this.currencyCode + " but got " + other.currencyCode);
        }
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currencyCode);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.subtract(other.amount), this.currencyCode);
    }

    public Money multiply(int quantity) {
        return new Money(this.amount.multiply(BigDecimal.valueOf(quantity)), this.currencyCode);
    }

    public Money percentage(BigDecimal percent) {
        Objects.requireNonNull(percent, "Percentage must not be null");
        return new Money(
                this.amount.multiply(percent).divide(BigDecimal.valueOf(100), DEFAULT_SCALE, DEFAULT_ROUNDING_MODE),
                this.currencyCode);
    }

    public Money min(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount) <= 0 ? this : other;
    }

    public Money max(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount) >= 0 ? this : other;
    }

    public boolean isZero() {
        return this.amount.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isPositive() {
        return this.amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isNegative() {
        return this.amount.compareTo(BigDecimal.ZERO) < 0;
    }

    public boolean isZeroOrNegative() {
        return this.amount.compareTo(BigDecimal.ZERO) <= 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        return compareTo(other) >= 0;
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return this.amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Money other)) {
            return false;
        }
        if (this.currencyCode != other.currencyCode) {
            return false;
        }
        if (this.amount == null) {
            return other.amount == null;
        }
        return other.amount != null && this.amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        final BigDecimal normalizedAmount;
        if (this.amount == null) {
            normalizedAmount = null;
        } else if (this.amount.compareTo(BigDecimal.ZERO) == 0) {
            normalizedAmount = BigDecimal.ZERO;
        } else {
            normalizedAmount = this.amount.stripTrailingZeros();
        }
        return Objects.hash(normalizedAmount, currencyCode);
    }

    @Override
    public String toString() {
        final String amountText = amount == null ? "null" : amount.toPlainString();
        final String currencyText = currencyCode == null ? "null" : currencyCode.getCurrencyCode();
        return amountText + " " + currencyText;
    }
}
