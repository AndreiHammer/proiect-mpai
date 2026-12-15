package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AppliedDiscountDto;
import com.csie.proiectmpai.model.dto.CartSummaryDto;
import com.csie.proiectmpai.model.dto.MoneyDto;
import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PromotionService promotionService;

    private CartService cartService;
    private Product cleanCode;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartItemRepository, productRepository, promotionService, new MpaiShopMapper());
        cleanCode = Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("100.00")))
                .stockQuantity(5)
                .build();
    }

    @Test
    void getCartSummaryReturnsZeroTotalsWhenCartIsEmpty() {
        when(cartItemRepository.findAllByOrderByIdAsc()).thenReturn(Collections.emptyList());

        CartSummaryDto summary = cartService.getCartSummary();

        assertThat(summary.getItems()).isEmpty();
        assertThat(summary.getTotalQuantity()).isZero();
        assertThat(summary.getSubtotal().getAmount()).isEqualByComparingTo("0.00");
        assertThat(summary.getSubtotal().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(summary.getTotalDiscount().getAmount()).isEqualByComparingTo("0.00");
        assertThat(summary.getFinalTotal().getAmount()).isEqualByComparingTo("0.00");
        verifyNoInteractions(promotionService);
    }

    @Test
    void getCartSummaryDelegatesToPromotionServiceAndCombinesBreakdown() {
        CartItem item = CartItem.builder().id(10L).product(cleanCode).quantity(3).build();
        when(cartItemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(item));

        PricingBreakdown breakdown = PricingBreakdown.builder()
                .subtotal(Money.ofRon(new BigDecimal("300.00")))
                .appliedDiscounts(List.of(AppliedDiscountDto.builder()
                        .promotionId(1L)
                        .promotionName("2+1 Free")
                        .promotionType(PromotionType.BUY_TWO_GET_ONE)
                        .discountAmount(MoneyDto.builder()
                                .amount(new BigDecimal("100.00"))
                                .currency(CurrencyCode.RON)
                                .build())
                        .build()))
                .totalDiscount(Money.ofRon(new BigDecimal("100.00")))
                .finalTotal(Money.ofRon(new BigDecimal("200.00")))
                .build();
        when(promotionService.calculatePricing(any(PricingContext.class))).thenReturn(breakdown);

        CartSummaryDto summary = cartService.getCartSummary();

        assertThat(summary.getItems()).hasSize(1);
        assertThat(summary.getTotalQuantity()).isEqualTo(3);
        assertThat(summary.getSubtotal().getAmount()).isEqualByComparingTo("300.00");
        assertThat(summary.getSubtotal().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(summary.getTotalDiscount().getAmount()).isEqualByComparingTo("100.00");
        assertThat(summary.getFinalTotal().getAmount()).isEqualByComparingTo("200.00");
        assertThat(summary.getAppliedDiscounts()).hasSize(1);
    }

    @Test
    void addToCartCreatesNewItemAndIncrementsExistingWithinStock() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(cartItemRepository.findByProductId(1L)).thenReturn(Optional.empty());

        cartService.addToCart(1L, 2);

        ArgumentCaptor<CartItem> captor = ArgumentCaptor.forClass(CartItem.class);
        verify(cartItemRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(2);

        CartItem existing = CartItem.builder().id(10L).product(cleanCode).quantity(2).build();
        when(cartItemRepository.findByProductId(1L)).thenReturn(Optional.of(existing));

        cartService.addToCart(1L, 3);
        assertThat(existing.getQuantity()).isEqualTo(5);
    }

    @Test
    void addToCartValidatesQuantityMissingProductAndStockLimit() {
        assertThatThrownBy(() -> cartService.addToCart(1L, 0))
                .isInstanceOf(IllegalArgumentException.class);

        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartService.addToCart(99L, 1))
                .isInstanceOf(EntityNotFoundException.class);

        CartItem existing = CartItem.builder().id(10L).product(cleanCode).quantity(4).build();
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(cartItemRepository.findByProductId(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> cartService.addToCart(1L, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only 5 in stock");
    }

    @Test
    void updateQuantityUpdatesDeletesOnZeroOrThrowsOnInvalidStockOrMissingItem() {
        CartItem existing = CartItem.builder().id(10L).product(cleanCode).quantity(2).build();
        when(cartItemRepository.findWithProductById(10L)).thenReturn(Optional.of(existing));

        cartService.updateQuantity(10L, 4);
        assertThat(existing.getQuantity()).isEqualTo(4);
        verify(cartItemRepository).save(existing);

        cartService.updateQuantity(10L, 0);
        verify(cartItemRepository).delete(existing);

        assertThatThrownBy(() -> cartService.updateQuantity(10L, 6))
                .isInstanceOf(IllegalArgumentException.class);

        when(cartItemRepository.findWithProductById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartService.updateQuantity(99L, 1))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void removeItemAndClearCartWorkAsExpected() {
        when(cartItemRepository.deleteByIdReturningCount(10L)).thenReturn(1);
        cartService.removeItem(10L);
        verify(cartItemRepository).deleteByIdReturningCount(10L);

        when(cartItemRepository.deleteByIdReturningCount(99L)).thenReturn(0);
        assertThatThrownBy(() -> cartService.removeItem(99L))
                .isInstanceOf(EntityNotFoundException.class);

        cartService.clearCart();
        verify(cartItemRepository).deleteAllInBatch();
    }
}
