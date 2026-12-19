package com.csie.proiectmpai.model.entity;

import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.valueobject.Money;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer_orders")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true, exclude = {"user", "items"})
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
public class CustomerOrder extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 50)
    private String orderNumber;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(name = "customer_email", nullable = false, length = 150)
    private String customerEmail;

    @Column(name = "shipping_address", nullable = false, length = 300)
    private String shippingAddress;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OrderStatus status = OrderStatus.NEW;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "subtotal_currency", nullable = false, length = 3))
    })
    private Money subtotal;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "total_discount", nullable = false, precision = 12, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "total_discount_currency", nullable = false, length = 3))
    })
    private Money totalDiscount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "final_total", nullable = false, precision = 12, scale = 2)),
            @AttributeOverride(name = "currencyCode", column = @Column(name = "final_total_currency", nullable = false, length = 3))
    })
    private Money finalTotal;

    @Column(name = "applied_promotions_summary", length = 1000)
    private String appliedPromotionsSummary;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Builder.Default
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }
}
