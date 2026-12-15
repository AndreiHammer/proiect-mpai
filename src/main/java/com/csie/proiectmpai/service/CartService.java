package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
            return buildEmptyCartSummary();
        }

        final List<CartItemDto> items = cartItems.stream()
                .map(mpaiShopMapper::toCartItemDto)
                .toList();

        final List<PricingLineItem> pricingItems = cartItems.stream()
                .map(mpaiShopMapper::toPricingLineItem)
                .toList();

        final int totalQuantity = calculateTotalQuantity(cartItems);
        final Money subtotal = calculateSubtotal(pricingItems);
        final PricingContext context = buildPricingContext(pricingItems, subtotal);

        final PricingBreakdown breakdown = promotionService.calculatePricing(context);
        log.info("Cart summary built: {} line item(s), totalQty={}, subtotal={}, totalDiscount={}, finalTotal={}",
                items.size(), totalQuantity, breakdown.getSubtotal(),
                breakdown.getTotalDiscount(), breakdown.getFinalTotal());

        return CartSummaryDto.builder()
                .items(items)
                .totalQuantity(totalQuantity)
                .subtotal(mpaiShopMapper.toMoneyDto(breakdown.getSubtotal()))
                .appliedDiscounts(breakdown.getAppliedDiscounts())
                .totalDiscount(mpaiShopMapper.toMoneyDto(breakdown.getTotalDiscount()))
                .finalTotal(mpaiShopMapper.toMoneyDto(breakdown.getFinalTotal()))
                .build();
    }

    private CartSummaryDto buildEmptyCartSummary() {
        final MoneyDto zero = mpaiShopMapper.toMoneyDto(Money.zeroRon());
        return CartSummaryDto.builder()
                .totalQuantity(0)
                .subtotal(zero)
                .totalDiscount(zero)
                .finalTotal(zero)
                .build();
    }

    private int calculateTotalQuantity(List<CartItem> cartItems) {
        return cartItems.stream()
                .map(CartItem::getQuantity)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
    }

    private Money calculateSubtotal(List<PricingLineItem> pricingItems) {
        return pricingItems.stream()
                .map(PricingLineItem::getLineTotal)
                .filter(Objects::nonNull)
                .reduce(Money::add)
                .orElseGet(Money::zeroRon);
    }

    private PricingContext buildPricingContext(List<PricingLineItem> pricingItems, Money subtotal) {
        return PricingContext.builder()
                .items(pricingItems)
                .subtotal(subtotal)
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

        validateStockForAdd(productId, product, quantity, currentQuantity, newQuantity);

        final CartItem cartItem = existing.orElseGet(() -> CartItem.builder()
                .product(product)
                .build());
        cartItem.setQuantity(newQuantity);

        cartItemRepository.save(cartItem);
        log.info("Added {} unit(s) of '{}' (productId={}) to cart; new quantity={}/{}",
                quantity, product.getName(), productId, newQuantity, product.getStockQuantity());
    }

    @Transactional
    public void updateQuantity(Long cartItemId, int quantity) {
        final CartItem cartItem = cartItemRepository.findWithProductById(cartItemId)
                .orElseThrow(() -> new EntityNotFoundException("Cart item not found with id: " + cartItemId));

        if (quantity <= 0) {
            cartItemRepository.delete(cartItem);
            log.info("Removed cartItemId={} ('{}') because requested quantity={}",
                    cartItemId, cartItem.getProduct().getName(), quantity);
            return;
        }

        final Product product = cartItem.getProduct();
        validateStockForUpdate(cartItemId, product, quantity);

        cartItem.setQuantity(quantity);
        cartItemRepository.save(cartItem);
        log.info("Updated cartItemId={} ('{}') quantity to {}/{}",
                cartItemId, product.getName(), quantity, product.getStockQuantity());
    }

    private boolean exceedsStock(Product product, int requiredQuantity) {
        final Integer stock = product.getStockQuantity();
        return stock == null || requiredQuantity > stock;
    }

    private int availableStock(Product product) {
        return product.getStockQuantity() == null ? 0 : product.getStockQuantity();
    }

    private void validateStockForAdd(
            Long productId,
            Product product,
            int requestedQuantity,
            int currentQuantity,
            int newQuantity) {
        if (exceedsStock(product, newQuantity)) {
            log.warn("Rejected addToCart for productId={} ('{}'): requested={}, inCart={}, stock={}",
                    productId, product.getName(), requestedQuantity, currentQuantity, product.getStockQuantity());
            throw new IllegalArgumentException(String.format(
                    "Cannot add %d unit(s) of '%s': %d already in cart, only %d in stock",
                    requestedQuantity, product.getName(), currentQuantity, availableStock(product)));
        }
    }

    private void validateStockForUpdate(Long cartItemId, Product product, int requestedQuantity) {
        if (exceedsStock(product, requestedQuantity)) {
            log.warn("Rejected updateQuantity for cartItemId={} ('{}'): requested={}, stock={}",
                    cartItemId, product.getName(), requestedQuantity, product.getStockQuantity());
            throw new IllegalArgumentException(String.format(
                    "Cannot set quantity to %d for '%s': only %d in stock",
                    requestedQuantity, product.getName(), availableStock(product)));
        }
    }

    @Transactional
    public void removeItem(Long cartItemId) {
        final int deleted = cartItemRepository.deleteByIdReturningCount(cartItemId);
        if (deleted == 0) {
            throw new EntityNotFoundException("Cart item not found with id: " + cartItemId);
        }
        log.info("Removed cartItemId={} from cart", cartItemId);
    }

    @Transactional
    public void clearCart() {
        cartItemRepository.deleteAllInBatch();
        log.info("Cleared all items from cart");
    }
}
