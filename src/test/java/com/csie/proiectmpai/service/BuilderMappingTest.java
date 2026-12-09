package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.CartItemDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderItemDto;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.dto.ProductForm;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.dto.PromotionForm;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BuilderMappingTest {

    private final MpaiShopMapper mapper = new MpaiShopMapper();

    @Test
    void productBuilderAndHasStockWorkAsExpected() {
        Product inStock = Product.builder()
                .id(10L)
                .sku("ACC-001")
                .name("Laptop Backpack")
                .description("Waterproof 16 inch")
                .category(ProductCategory.ACCESSORIES)
                .price(new BigDecimal("160.00"))
                .stockQuantity(9)
                .build();

        assertThat(inStock.hasStock()).isTrue();

        Product zeroStock = Product.builder().stockQuantity(0).build();
        assertThat(zeroStock.hasStock()).isFalse();

        Product nullStock = Product.builder().stockQuantity(null).build();
        assertThat(nullStock.hasStock()).isFalse();
    }

    @Test
    void mapperMapsAllProductFieldsToDto() {
        Product product = Product.builder()
                .id(5L)
                .sku("BOOK-001")
                .name("Clean Code")
                .description("Software craftsmanship")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();

        ProductDto dto = mapper.toProductDto(product);

        assertThat(dto.getId()).isEqualTo(5L);
        assertThat(dto.getSku()).isEqualTo("BOOK-001");
        assertThat(dto.getName()).isEqualTo("Clean Code");
        assertThat(dto.getDescription()).isEqualTo("Software craftsmanship");
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.BOOKS);
        assertThat(dto.getPrice()).isEqualByComparingTo("100.00");
        assertThat(dto.getStockQuantity()).isEqualTo(15);
    }

    @Test
    void mapperHandlesNullIdAndNullDescription() {
        Product product = Product.builder()
                .sku("HOME-001")
                .name("Desk Lamp")
                .category(ProductCategory.HOME)
                .price(new BigDecimal("140.00"))
                .stockQuantity(4)
                .build();

        ProductDto dto = mapper.toProductDto(product);

        assertThat(dto.getId()).isNull();
        assertThat(dto.getDescription()).isNull();
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.HOME);
    }

    @Test
    void mapperMapsCartItemToCartItemDtoAndPricingLineItemWithLineTotal() {
        Product book = Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();

        CartItem cartItem = CartItem.builder()
                .id(7L)
                .product(book)
                .quantity(3)
                .build();

        CartItemDto itemDto = mapper.toCartItemDto(cartItem);
        assertThat(itemDto.getId()).isEqualTo(7L);
        assertThat(itemDto.getProductId()).isEqualTo(1L);
        assertThat(itemDto.getProductSku()).isEqualTo("BOOK-001");
        assertThat(itemDto.getProductName()).isEqualTo("Clean Code");
        assertThat(itemDto.getProductCategory()).isEqualTo(ProductCategory.BOOKS);
        assertThat(itemDto.getUnitPrice()).isEqualByComparingTo("100.00");
        assertThat(itemDto.getQuantity()).isEqualTo(3);
        assertThat(itemDto.getAvailableStock()).isEqualTo(15);
        assertThat(itemDto.getLineTotal()).isEqualByComparingTo("300.00");

        PricingLineItem lineItem = mapper.toPricingLineItem(cartItem);
        assertThat(lineItem.getProductId()).isEqualTo(1L);
        assertThat(lineItem.getProductName()).isEqualTo("Clean Code");
        assertThat(lineItem.getCategory()).isEqualTo(ProductCategory.BOOKS);
        assertThat(lineItem.getUnitPrice()).isEqualByComparingTo("100.00");
        assertThat(lineItem.getQuantity()).isEqualTo(3);
        assertThat(lineItem.getLineTotal()).isEqualByComparingTo("300.00");
    }

    @Test
    void mapperReturnsZeroLineTotalWhenPriceOrQuantityIsNull() {
        Product noPrice = Product.builder()
                .id(2L)
                .sku("SKU-2")
                .name("No Price")
                .category(ProductCategory.HOME)
                .price(null)
                .stockQuantity(1)
                .build();

        CartItem item = CartItem.builder()
                .id(8L)
                .product(noPrice)
                .quantity(null)
                .build();

        CartItemDto dto = mapper.toCartItemDto(item);
        assertThat(dto.getLineTotal()).isEqualByComparingTo("0.00");
    }

    @Test
    void mapperMapsPromotionToDto() {
        Promotion promo = Promotion.builder()
                .id(3L)
                .name("50 RON Off")
                .description("Cart >= 300")
                .type(PromotionType.THRESHOLD)
                .targetCategory(null)
                .discountValue(new BigDecimal("50.00"))
                .minOrderAmount(new BigDecimal("300.00"))
                .priority(3)
                .bundlePromotion(true)
                .active(true)
                .build();

        PromotionDto dto = mapper.toPromotionDto(promo);
        assertThat(dto.getId()).isEqualTo(3L);
        assertThat(dto.getName()).isEqualTo("50 RON Off");
        assertThat(dto.getType()).isEqualTo(PromotionType.THRESHOLD);
        assertThat(dto.getTargetCategory()).isNull();
        assertThat(dto.getDiscountValue()).isEqualByComparingTo("50.00");
        assertThat(dto.getMinOrderAmount()).isEqualByComparingTo("300.00");
        assertThat(dto.getPriority()).isEqualTo(3);
        assertThat(dto.isBundlePromotion()).isTrue();
        assertThat(dto.isActive()).isTrue();
    }

    @Test
    void mapperMapsOrderOrderItemAndAuditEventToDtos() {
        Product book = Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();
        CartItem cartItem = CartItem.builder().product(book).quantity(2).build();

        OrderItem orderItem = mapper.toOrderItem(cartItem);
        assertThat(orderItem.getProductId()).isEqualTo(1L);
        assertThat(orderItem.getProductName()).isEqualTo("Clean Code");
        assertThat(orderItem.getUnitPrice()).isEqualByComparingTo("100.00");
        assertThat(orderItem.getQuantity()).isEqualTo(2);
        assertThat(orderItem.getLineTotal()).isEqualByComparingTo("200.00");

        CustomerOrder order = CustomerOrder.builder()
                .id(9L)
                .orderNumber("ORD-9")
                .customerName("Andrei")
                .customerEmail("andrei@example.com")
                .shippingAddress("Bucuresti")
                .status(OrderStatus.NEW)
                .subtotal(new BigDecimal("200.00"))
                .totalDiscount(new BigDecimal("20.00"))
                .finalTotal(new BigDecimal("180.00"))
                .appliedPromotionsSummary("Promo (-20.00 RON)")
                .build();
        order.addItem(orderItem);

        OrderDto orderDto = mapper.toOrderDto(order, List.of(OrderAction.PAY, OrderAction.CANCEL));
        assertThat(orderDto.getOrderNumber()).isEqualTo("ORD-9");
        assertThat(orderDto.getOrderStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(orderDto.getFinalTotal()).isEqualByComparingTo("180.00");
        assertThat(orderDto.getItems()).hasSize(1);
        assertThat(orderDto.getAllowedActions()).containsExactly(OrderAction.PAY, OrderAction.CANCEL);

        OrderItemDto itemDto = orderDto.getItems().getFirst();
        assertThat(itemDto.getProductName()).isEqualTo("Clean Code");

        AuditEvent auditEvent = AuditEvent.builder()
                .id(4L)
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber("ORD-9")
                .message("Order placed")
                .build();
        AuditEventDto auditDto = mapper.toAuditEventDto(auditEvent);
        assertThat(auditDto.getId()).isEqualTo(4L);
        assertThat(auditDto.getEventType()).isEqualTo(AuditEventType.ORDER_CREATED);
        assertThat(auditDto.getOrderNumber()).isEqualTo("ORD-9");
        assertThat(auditDto.getMessage()).isEqualTo("Order placed");
    }

    @Test
    void mapperMapsProductAndPromotionFormsBothWays() {
        ProductForm productForm = ProductForm.builder()
                .sku("  HOME-009 ")
                .name("  Desk Organizer ")
                .description(null)
                .category(ProductCategory.HOME)
                .price(new BigDecimal("49.9"))
                .stockQuantity(12)
                .build();

        Product product = mapper.toProduct(productForm);
        assertThat(product.getSku()).isEqualTo("HOME-009");
        assertThat(product.getName()).isEqualTo("Desk Organizer");
        assertThat(product.getPrice()).isEqualByComparingTo("49.90");

        ProductForm roundTripProduct = mapper.toProductForm(mapper.toProductDto(product));
        assertThat(roundTripProduct.getSku()).isEqualTo("HOME-009");
        assertThat(roundTripProduct.getCategory()).isEqualTo(ProductCategory.HOME);

        PromotionForm promoForm = PromotionForm.builder()
                .name("  2+1 Books  ")
                .type(PromotionType.BUY_TWO_GET_ONE)
                .targetCategory(ProductCategory.BOOKS)
                .discountValue(new BigDecimal("10.00"))
                .minOrderAmount(null)
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build();

        Promotion promo = mapper.toPromotion(promoForm);
        assertThat(promo.getName()).isEqualTo("2+1 Books");
        assertThat(promo.getDiscountValue()).isNull();
        assertThat(promo.getMinOrderAmount()).isNull();

        PromotionForm roundTripPromo = mapper.toPromotionForm(mapper.toPromotionDto(promo));
        assertThat(roundTripPromo.getName()).isEqualTo("2+1 Books");
        assertThat(roundTripPromo.getType()).isEqualTo(PromotionType.BUY_TWO_GET_ONE);
        assertThat(roundTripPromo.getPriority()).isEqualTo(1);
    }
}
