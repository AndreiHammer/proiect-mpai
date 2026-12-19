package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.service.observer.OrderEventPublisher;
import com.csie.proiectmpai.service.state.OrderStateResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.csie.proiectmpai.utils.ShopUtils.trimOrNull;

@Service
@Slf4j
@RequiredArgsConstructor
public class CheckoutFacade {
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PromotionService promotionService;
    private final CustomerOrderRepository customerOrderRepository;
    private final OrderStateResolver orderStateResolver;
    private final OrderEventPublisher orderEventPublisher;
    private final MpaiShopMapper mpaiShopMapper;
    private final Clock clock;

    @Transactional
    public OrderDto placeOrder(Long userId, CheckoutForm checkoutForm) {
        validateCheckoutForm(checkoutForm);

        final List<CartItem> cartItems = loadAndValidateCartItems(userId);
        final PricingBreakdown pricingBreakdown = calculatePricing(cartItems);
        final List<ProductDto> affectedProducts = decrementStockAndCollectAffectedProducts(cartItems);
        final CustomerOrder savedOrder = createAndSaveOrder(userId, checkoutForm, cartItems, pricingBreakdown);

        cartItemRepository.deleteAllByUserId(userId);
        publishOrderCreatedEvent(savedOrder, affectedProducts);

        if (checkoutForm.isPayNow()) {
            markOrderPaidAtCheckout(savedOrder);
        }

        log.info("Order {} placed for '{}' with {} item(s), total={}",
                savedOrder.getOrderNumber(),
                savedOrder.getCustomerName(),
                cartItems.size(),
                savedOrder.getFinalTotal());

        final List<OrderAction> allowedActions = orderStateResolver.getAllowedActions(savedOrder.getStatus()).stream()
                .filter(action -> action.isAllowedFor(UserRole.CUSTOMER))
                .toList();
        return mpaiShopMapper.toOrderDto(savedOrder, allowedActions);
    }

    private void validateCheckoutForm(CheckoutForm checkoutForm) {
        if (checkoutForm == null) {
            throw new IllegalArgumentException("Checkout form must not be null");
        }
    }

    private List<CartItem> loadAndValidateCartItems(Long userId) {
        final List<CartItem> cartItems = cartItemRepository.findAllByUserIdOrderByIdAsc(userId);
        if (cartItems.isEmpty()) {
            throw new IllegalStateException("Cannot place an order with an empty cart");
        }

        for (CartItem cartItem : cartItems) {
            validateCartItem(cartItem);
        }
        return cartItems;
    }

    private void validateCartItem(CartItem cartItem) {
        if (cartItem.getQuantity() == null || cartItem.getQuantity() <= 0) {
            throw new IllegalStateException("Cart item quantity must be greater than 0");
        }

        final Product product = cartItem.getProduct();
        if (product == null) {
            throw new IllegalStateException("Cart item references a missing product");
        }

        final int availableStock = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
        if (availableStock < cartItem.getQuantity()) {
            log.warn("Checkout rejected for '{}' (productId={}): requested={}, available={}",
                    product.getName(), product.getId(), cartItem.getQuantity(), availableStock);
            throw new IllegalStateException(String.format(
                    "Insufficient stock for '%s': requested %d, available %d",
                    product.getName(), cartItem.getQuantity(), availableStock));
        }
    }

    private PricingBreakdown calculatePricing(List<CartItem> cartItems) {
        final List<PricingLineItem> pricingLineItems = cartItems.stream()
                .map(mpaiShopMapper::toPricingLineItem)
                .toList();

        final Money subtotal = pricingLineItems.stream()
                .map(PricingLineItem::getLineTotal)
                .filter(Objects::nonNull)
                .reduce(Money::add)
                .orElseGet(Money::zeroRon);

        final PricingContext pricingContext = PricingContext.builder()
                .items(pricingLineItems)
                .subtotal(subtotal)
                .build();

        return promotionService.calculatePricing(pricingContext);
    }

