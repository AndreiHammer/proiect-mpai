package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.AppliedDiscountDto;
import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.service.MpaiShopMapper;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.service.promotion.factory.BuyTwoGetOnePromotionFactory;
import com.csie.proiectmpai.service.promotion.factory.PercentagePromotionFactory;
import com.csie.proiectmpai.service.promotion.factory.PromotionFactoryProvider;
import com.csie.proiectmpai.service.promotion.factory.ThresholdPromotionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionDecoratorAndFactoryTest {

    @Mock
    private PromotionRepository promotionRepository;

    private PromotionFactoryProvider factoryProvider;
    private PromotionService promotionService;

    private Promotion booksTwoPlusOne;
    private Promotion electronics15Percent;
    private Promotion threshold50Off;
    private Promotion exclusive25Percent;

    @BeforeEach
    void setUp() {
        factoryProvider = new PromotionFactoryProvider(List.of(
                new PercentagePromotionFactory(),
                new BuyTwoGetOnePromotionFactory(),
                new ThresholdPromotionFactory()
        ));
        promotionService = new PromotionService(promotionRepository, factoryProvider, new MpaiShopMapper());

        booksTwoPlusOne = Promotion.builder()
                .id(1L)
                .name("2+1 Gratis la Cărți")
                .description("Buy 2 get 1 free on books")
                .type(PromotionType.BUY_TWO_GET_ONE)
                .targetCategory(ProductCategory.BOOKS)
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build();

        electronics15Percent = Promotion.builder()
                .id(2L)
                .name("Reducere 15% Electronice")
                .description("15% off electronics")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.ELECTRONICS)
                .discountPercentage(new BigDecimal("15.00"))
                .priority(2)
                .bundlePromotion(true)
                .active(true)
                .build();

        threshold50Off = Promotion.builder()
                .id(3L)
                .name("50 RON reducere la coș >= 300 RON")
                .description("50 RON off orders >= 300")
                .type(PromotionType.THRESHOLD)
                .discountAmount(Money.ofRon(new BigDecimal("50.00")))
                .minOrderAmount(Money.ofRon(new BigDecimal("300.00")))
                .priority(3)
                .bundlePromotion(true)
                .active(true)
                .build();

        exclusive25Percent = Promotion.builder()
                .id(5L)
                .name("Ofertă Exclusivă 25%")
                .description("25% off entire cart")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("25.00"))
                .minOrderAmount(Money.ofRon(new BigDecimal("400.00")))
                .priority(0)
                .bundlePromotion(false)
                .active(true)
                .build();
    }

    @Test
    void factoryProviderResolvesAllPromotionTypesAndRejectsUnsupported() {
        assertThat(factoryProvider.getFactory(PromotionType.PERCENTAGE)).isInstanceOf(PercentagePromotionFactory.class);
        assertThat(factoryProvider.getFactory(PromotionType.BUY_TWO_GET_ONE)).isInstanceOf(BuyTwoGetOnePromotionFactory.class);
        assertThat(factoryProvider.getFactory(PromotionType.THRESHOLD)).isInstanceOf(ThresholdPromotionFactory.class);

        CartPricing base = new BaseCartPricing();
        assertThat(factoryProvider.createDecorator(base, electronics15Percent))
                .isInstanceOf(PercentageDiscountDecorator.class);
        assertThat(factoryProvider.createDecorator(base, booksTwoPlusOne))
                .isInstanceOf(BuyTwoGetOneDecorator.class);
        assertThat(factoryProvider.createDecorator(base, threshold50Off))
                .isInstanceOf(ThresholdDiscountDecorator.class);

        assertThatThrownBy(() -> factoryProvider.getFactory(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void stackedDecoratorsMatchPlanNumericExample() {
        PricingContext context = PricingContext.builder()
                .items(List.of(
                        PricingLineItem.builder()
                                .productId(1L)
                                .productName("Clean Code")
                                .category(ProductCategory.BOOKS)
                                .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                                .quantity(3)
                                .lineTotal(Money.ofRon(new BigDecimal("300.00")))
                                .build(),
                        PricingLineItem.builder()
                                .productId(4L)
                                .productName("Căști Wireless ANC")
                                .category(ProductCategory.ELECTRONICS)
                                .unitPrice(Money.ofRon(new BigDecimal("200.00")))
                                .quantity(1)
                                .lineTotal(Money.ofRon(new BigDecimal("200.00")))
                                .build()
                ))
                .subtotal(Money.ofRon(new BigDecimal("500.00")))
                .build();

        CartPricing chain = new BaseCartPricing();
        chain = factoryProvider.createDecorator(chain, booksTwoPlusOne);
        chain = factoryProvider.createDecorator(chain, electronics15Percent);
        chain = factoryProvider.createDecorator(chain, threshold50Off);

        PricingBreakdown breakdown = chain.calculate(context);

        assertThat(breakdown.getSubtotal()).isEqualTo(Money.ofRon(new BigDecimal("500.00")));
        assertThat(breakdown.getAppliedDiscounts()).hasSize(3);
        assertThat(breakdown.getAppliedDiscounts())
                .extracting(d -> d.getDiscountAmount().getAmount())
                .containsExactly(
                        new BigDecimal("100.00"),
                        new BigDecimal("30.00"),
                        new BigDecimal("50.00")
                );
        assertThat(breakdown.getAppliedDiscounts())
                .extracting(d -> d.getDiscountAmount().getCurrency())
                .containsOnly(CurrencyCode.RON);
        assertThat(breakdown.getTotalDiscount()).isEqualTo(Money.ofRon(new BigDecimal("180.00")));
        assertThat(breakdown.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("320.00")));
    }

    @Test
    void buyTwoGetOneHandlesLessThanThreeAndSixUnits() {
        PricingContext twoBooks = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(2)
                        .lineTotal(Money.ofRon(new BigDecimal("200.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("200.00")))
                .build();

        PricingBreakdown noneApplied = new BuyTwoGetOneDecorator(new BaseCartPricing(), booksTwoPlusOne)
                .calculate(twoBooks);
        assertThat(noneApplied.getAppliedDiscounts()).isEmpty();
        assertThat(noneApplied.getTotalDiscount()).isEqualTo(Money.zeroRon());
        assertThat(noneApplied.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("200.00")));

        PricingContext sixBooks = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(6)
                        .lineTotal(Money.ofRon(new BigDecimal("600.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("600.00")))
                .build();

        PricingBreakdown twoFree = new BuyTwoGetOneDecorator(new BaseCartPricing(), booksTwoPlusOne)
                .calculate(sixBooks);
        assertThat(twoFree.getTotalDiscount()).isEqualTo(Money.ofRon(new BigDecimal("200.00")));
        assertThat(twoFree.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("400.00")));
    }

    @Test
    void thresholdDecoratorChecksRunningTotalAndClampsAtZero() {
        PricingContext belowThreshold = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(2)
                        .lineTotal(Money.ofRon(new BigDecimal("200.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("200.00")))
                .build();

        PricingBreakdown skipped = new ThresholdDiscountDecorator(new BaseCartPricing(), threshold50Off)
                .calculate(belowThreshold);
        assertThat(skipped.getAppliedDiscounts()).isEmpty();
        assertThat(skipped.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("200.00")));

        Promotion hugeDiscount = Promotion.builder()
                .id(99L)
                .name("Huge")
                .type(PromotionType.THRESHOLD)
                .discountAmount(Money.ofRon(new BigDecimal("500.00")))
                .minOrderAmount(Money.ofRon(new BigDecimal("100.00")))
                .priority(1)
                .build();

        PricingBreakdown clamped = new ThresholdDiscountDecorator(new BaseCartPricing(), hugeDiscount)
                .calculate(belowThreshold);
        assertThat(clamped.getTotalDiscount()).isEqualTo(Money.ofRon(new BigDecimal("200.00")));
        assertThat(clamped.getFinalTotal()).isEqualTo(Money.zeroRon());
    }

    @Test
    void promotionServiceAppliesExclusivePromotionAloneWhenFirst() {
        PricingContext context = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(5)
                        .lineTotal(Money.ofRon(new BigDecimal("500.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("500.00")))
                .build();

        when(promotionRepository.findAll(ArgumentMatchers.<Specification<Promotion>>any(), any(Sort.class)))
                .thenReturn(List.of(exclusive25Percent, booksTwoPlusOne, threshold50Off));

        PricingBreakdown breakdown = promotionService.calculatePricing(context);

        assertThat(breakdown.getAppliedDiscounts()).hasSize(1);
        assertThat(breakdown.getAppliedDiscounts().get(0).getPromotionName()).isEqualTo("Ofertă Exclusivă 25%");
        assertThat(breakdown.getTotalDiscount()).isEqualTo(Money.ofRon(new BigDecimal("125.00")));
        assertThat(breakdown.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("375.00")));
    }

    @Test
    void promotionServiceSkipsExclusivePromotionIfBundleAlreadyApplied() {
        Promotion laterExclusive = Promotion.builder()
                .id(6L)
                .name("Late Exclusive 25%")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("25.00"))
                .priority(5)
                .bundlePromotion(false)
                .active(true)
                .build();

        PricingContext context = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(3)
                        .lineTotal(Money.ofRon(new BigDecimal("300.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("300.00")))
                .build();

        when(promotionRepository.findAll(ArgumentMatchers.<Specification<Promotion>>any(), any(Sort.class)))
                .thenReturn(List.of(booksTwoPlusOne, laterExclusive));

        PricingBreakdown breakdown = promotionService.calculatePricing(context);

        assertThat(breakdown.getAppliedDiscounts()).hasSize(1);
        assertThat(breakdown.getAppliedDiscounts().get(0).getPromotionName()).isEqualTo("2+1 Gratis la Cărți");
        assertThat(breakdown.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("200.00")));
    }

    @Test
    void promotionServiceAppliesExclusiveWhenEarlierBundleProducedZeroDiscount() {
        Promotion laterExclusive = Promotion.builder()
                .id(6L)
                .name("Late Exclusive 25%")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("25.00"))
                .priority(2)
                .bundlePromotion(false)
                .active(true)
                .build();

        PricingContext oneBook = PricingContext.builder()
                .items(List.of(PricingLineItem.builder()
                        .productId(1L)
                        .category(ProductCategory.BOOKS)
                        .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                        .quantity(1)
                        .lineTotal(Money.ofRon(new BigDecimal("100.00")))
                        .build()))
                .subtotal(Money.ofRon(new BigDecimal("100.00")))
                .build();

        when(promotionRepository.findAll(ArgumentMatchers.<Specification<Promotion>>any(), any(Sort.class)))
                .thenReturn(List.of(booksTwoPlusOne, laterExclusive));

        PricingBreakdown breakdown = promotionService.calculatePricing(oneBook);

        assertThat(breakdown.getAppliedDiscounts()).hasSize(1);
        assertThat(breakdown.getAppliedDiscounts().get(0).getPromotionName()).isEqualTo("Late Exclusive 25%");
        assertThat(breakdown.getTotalDiscount()).isEqualTo(Money.ofRon(new BigDecimal("25.00")));
        assertThat(breakdown.getFinalTotal()).isEqualTo(Money.ofRon(new BigDecimal("75.00")));
    }

    @Test
    void promotionServiceReturnsZeroBreakdownForEmptyOrNullContextWithoutQueryingDb() {
        PricingBreakdown nullResult = promotionService.calculatePricing(null);
        PricingBreakdown emptyResult = promotionService.calculatePricing(PricingContext.builder().build());

        assertThat(nullResult.getFinalTotal()).isEqualTo(Money.zeroRon());
        assertThat(emptyResult.getFinalTotal()).isEqualTo(Money.zeroRon());
        verifyNoInteractions(promotionRepository);
    }
}
