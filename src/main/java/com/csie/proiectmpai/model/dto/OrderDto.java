package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDto {
    private Long id;
    private String orderNumber;
    private String customerName;
    private String customerEmail;
    private String shippingAddress;
    private OrderStatus orderStatus;
    private MoneyDto subtotal;
    private MoneyDto totalDiscount;
    private MoneyDto finalTotal;
    private String appliedPromotionsSummary;
    private LocalDateTime createdAt;

    @Builder.Default
    private List<OrderItemDto> items = new ArrayList<>();
    @Builder.Default
    private List<OrderAction> allowedActions = new ArrayList<>();
}
