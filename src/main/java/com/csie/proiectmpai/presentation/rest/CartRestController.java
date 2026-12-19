package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.CheckoutFacade;
import com.csie.proiectmpai.service.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class CartRestController {
    private final CartService cartService;
    private final CheckoutFacade checkoutFacade;

    @GetMapping("/cart")
    public ResponseEntity<CartSummaryDto> getCart(
            @AuthenticationPrincipal CustomUserDetails currentUser
            ) {
        return ResponseEntity.ok(cartService.getCartSummary(currentUser.getUserId()));
    }

    @GetMapping("/cart/count")
    public ResponseEntity<Map<String, Integer>> getCartItemCount(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(Map.of("cartItemCount", cartService.getCartItemCount(currentUser.getUserId())));
    }

    @PostMapping("/cart/items")
    public ResponseEntity<CartSummaryDto> addToCart(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody AddToCartRequestDto request) {
        final int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        cartService.addToCart(currentUser.getUserId(), request.getProductId(), quantity);
        return ResponseEntity.ok(cartService.getCartSummary(currentUser.getUserId()));
    }

    @PutMapping("/cart/items/{cartItemId}")
    public ResponseEntity<CartSummaryDto> updateQuantity(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long cartItemId,
            @Valid @RequestBody UpdateCartItemRequestDto request) {
        cartService.updateQuantity(currentUser.getUserId(), cartItemId, request.getQuantity());
        return ResponseEntity.ok(cartService.getCartSummary(currentUser.getUserId()));
    }

    @PostMapping("/cart/checkout")
    public ResponseEntity<OrderDto> checkout(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CheckoutForm checkFromRequest) {
        final OrderDto createdOrder = checkoutFacade.placeOrder(currentUser.getUserId(), checkFromRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }

    @DeleteMapping("/cart/items/{cartItemId}")
    public ResponseEntity<CartSummaryDto> removeItem(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long cartItemId) {
        cartService.removeItem(currentUser.getUserId(), cartItemId);
        return ResponseEntity.ok(cartService.getCartSummary(currentUser.getUserId()));
    }

    @DeleteMapping("/cart")
    public ResponseEntity<Void> clearCart(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        cartService.clearCart(currentUser.getUserId());
        return ResponseEntity.noContent().build();
    }
}
