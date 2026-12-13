package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MoneyDto {
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal amount;

    private CurrencyCode currency;
}
