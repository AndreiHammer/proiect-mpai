package com.csie.proiectmpai.presentation.advice;

import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.utils.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "com.csie.proiectmpai.presentation.controller")
@RequiredArgsConstructor
public class GlobalModelAttributes {

    private final CartService cartService;

    @ModelAttribute(Constants.MODEL_CART_COUNT)
    public int cartCount() {
        return cartService.getCartItemCount();
    }
}
