package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class CartService {
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PromotionService promotionService;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public CartSummaryDto getCartSummary(Long userId) {
        final List<CartItem> cartItems = cartItemRepository.findAllByUserIdOrderByIdAsc(userId);
        return buildCartSummaryFromItems(cartItems);
    }

    @Transactional(readOnly = true)
    public CartSummaryDto getCartSummary(Long userId, List<Promotion> preloadedActivePromotions) {
        final List<CartItem> cartItems = cartItemRepository.findAllByUserIdOrderByIdAsc(userId);
        return buildCartSummaryFromItems(cartItems, preloadedActivePromotions);
    }

    @Transactional(readOnly = true)
    public Page<UserCartDto> getAllCustomerCarts(Long filterUserId, Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<User> customerPage = loadCustomerPage(filterUserId, normalized);

        if (customerPage.isEmpty()) {
            return customerPage.map(customer -> toUserCartDto(customer, List.of(), List.of()));
        }

        final List<Long> customerIds = customerPage.getContent().stream()
                .map(User::getId)
                .toList();
        final List<CartItem> pageItems = cartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(customerIds);
        final List<Promotion> activePromotions = pageItems.isEmpty()
                ? List.of()
                : promotionService.getActivePromotionEntities();

        final Map<Long, List<CartItem>> itemsByUserId = pageItems.stream()
                .collect(Collectors.groupingBy(item -> item.getUser().getId()));

        return customerPage.map(customer -> toUserCartDto(
                customer,
                itemsByUserId.getOrDefault(customer.getId(), List.of()),
                activePromotions));
    }

    private Page<User> loadCustomerPage(Long filterUserId, Pageable normalized) {
        if (filterUserId == null) {
            return userRepository.findAllByRoleOrderByFullNameAsc(UserRole.CUSTOMER, normalized);
        }
        final Optional<User> customer = userRepository.findById(filterUserId)
                .filter(user -> user.getRole() == UserRole.CUSTOMER);
        if (customer.isEmpty()) {
            return Page.empty(normalized);
        }
        final List<User> content = normalized.getPageNumber() == 0
                ? List.of(customer.get())
                : List.of();
        return new PageImpl<>(content, normalized, 1);
    }

    private UserCartDto toUserCartDto(
            User customer,
            List<CartItem> customerItems,
            List<Promotion> activePromotions) {
        return UserCartDto.builder()
                .userId(customer.getId())
                .username(customer.getUsername())
                .fullName(customer.getFullName())
                .email(customer.getEmail())
                .cart(buildCartSummaryFromItems(customerItems, activePromotions))
                .build();
    }

    private CartSummaryDto buildCartSummaryFromItems(List<CartItem> cartItems) {
        return buildCartSummaryFromItems(cartItems, null);
    }

    private CartSummaryDto buildCartSummaryFromItems(
            List<CartItem> cartItems,
            List<Promotion> preloadedActivePromotions) {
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

        final PricingBreakdown breakdown = preloadedActivePromotions != null
                ? promotionService.calculatePricing(context, preloadedActivePromotions)
                : promotionService.calculatePricing(context);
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
    public int getCartItemCount(Long userId) {
        if (userId == null) {
            return 0;
        }
        return cartItemRepository.getTotalQuantityByUserId(userId);
    }

    @Transactional
    public void addToCart(Long userId, Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }

        final Product product = productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found with id: " + productId));

        final Optional<CartItem> existing = cartItemRepository.findByUserIdAndProductId(userId, productId);

        final int currentQuantity = existing.map(CartItem::getQuantity).orElse(0);
        final int newQuantity = currentQuantity + quantity;

        validateStockForAdd(productId, product, quantity, currentQuantity, newQuantity);

        final CartItem cartItem = existing.orElseGet(() -> CartItem.builder()
                .user(userRepository.getReferenceById(userId))
                .product(product)
                .build());
        cartItem.setQuantity(newQuantity);

        try {
            cartItemRepository.saveAndFlush(cartItem);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Cart item was added concurrently. Please refresh and try again.", ex);
        }
        log.info("Added {} unit(s) of '{}' (productId={}) to cart for userId={}; new quantity={}/{}",
                quantity, product.getName(), productId, userId, newQuantity, product.getStockQuantity());
    }

    @Transactional
    public void updateQuantity(Long userId, Long cartItemId, int quantity) {
        final CartItem cartItem = cartItemRepository.findWithProductByIdAndUserId(cartItemId, userId)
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
    public void removeItem(Long userId, Long cartItemId) {
        final int deleted = cartItemRepository.deleteByIdAndUserIdReturningCount(cartItemId, userId);
        if (deleted == 0) {
            throw new EntityNotFoundException("Cart item not found with id: " + cartItemId);
        }
        log.info("Removed cartItemId={} from cart", cartItemId);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteAllByUserId(userId);
        log.info("Cleared all items from cart for userId={}", userId);
    }
}
