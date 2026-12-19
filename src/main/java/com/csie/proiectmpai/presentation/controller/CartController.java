package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.CartSummaryDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.CheckoutFacade;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final PromotionService promotionService;
    private final CheckoutFacade checkoutFacade;

    @GetMapping("/cart")
    public ModelAndView showCart(@AuthenticationPrincipal CustomUserDetails currentUser) {
        final CheckoutForm defaultForm = CheckoutForm.builder()
                .customerName(currentUser.getFullName())
                .customerEmail(currentUser.getEmail())
                .build();
        return buildCartModelAndView(currentUser.getUserId(), defaultForm);
    }

    @PostMapping("/cart/checkout")
    public ModelAndView checkout(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @ModelAttribute(Constants.MODEL_CHECKOUT_FORM) CheckoutForm checkoutForm,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return buildCartModelAndView(currentUser.getUserId(), checkoutForm);
        }

        try {
            final OrderDto createdOrder = checkoutFacade.placeOrder(currentUser.getUserId(), checkoutForm);
            final String successMessage = checkoutForm.isPayNow()
                    ? "Order " + createdOrder.getOrderNumber() + " placed and paid successfully!"
                    : "Order " + createdOrder.getOrderNumber() + " placed successfully!";
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS, successMessage);
            return new ModelAndView("redirect:/orders/" + createdOrder.getId());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return new ModelAndView("redirect:/cart");
        }
    }

    private ModelAndView buildCartModelAndView(Long userId, CheckoutForm checkoutForm) {
        final List<Promotion> activePromotions = promotionService.getActivePromotionEntities();
        final CartSummaryDto cart = cartService.getCartSummary(userId, activePromotions);
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_CART);
        modelAndView.addObject(Constants.MODEL_CART, cart);
        modelAndView.addObject(Constants.MODEL_CART_COUNT, cart.getTotalQuantity());
        modelAndView.addObject(Constants.MODEL_ACTIVE_PROMOTIONS, promotionService.toPromotionDtos(activePromotions));
        modelAndView.addObject(Constants.MODEL_CHECKOUT_FORM, checkoutForm);
        return modelAndView;
    }

    @PostMapping("/cart/add")
    public String addToCart(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam Long productId,
            @RequestParam(defaultValue = "1") int quantity,
            @RequestParam(defaultValue = "/catalog") String redirectTo,
            RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.addToCart(currentUser.getUserId(), productId, quantity),
                "Product added to cart.", redirectAttributes);
        final String target = "/cart".equals(redirectTo) ? "/cart" : "/catalog";
        return "redirect:" + target;
    }

    @PostMapping("/cart/update")
    public String updateQuantity(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam Long cartItemId,
            @RequestParam int quantity,
            RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.updateQuantity(currentUser.getUserId(), cartItemId, quantity),
                "Cart updated.", redirectAttributes);
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    public String removeItem(@AuthenticationPrincipal CustomUserDetails currentUser,
                             @RequestParam Long cartItemId,
                             RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.removeItem(currentUser.getUserId(), cartItemId),
                "Item removed from cart.", redirectAttributes);
        return "redirect:/cart";
    }

    @PostMapping("/cart/clear")
    public String clearCart(@AuthenticationPrincipal CustomUserDetails currentUser,
                            RedirectAttributes redirectAttributes) {
        cartService.clearCart(currentUser.getUserId());
        redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS, "Cart cleared.");
        return "redirect:/cart";
    }

    private void executeCartAction(Runnable action, String successMessage, RedirectAttributes redirectAttributes) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS, successMessage);
        } catch (IllegalArgumentException | EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }
    }
}
