package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderEvent {
    private AuditEventType eventType;
    private String orderNumber;
    @Nullable
    private OrderStatus previousStatus;
    private OrderStatus newStatus;
    private String message;
    @Builder.Default
    private List<ProductDto> affectedProducts = new ArrayList<>();
}
