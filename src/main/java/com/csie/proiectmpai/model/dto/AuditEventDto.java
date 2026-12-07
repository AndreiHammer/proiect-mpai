package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.AuditEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEventDto {
    private Long id;
    private AuditEventType eventType;
    private String orderNumber;
    private String message;
    private LocalDateTime createdAt;
}
