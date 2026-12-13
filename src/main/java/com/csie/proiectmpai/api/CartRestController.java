package com.csie.proiectmpai.api;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.CheckoutFacade;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class CartRestController {
    private final CartService cartService;
    private final CheckoutFacade checkoutFacade;

    @GetMapping("/cart")
    public ResponseEntity<CartSummaryDto> getCart() {
        return ResponseEntity.ok(cartService.getCartSummary());
    }

    @GetMapping("/cart/count")
    public ResponseEntity<Map<String, Integer>> getCartItemCount() {
        return ResponseEntity.ok(Map.of("cartItemCount", cartService.getCartItemCount()));
    }

    @PostMapping("/cart/items")
    public ResponseEntity<CartSummaryDto> addToCart(@Valid @RequestBody AddToCartRequestDto request) {
        final int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        cartService.addToCart(request.getProductId(), quantity);
        return ResponseEntity.ok(cartService.getCartSummary());
    }

    @PutMapping("/cart/items/{cartItemId}")
    public ResponseEntity<CartSummaryDto> updateQuantity(@PathVariable Long cartItemId,
                                                         @Valid @RequestBody UpdateCartItemRequestDto request) {
        cartService.updateQuantity(cartItemId, request.getQuantity());
        return ResponseEntity.ok(cartService.getCartSummary());
    }

    @PostMapping("/cart/checkout")
    public ResponseEntity<OrderDto> checkout(@Valid @RequestBody CheckoutForm checkFromRequest) {
        final OrderDto createdOrder = checkoutFacade.placeOrder(checkFromRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }

    @DeleteMapping("/cart/items/{cartItemId}")
    public ResponseEntity<CartSummaryDto> removeItem(@PathVariable Long cartItemId) {
        cartService.removeItem(cartItemId);
        return ResponseEntity.ok(cartService.getCartSummary());
    }

    @DeleteMapping("/cart")
    public ResponseEntity<Void> clearCart() {
        cartService.clearCart();
        return ResponseEntity.noContent().build();
    }
}
