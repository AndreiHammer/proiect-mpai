package com.csie.proiectmpai.model.valueobject;

import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void factoriesNormalizeScaleWithHalfUpAndRejectNulls() {
        Money roundedUp = Money.ofRon(new BigDecimal("10.005"));
        Money roundedDown = Money.ofRon(new BigDecimal("10.004"));
        Money roundedHalfUpOdd = Money.of(new BigDecimal("10.015"), CurrencyCode.EUR);

        assertThat(roundedUp.getAmount()).isEqualByComparingTo("10.01");
        assertThat(roundedUp.getCurrencyCode()).isEqualTo(CurrencyCode.RON);
        assertThat(roundedDown.getAmount()).isEqualByComparingTo("10.00");
        assertThat(roundedHalfUpOdd.getAmount()).isEqualByComparingTo("10.02");
        assertThat(roundedHalfUpOdd.getCurrencyCode()).isEqualTo(CurrencyCode.EUR);

        assertThat(Money.zeroRon()).isEqualTo(Money.zero(CurrencyCode.RON));
        assertThat(Money.zero(CurrencyCode.EUR).isZero()).isTrue();

        assertThatThrownBy(() -> Money.of(null, CurrencyCode.RON)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Money.of(BigDecimal.TEN, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Money.ofRon(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Money.zero(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void arithmeticOperationsPreserveCurrencyAndScale() {
        Money a = Money.ofRon(new BigDecimal("100.00"));
        Money b = Money.ofRon(new BigDecimal("25.50"));

        assertThat(a.add(b)).isEqualTo(Money.ofRon(new BigDecimal("125.50")));
        assertThat(a.subtract(b)).isEqualTo(Money.ofRon(new BigDecimal("74.50")));
        assertThat(b.multiply(3)).isEqualTo(Money.ofRon(new BigDecimal("76.50")));
        assertThat(Money.ofRon(new BigDecimal("33.30")).percentage(new BigDecimal("15.00")))
                .isEqualTo(Money.ofRon(new BigDecimal("5.00")));
        assertThat(a.min(b)).isEqualTo(b);
        assertThat(a.max(b)).isEqualTo(a);
    }

    @Test
    void predicatesAndCompareToWorkAsExpected() {
        Money zero = Money.zeroRon();
        Money positive = Money.ofRon(new BigDecimal("50.00"));
        Money negative = Money.ofRon(new BigDecimal("-10.00"));

        assertThat(zero.isZero()).isTrue();
        assertThat(zero.isPositive()).isFalse();
        assertThat(zero.isNegative()).isFalse();
        assertThat(zero.isZeroOrNegative()).isTrue();

        assertThat(positive.isZero()).isFalse();
        assertThat(positive.isPositive()).isTrue();
        assertThat(positive.isNegative()).isFalse();
        assertThat(positive.isZeroOrNegative()).isFalse();

        assertThat(negative.isNegative()).isTrue();
        assertThat(negative.isZeroOrNegative()).isTrue();

        assertThat(positive.isGreaterThanOrEqualTo(zero)).isTrue();
        assertThat(positive.isGreaterThanOrEqualTo(Money.ofRon(new BigDecimal("50.0")))).isTrue();
        assertThat(zero.isGreaterThanOrEqualTo(positive)).isFalse();
        assertThat(positive.compareTo(negative)).isPositive();
        assertThat(negative.compareTo(positive)).isNegative();
    }

    @Test
    void equalsAndHashCodeAreScaleIndependentAndCurrencySensitiveAndToStringIsReadable() {
        Money tenNoScale = Money.ofRon(new BigDecimal("10"));
        Money tenTwoDecimals = Money.ofRon(new BigDecimal("10.00"));
        Money tenEur = Money.of(new BigDecimal("10.00"), CurrencyCode.EUR);

        assertThat(tenNoScale).isEqualTo(tenTwoDecimals);
        assertThat(tenNoScale.hashCode()).isEqualTo(tenTwoDecimals.hashCode());
        assertThat(tenNoScale).isNotEqualTo(tenEur);
        assertThat(Money.ofRon(new BigDecimal("100")).toString()).isEqualTo("100.00 RON");
    }

    @Test
    void currencyMismatchAndNullArgumentsThrowIllegalArgumentException() {
        Money ron = Money.ofRon(new BigDecimal("100.00"));
        Money eur = Money.of(new BigDecimal("100.00"), CurrencyCode.EUR);

        assertThatThrownBy(() -> ron.add(eur))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Currency mismatch");
        assertThatThrownBy(() -> ron.subtract(eur)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ron.min(eur)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ron.max(eur)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ron.compareTo(eur)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ron.isGreaterThanOrEqualTo(eur)).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> ron.add(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ron.percentage(null)).isInstanceOf(NullPointerException.class);
    }
}