    private CustomerOrder createAndSaveOrder(
            Long userId,
            CheckoutForm checkoutForm,
            List<CartItem> cartItems,
            PricingBreakdown pricingBreakdown) {

        final CustomerOrder order = CustomerOrder.builder()
                .user(userRepository.getReferenceById(userId))
                .orderNumber(generateUniqueOrderNumber())
                .customerName(trimOrNull(checkoutForm.getCustomerName()))
                .customerEmail(trimOrNull(checkoutForm.getCustomerEmail()))
                .shippingAddress(trimOrNull(checkoutForm.getShippingAddress()))
                .status(OrderStatus.NEW)
                .subtotal(pricingBreakdown.getSubtotal())
                .totalDiscount(pricingBreakdown.getTotalDiscount())
                .finalTotal(pricingBreakdown.getFinalTotal())
                .appliedPromotionsSummary(formatAppliedPromotionsSummary(pricingBreakdown.getAppliedDiscounts()))
                .build();

        for (CartItem cartItem : cartItems) {
            order.addItem(mpaiShopMapper.toOrderItem(cartItem));
        }

        try {
            return customerOrderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Order number conflict while placing order. Please try again.", ex);
        }
    }

    private List<ProductDto> decrementStockAndCollectAffectedProducts(List<CartItem> cartItems) {
        final List<CartItem> sortedCartItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        final List<Long> productIds = new ArrayList<>(sortedCartItems.size());
        for (CartItem cartItem : sortedCartItems) {
            final Product product = cartItem.getProduct();
            final int updatedRows = productRepository.decrementStockIfAvailable(
                    product.getId(), cartItem.getQuantity());
            if (updatedRows == 0) {
                log.warn("Concurrent stock exhaustion for '{}' (productId={}): requested={}",
                        product.getName(), product.getId(), cartItem.getQuantity());
                throw new IllegalStateException(String.format(
                        "Insufficient stock for '%s': requested %d",
                        product.getName(), cartItem.getQuantity()));
            }
            productIds.add(product.getId());
        }

        return productRepository.findAllById(productIds).stream()
                .map(mpaiShopMapper::toProductDto)
                .toList();
    }

    private void publishOrderCreatedEvent(CustomerOrder savedOrder, List<ProductDto> affectedProducts) {
        orderEventPublisher.publish(OrderEvent.builder()
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber(savedOrder.getOrderNumber())
                .previousStatus(null)
                .newStatus(savedOrder.getStatus())
                .message(String.format("Order %s placed by %s (total: %s)",
                        savedOrder.getOrderNumber(), savedOrder.getCustomerName(), savedOrder.getFinalTotal()))
                .affectedProducts(affectedProducts)
                .build());
    }

    private void markOrderPaidAtCheckout(CustomerOrder savedOrder) {
        final OrderStatus previousStatus = savedOrder.getStatus();
        final OrderStatus newStatus = orderStateResolver.transition(previousStatus, OrderAction.PAY);
        savedOrder.setStatus(newStatus);
        customerOrderRepository.save(savedOrder);

        orderEventPublisher.publish(OrderEvent.builder()
                .eventType(AuditEventType.ORDER_STATUS_CHANGED)
                .orderNumber(savedOrder.getOrderNumber())
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .message(String.format("Order %s paid immediately at checkout (%s -> %s)",
                        savedOrder.getOrderNumber(), previousStatus, newStatus))
                .build());
    }

    private String generateUniqueOrderNumber() {
        final String datePart = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        String candidate;
        do {
            final String randomSuffix = UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 12)
                    .toUpperCase(Locale.ROOT);
            candidate = "ORD-" + datePart + "-" + randomSuffix;
        } while (customerOrderRepository.existsByOrderNumber(candidate));
        return candidate;
    }

    private String formatAppliedPromotionsSummary(List<AppliedDiscountDto> appliedDiscounts) {
        if (appliedDiscounts == null || appliedDiscounts.isEmpty()) {
            return null;
        }
        final String summary = appliedDiscounts.stream()
                .map(discount -> String.format("%s (-%s %s)",
                        discount.getPromotionName(),
                        discount.getDiscountAmount().getAmount().toPlainString(),
                        discount.getDiscountAmount().getCurrency()))
                .collect(Collectors.joining("; "));
        return summary.length() > 1000 ? summary.substring(0, 1000) : summary;
    }

}
