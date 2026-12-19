package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AppliedDiscountDto;
import com.csie.proiectmpai.model.dto.CartSummaryDto;
import com.csie.proiectmpai.model.dto.MoneyDto;
import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.UserCartDto;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final Long USER_ID = 100L;
    private static final Long OTHER_USER_ID = 200L;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PromotionService promotionService;

    private CartService cartService;
    private Product cleanCode;

    @BeforeEach
    void setUp() {
        cartService = new CartService(
                cartItemRepository, productRepository, userRepository, promotionService, new MpaiShopMapper());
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
        when(cartItemRepository.findAllByUserIdOrderByIdAsc(USER_ID)).thenReturn(Collections.emptyList());

        CartSummaryDto summary = cartService.getCartSummary(USER_ID);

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
        when(cartItemRepository.findAllByUserIdOrderByIdAsc(USER_ID)).thenReturn(List.of(item));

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

        CartSummaryDto summary = cartService.getCartSummary(USER_ID);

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
        User userRef = User.builder().id(USER_ID).username("andrei").build();
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(cartItemRepository.findByUserIdAndProductId(USER_ID, 1L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(userRef);

        cartService.addToCart(USER_ID, 1L, 2);

        ArgumentCaptor<CartItem> captor = ArgumentCaptor.forClass(CartItem.class);
        verify(cartItemRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(2);
        assertThat(captor.getValue().getUser()).isEqualTo(userRef);

        CartItem existing = CartItem.builder().id(10L).user(userRef).product(cleanCode).quantity(2).build();
        when(cartItemRepository.findByUserIdAndProductId(USER_ID, 1L)).thenReturn(Optional.of(existing));

        cartService.addToCart(USER_ID, 1L, 3);
        assertThat(existing.getQuantity()).isEqualTo(5);
    }

    @Test
    void addToCartValidatesQuantityMissingProductAndStockLimit() {
        assertThatThrownBy(() -> cartService.addToCart(USER_ID, 1L, 0))
                .isInstanceOf(IllegalArgumentException.class);

        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartService.addToCart(USER_ID, 99L, 1))
                .isInstanceOf(EntityNotFoundException.class);

        CartItem existing = CartItem.builder().id(10L).product(cleanCode).quantity(4).build();
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(cartItemRepository.findByUserIdAndProductId(USER_ID, 1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> cartService.addToCart(USER_ID, 1L, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only 5 in stock");

        when(cartItemRepository.findByUserIdAndProductId(USER_ID, 1L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(USER_ID)).thenReturn(User.builder().id(USER_ID).build());
        when(cartItemRepository.saveAndFlush(any(CartItem.class)))
                .thenThrow(new DataIntegrityViolationException("unique cart item"));
        assertThatThrownBy(() -> cartService.addToCart(USER_ID, 1L, 1))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("concurrently");
    }

    @Test
    void updateQuantityUpdatesDeletesOnZeroOrThrowsOnInvalidStockOrMissingItem() {
        CartItem existing = CartItem.builder().id(10L).product(cleanCode).quantity(2).build();
        when(cartItemRepository.findWithProductByIdAndUserId(10L, USER_ID)).thenReturn(Optional.of(existing));

        cartService.updateQuantity(USER_ID, 10L, 4);
        assertThat(existing.getQuantity()).isEqualTo(4);
        verify(cartItemRepository).save(existing);

        cartService.updateQuantity(USER_ID, 10L, 0);
        verify(cartItemRepository).delete(existing);

        assertThatThrownBy(() -> cartService.updateQuantity(USER_ID, 10L, 6))
                .isInstanceOf(IllegalArgumentException.class);

        when(cartItemRepository.findWithProductByIdAndUserId(99L, USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartService.updateQuantity(USER_ID, 99L, 1))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void removeItemAndClearCartWorkAsExpected() {
        when(cartItemRepository.deleteByIdAndUserIdReturningCount(10L, USER_ID)).thenReturn(1);
        cartService.removeItem(USER_ID, 10L);
        verify(cartItemRepository).deleteByIdAndUserIdReturningCount(10L, USER_ID);

        when(cartItemRepository.deleteByIdAndUserIdReturningCount(99L, USER_ID)).thenReturn(0);
        assertThatThrownBy(() -> cartService.removeItem(USER_ID, 99L))
                .isInstanceOf(EntityNotFoundException.class);

        cartService.clearCart(USER_ID);
        verify(cartItemRepository).deleteAllByUserId(USER_ID);
    }

    @Test
    void getCartItemCountReturnsZeroForAnonymousUserWithoutQueryingDb() {
        assertThat(cartService.getCartItemCount(null)).isZero();
        verifyNoInteractions(cartItemRepository);
    }

    @Test
    void multiUserIsolationPreventsCrossUserCartMutation() {
        when(cartItemRepository.findWithProductByIdAndUserId(10L, OTHER_USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cartService.updateQuantity(OTHER_USER_ID, 10L, 1))
                .isInstanceOf(EntityNotFoundException.class);

        when(cartItemRepository.deleteByIdAndUserIdReturningCount(10L, OTHER_USER_ID)).thenReturn(0);
        assertThatThrownBy(() -> cartService.removeItem(OTHER_USER_ID, 10L))
                .isInstanceOf(EntityNotFoundException.class);

        cartService.clearCart(USER_ID);
        verify(cartItemRepository).deleteAllByUserId(USER_ID);
    }

    @Test
    void getAllCustomerCartsLoadsActivePromotionsOnceAcrossMultipleNonEmptyCarts() {
        User customer1 = User.builder()
                .id(1L).username("alice").fullName("Alice").email("alice@example.com").role(UserRole.CUSTOMER).build();
        User customer2 = User.builder()
                .id(2L).username("bob").fullName("Bob").email("bob@example.com").role(UserRole.CUSTOMER).build();
        User customer3 = User.builder()
                .id(3L).username("charlie").fullName("Charlie").email("charlie@example.com").role(UserRole.CUSTOMER).build();

        CartItem aliceItem = CartItem.builder().id(11L).user(customer1).product(cleanCode).quantity(2).build();
        CartItem bobItem = CartItem.builder().id(12L).user(customer2).product(cleanCode).quantity(1).build();

        List<Promotion> activePromotions = List.of(Promotion.builder()
                .id(5L)
                .name("10% Books")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.BOOKS)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build());

        when(userRepository.findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(customer1, customer2, customer3), inv.getArgument(1), 3));
        when(cartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(List.of(1L, 2L, 3L)))
                .thenReturn(List.of(aliceItem, bobItem));
        when(promotionService.getActivePromotionEntities()).thenReturn(activePromotions);
        when(promotionService.calculatePricing(any(PricingContext.class), eq(activePromotions)))
                .thenAnswer(inv -> {
                    PricingContext ctx = inv.getArgument(0);
                    return PricingBreakdown.builder()
                            .subtotal(ctx.getSubtotal())
                            .totalDiscount(Money.zeroRon())
                            .finalTotal(ctx.getSubtotal())
                            .build();
                });

        List<UserCartDto> carts = cartService.getAllCustomerCarts(null, PageRequest.of(0, 12)).getContent();

        assertThat(carts).hasSize(3);
        assertThat(carts.get(0).getCart().getTotalQuantity()).isEqualTo(2);
        assertThat(carts.get(0).getCart().getFinalTotal().getAmount()).isEqualByComparingTo("200.00");
        assertThat(carts.get(1).getCart().getTotalQuantity()).isEqualTo(1);
        assertThat(carts.get(1).getCart().getFinalTotal().getAmount()).isEqualByComparingTo("100.00");
        assertThat(carts.get(2).getCart().getTotalQuantity()).isZero();

        verify(promotionService, times(1)).getActivePromotionEntities();
        verify(promotionService, times(2)).calculatePricing(any(PricingContext.class), eq(activePromotions));
        verify(promotionService, never()).calculatePricing(any(PricingContext.class));
    }

    @Test
    void getAllCustomerCartsSkipsLoadingPromotionsWhenAllCartsAreEmpty() {
        User customer1 = User.builder()
                .id(1L).username("alice").fullName("Alice").email("alice@example.com").role(UserRole.CUSTOMER).build();
        User customer2 = User.builder()
                .id(2L).username("bob").fullName("Bob").email("bob@example.com").role(UserRole.CUSTOMER).build();

        when(userRepository.findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(customer1, customer2), inv.getArgument(1), 2));
        when(cartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(List.of(1L, 2L))).thenReturn(List.of());

        List<UserCartDto> carts = cartService.getAllCustomerCarts(null, PageRequest.of(0, 12)).getContent();

        assertThat(carts).hasSize(2);
        assertThat(carts).allSatisfy(cart -> assertThat(cart.getCart().getTotalQuantity()).isZero());
        verifyNoInteractions(promotionService);
    }

    @Test
    void getCartSummaryWithPreloadedPromotionsUsesPreloadedOverloadWithoutDbQuery() {
        CartItem item = CartItem.builder().id(10L).product(cleanCode).quantity(2).build();
        List<Promotion> preloadedPromotions = List.of(Promotion.builder()
                .id(5L)
                .name("10% Books")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.BOOKS)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build());

        PricingBreakdown breakdown = PricingBreakdown.builder()
                .subtotal(Money.ofRon(new BigDecimal("200.00")))
                .totalDiscount(Money.ofRon(new BigDecimal("20.00")))
                .finalTotal(Money.ofRon(new BigDecimal("180.00")))
                .build();

        when(cartItemRepository.findAllByUserIdOrderByIdAsc(USER_ID)).thenReturn(List.of(item));
        when(promotionService.calculatePricing(any(PricingContext.class), eq(preloadedPromotions)))
                .thenReturn(breakdown);

        CartSummaryDto summary = cartService.getCartSummary(USER_ID, preloadedPromotions);

        assertThat(summary.getTotalQuantity()).isEqualTo(2);
        assertThat(summary.getTotalDiscount().getAmount()).isEqualByComparingTo("20.00");
        assertThat(summary.getFinalTotal().getAmount()).isEqualByComparingTo("180.00");
        verify(promotionService, times(1)).calculatePricing(any(PricingContext.class), eq(preloadedPromotions));
        verify(promotionService, never()).calculatePricing(any(PricingContext.class));
        verify(promotionService, never()).getActivePromotionEntities();
    }

    @Test
    void getAllCustomerCartsPageableHydratesOnlyCurrentPageAndPreloadsPromotionsOnce() {
        User customer1 = User.builder()
                .id(1L).username("alice").fullName("Alice").email("alice@example.com").role(UserRole.CUSTOMER).build();
        User customer2 = User.builder()
                .id(2L).username("bob").fullName("Bob").email("bob@example.com").role(UserRole.CUSTOMER).build();

        CartItem aliceItem = CartItem.builder().id(11L).user(customer1).product(cleanCode).quantity(2).build();
        List<Promotion> activePromotions = List.of(Promotion.builder()
                .id(5L)
                .name("10% Books")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.BOOKS)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build());

        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "id"));
        when(userRepository.findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(customer1, customer2), inv.getArgument(1), 2));
        when(cartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(List.of(1L, 2L)))
                .thenReturn(List.of(aliceItem));
        when(promotionService.getActivePromotionEntities()).thenReturn(activePromotions);
        when(promotionService.calculatePricing(any(PricingContext.class), eq(activePromotions)))
                .thenAnswer(inv -> {
                    PricingContext ctx = inv.getArgument(0);
                    return PricingBreakdown.builder()
                            .subtotal(ctx.getSubtotal())
                            .totalDiscount(Money.zeroRon())
                            .finalTotal(ctx.getSubtotal())
                            .build();
                });

        Page<UserCartDto> result = cartService.getAllCustomerCarts(null, oversizedAndSorted);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(userRepository).findAllByRoleOrderByFullNameAsc(eq(UserRole.CUSTOMER), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();

        verify(cartItemRepository, times(1)).findAllByUserIdInOrderByUserIdAscIdAsc(List.of(1L, 2L));
        verify(promotionService, times(1)).getActivePromotionEntities();
        verify(promotionService, times(1)).calculatePricing(any(PricingContext.class), eq(activePromotions));

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).getCart().getTotalQuantity()).isEqualTo(2);
        assertThat(result.getContent().get(1).getCart().getTotalQuantity()).isZero();
    }

    @Test
    void getAllCustomerCartsPageableWithFilterUserIdHandlesPageBoundsAndMissingUser() {
        User customer1 = User.builder()
                .id(1L).username("alice").fullName("Alice").email("alice@example.com").role(UserRole.CUSTOMER).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(customer1));
        when(cartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(List.of(1L))).thenReturn(List.of());

        Page<UserCartDto> page0 = cartService.getAllCustomerCarts(1L, PageRequest.of(0, 12));
        assertThat(page0.getContent()).hasSize(1);
        assertThat(page0.getTotalElements()).isEqualTo(1L);

        Page<UserCartDto> page1 = cartService.getAllCustomerCarts(1L, PageRequest.of(1, 12));
        assertThat(page1.getContent()).isEmpty();
        assertThat(page1.getTotalElements()).isEqualTo(1L);

        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        Page<UserCartDto> missing = cartService.getAllCustomerCarts(99L, PageRequest.of(0, 12));
        assertThat(missing.getContent()).isEmpty();
        assertThat(missing.getTotalElements()).isZero();

        verify(cartItemRepository, times(1)).findAllByUserIdInOrderByUserIdAscIdAsc(any());
        verifyNoInteractions(promotionService);
    }
}
