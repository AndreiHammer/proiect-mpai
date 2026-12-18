package com.csie.proiectmpai.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserCartDto {
    private Long userId;
    private String username;
    private String fullName;
    private String email;
    private CartSummaryDto cart;
}
