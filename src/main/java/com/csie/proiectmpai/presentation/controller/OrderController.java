package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.OrderService;
import com.csie.proiectmpai.service.state.InvalidOrderStateTransitionException;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final AuditService auditService;
    private final CartService cartService;

    @GetMapping("/orders")
    public ModelAndView showOrders() {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ORDERS);
        modelAndView.addObject(Constants.MODEL_ORDERS, orderService.getAllOrders());
        modelAndView.addObject(Constants.MODEL_CART_COUNT, cartService.getCartItemCount());
        return modelAndView;
    }

    @GetMapping("/orders/{orderId}")
    public ModelAndView showOrderDetail(@PathVariable Long orderId, RedirectAttributes redirectAttributes) {
        try {
            final OrderDto order = orderService.getOrderById(orderId);
            final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ORDER_DETAIL);
            modelAndView.addObject(Constants.MODEL_ORDER, order);
            modelAndView.addObject(Constants.MODEL_AUDIT_EVENTS,
                    auditService.getCustomerEventsForOrder(order.getOrderNumber()));
            modelAndView.addObject(Constants.MODEL_CART_COUNT, cartService.getCartItemCount());
            return modelAndView;
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return new ModelAndView("redirect:/orders");
        }
    }

    @PostMapping("/orders/{orderId}/action")
    public String applyAction(@PathVariable Long orderId,
                              @RequestParam OrderAction action,
                              RedirectAttributes redirectAttributes) {
        try {
            final OrderDto updated = orderService.applyAction(orderId, action);
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                    String.format("Order %s is now %s.",
                            updated.getOrderNumber(),
                            updated.getOrderStatus().getDisplayName()));
            return "redirect:/orders/" + orderId;
        } catch (InvalidOrderStateTransitionException | IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return "redirect:/orders/" + orderId;
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return "redirect:/orders";
        }
    }
}
