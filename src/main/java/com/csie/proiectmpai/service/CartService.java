package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class CartService {
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final PromotionService promotionService;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public CartSummaryDto getCartSummary() {
        final List<CartItem> cartItems = cartItemRepository.findAllByOrderByIdAsc();

        if (cartItems.isEmpty()) {
            log.info("Cart summary requested: cart is empty");
            final BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return CartSummaryDto.builder()
                    .totalQuantity(0)
                    .subtotal(zero)
                    .totalDiscount(zero)
                    .finalTotal(zero)
                    .build();
        }

        final List<CartItemDto> items = cartItems.stream()
                .map(mpaiShopMapper::toCartItemDto)
                .toList();

        final List<PricingLineItem> pricingItems = cartItems.stream()
                .map(mpaiShopMapper::toPricingLineItem)
                .toList();

        final int totalQuantity = cartItems.stream()
                .map(CartItem::getQuantity)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();

        final BigDecimal subtotal = pricingItems.stream()
                .map(PricingLineItem::getLineTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        final PricingContext context = PricingContext.builder()
                .items(pricingItems)
                .subtotal(subtotal)
                .build();

        final PricingBreakdown breakdown = promotionService.calculatePricing(context);
        log.info("Cart summary built: {} line item(s), totalQty={}, subtotal={}, totalDiscount={}, finalTotal={}",
                items.size(), totalQuantity, breakdown.getSubtotal(),
                breakdown.getTotalDiscount(), breakdown.getFinalTotal());

        return CartSummaryDto.builder()
                .items(items)
                .totalQuantity(totalQuantity)
                .subtotal(breakdown.getSubtotal())
                .appliedDiscounts(breakdown.getAppliedDiscounts())
                .totalDiscount(breakdown.getTotalDiscount())
                .finalTotal(breakdown.getFinalTotal())
                .build();
    }

    @Transactional(readOnly = true)
    public int getCartItemCount() {
        return cartItemRepository.getTotalQuantity();
    }

    @Transactional
    public void addToCart(Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }

        final Product product = productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found with id: " + productId));

        final Optional<CartItem> existing = cartItemRepository.findByProductId(productId);

        final int currentQuantity = existing.map(CartItem::getQuantity).orElse(0);
        final int newQuantity = currentQuantity + quantity;

        final Integer stock = product.getStockQuantity();
        if (stock == null || newQuantity > stock) {
            log.warn("Rejected addToCart for productId={} ('{}'): requested={}, inCart={}, stock={}",
                    productId, product.getName(), quantity, currentQuantity, stock);
            throw new IllegalArgumentException(String.format(
                    "Cannot add %d unit(s) of '%s': %d already in cart, only %d in stock",
                    quantity, product.getName(), currentQuantity, stock == null ? 0 : stock));
        }

        final CartItem cartItem = existing.orElseGet(() -> CartItem.builder()
                .product(product)
                .build());
        cartItem.setQuantity(newQuantity);

        cartItemRepository.save(cartItem);
        log.info("Added {} unit(s) of '{}' (productId={}) to cart; new quantity={}/{}",
                quantity, product.getName(), productId, newQuantity, stock);
    }

    @Transactional
    public void updateQuantity(Long cartItemId, int quantity) {
        final CartItem cartItem = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new EntityNotFoundException("Cart item not found with id: " + cartItemId));

        if (quantity <= 0) {
            cartItemRepository.delete(cartItem);
            log.info("Removed cartItemId={} ('{}') because requested quantity={}",
                    cartItemId, cartItem.getProduct().getName(), quantity);
            return;
        }

        final Product product = cartItem.getProduct();
        final Integer stock = product.getStockQuantity();
        if (stock == null || quantity > stock) {
            log.warn("Rejected updateQuantity for cartItemId={} ('{}'): requested={}, stock={}",
                    cartItemId, product.getName(), quantity, stock);
            throw new IllegalArgumentException(String.format(
                    "Cannot set quantity to %d for '%s': only %d in stock",
                    quantity, product.getName(), stock == null ? 0 : stock));
        }

        cartItem.setQuantity(quantity);
        cartItemRepository.save(cartItem);
        log.info("Updated cartItemId={} ('{}') quantity to {}/{}",
                cartItemId, product.getName(), quantity, stock);
    }

    @Transactional
    public void removeItem(Long cartItemId) {
        if (!cartItemRepository.existsById(cartItemId)) {
            throw new EntityNotFoundException("Cart item not found with id: " + cartItemId);
        }
        cartItemRepository.deleteById(cartItemId);
        log.info("Removed cartItemId={} from cart", cartItemId);
    }

    @Transactional
    public void clearCart() {
        cartItemRepository.deleteAll();
        log.info("Cleared all items from cart");
    }
}
