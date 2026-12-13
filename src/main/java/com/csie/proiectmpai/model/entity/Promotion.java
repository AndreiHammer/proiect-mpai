package com.csie.proiectmpai.model.entity;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.valueobject.Money;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

@Entity
@Table(name = "promotions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
public class Promotion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private PromotionType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_category", length = 50)
    private ProductCategory targetCategory;

    @Column(name = "discount_percentage", precision = 5, scale = 2)
    private BigDecimal discountPercentage;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "discount_amount", precision = 12, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "discount_currency", length = 3))
    })
    private Money discountAmount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "min_order_amount", precision = 12, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "min_order_currency", length = 3))
    })
    private Money minOrderAmount;

    @Column(name = "priority", nullable = false)
    private Integer priority;

    @Builder.Default
    @Column(name = "is_bundle_promotion", nullable = false)
    private boolean bundlePromotion = true;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;
}
