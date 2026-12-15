package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.CartSummaryDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.CheckoutFacade;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final PromotionService promotionService;
    private final CheckoutFacade checkoutFacade;

    @GetMapping("/cart")
    public ModelAndView showCart() {
        return buildCartModelAndView(new CheckoutForm());
    }

    @PostMapping("/cart/checkout")
    public ModelAndView checkout(@Valid @ModelAttribute(Constants.MODEL_CHECKOUT_FORM) CheckoutForm checkoutForm,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return buildCartModelAndView(checkoutForm);
        }

        try {
            final OrderDto createdOrder = checkoutFacade.placeOrder(checkoutForm);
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

    private ModelAndView buildCartModelAndView(CheckoutForm checkoutForm) {
        final CartSummaryDto cart = cartService.getCartSummary();
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_CART);
        modelAndView.addObject(Constants.MODEL_CART, cart);
        modelAndView.addObject(Constants.MODEL_CART_COUNT, cart.getTotalQuantity());
        modelAndView.addObject(Constants.MODEL_ACTIVE_PROMOTIONS, promotionService.getActivePromotions());
        modelAndView.addObject(Constants.MODEL_CHECKOUT_FORM, checkoutForm);
        return modelAndView;
    }

    @PostMapping("/cart/add")
    public String addToCart(@RequestParam Long productId,
                            @RequestParam(defaultValue = "1") int quantity,
                            @RequestParam(defaultValue = "/catalog") String redirectTo,
                            RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.addToCart(productId, quantity),
                "Product added to cart.", redirectAttributes);
        final String target = "/cart".equals(redirectTo) ? "/cart" : "/catalog";
        return "redirect:" + target;
    }

    @PostMapping("/cart/update")
    public String updateQuantity(@RequestParam Long cartItemId,
                                 @RequestParam int quantity,
                                 RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.updateQuantity(cartItemId, quantity),
                "Cart updated.", redirectAttributes);
        return "redirect:/cart";
    }

    @PostMapping("/cart/remove")
    public String removeItem(@RequestParam Long cartItemId,
                             RedirectAttributes redirectAttributes) {
        executeCartAction(() -> cartService.removeItem(cartItemId),
                "Item removed from cart.", redirectAttributes);
        return "redirect:/cart";
    }

    @PostMapping("/cart/clear")
    public String clearCart(RedirectAttributes redirectAttributes) {
        cartService.clearCart();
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
