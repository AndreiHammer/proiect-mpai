package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.form.RegistrationForm;
import com.csie.proiectmpai.service.UserService;
import com.csie.proiectmpai.utils.Constants;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;

    @GetMapping("/login")
    public String showLogin(Authentication authentication) {
        if (isAuthenticated(authentication)) {
            return isAdmin(authentication) ? "redirect:/admin/products" : "redirect:/catalog";
        }
        return Constants.VIEW_LOGIN;
    }

    @GetMapping("/register")
    public ModelAndView showRegister(Authentication authentication) {
        if (isAuthenticated(authentication)) {
            return new ModelAndView(isAdmin(authentication) ? "redirect:/admin/products" : "redirect:/catalog");
        }
        return new ModelAndView(Constants.VIEW_REGISTER, Constants.MODEL_REGISTRATION_FORM, new RegistrationForm());
    }

    @PostMapping("/register")
    public ModelAndView register(
            @Valid @ModelAttribute(Constants.MODEL_REGISTRATION_FORM) RegistrationForm registrationForm,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return new ModelAndView(Constants.VIEW_REGISTER, Constants.MODEL_REGISTRATION_FORM, registrationForm);
        }

        try {
            userService.registerCustomer(registrationForm);
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                    "Account created successfully! Please sign in.");
            return new ModelAndView("redirect:/login");
        } catch (IllegalArgumentException ex) {
            final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_REGISTER);
            modelAndView.addObject(Constants.MODEL_REGISTRATION_FORM, registrationForm);
            modelAndView.addObject(Constants.FLASH_ERROR, ex.getMessage());
            return modelAndView;
        }
    }

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
