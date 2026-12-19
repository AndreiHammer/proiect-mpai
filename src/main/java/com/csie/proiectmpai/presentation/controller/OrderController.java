package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.service.OrderService;
import com.csie.proiectmpai.service.UserService;
import com.csie.proiectmpai.service.state.InvalidOrderStateTransitionException;
import com.csie.proiectmpai.utils.Constants;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    private final UserService userService;

    @GetMapping("/orders")
    public ModelAndView showOrders(@AuthenticationPrincipal CustomUserDetails currentUser,
                                   @RequestParam(required = false) Long userId,
                                   @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ORDERS);
        final PageResponseDto<OrderDto> ordersPage = PageResponseDto.from(
                orderService.getAllOrders(currentUser.getUserId(), currentUser.getRole(), userId, pageable));
        modelAndView.addObject(Constants.MODEL_ORDERS, ordersPage.getContent());
        modelAndView.addObject(Constants.MODEL_PAGINATION, ordersPage);
        if (currentUser.isAdmin()) {
            modelAndView.addObject(Constants.MODEL_CUSTOMERS, userService.getAllCustomers());
            modelAndView.addObject(Constants.MODEL_SELECTED_USER_ID, userId);
        }
        return modelAndView;
    }

    @GetMapping("/orders/{orderId}")
    public ModelAndView showOrderDetail(@AuthenticationPrincipal CustomUserDetails currentUser,
                                        @PathVariable Long orderId,
                                        RedirectAttributes redirectAttributes) {
        try {
            final OrderDto order = orderService.getOrderById(
                    orderId, currentUser.getUserId(), currentUser.getRole());
            final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ORDER_DETAIL);
            modelAndView.addObject(Constants.MODEL_ORDER, order);
            modelAndView.addObject(Constants.MODEL_AUDIT_EVENTS,
                    auditService.getCustomerEventsForOrder(
                            order.getOrderNumber(), PageRequest.of(0, PaginationUtils.MAX_PAGE_SIZE)).getContent());
            return modelAndView;
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return new ModelAndView("redirect:/orders");
        }
    }

    @PostMapping("/orders/{orderId}/action")
    public String applyAction(@AuthenticationPrincipal CustomUserDetails currentUser,
                              @PathVariable Long orderId,
                              @RequestParam OrderAction action,
                              RedirectAttributes redirectAttributes) {
        try {
            final OrderDto updated = orderService.applyAction(
                    orderId, action, currentUser.getUserId(), currentUser.getRole());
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