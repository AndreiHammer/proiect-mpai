package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.form.PromotionForm;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.service.promotion.factory.PromotionFactoryProvider;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionServiceAdminTest {

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private PromotionFactoryProvider promotionFactoryProvider;

    private PromotionService promotionService;

    @BeforeEach
    void setUp() {
        promotionService = new PromotionService(promotionRepository, promotionFactoryProvider, new MpaiShopMapper());
    }

    @Test
    void getPromotionByIdReturnsDtoOrThrowsEntityNotFoundException() {
        Promotion promo = Promotion.builder()
                .id(1L)
                .name("15% Electronics")
                .type(PromotionType.PERCENTAGE)
                .targetCategory(ProductCategory.ELECTRONICS)
                .discountPercentage(new BigDecimal("15.00"))
                .priority(2)
                .bundlePromotion(true)
                .active(true)
                .build();

        when(promotionRepository.findById(1L)).thenReturn(Optional.of(promo));
        when(promotionRepository.findById(99L)).thenReturn(Optional.empty());

        PromotionDto dto = promotionService.getPromotionById(1L);
        assertThat(dto.getName()).isEqualTo("15% Electronics");
        assertThat(dto.getDiscountPercentage()).isEqualByComparingTo("15.00");
        assertThat(dto.getDiscountAmount()).isNull();

        assertThatThrownBy(() -> promotionService.getPromotionById(99L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void createPromotionSavesAndNullsDiscountValueForBuyTwoGetOne() {
        PromotionForm form = PromotionForm.builder()
                .name("  2+1 Books  ")
                .description("  Buy 2 get 1 free  ")
                .type(PromotionType.BUY_TWO_GET_ONE)
                .targetCategory(ProductCategory.BOOKS)
                .discountPercentage(new BigDecimal("99.00"))
                .discountAmount(new BigDecimal("50.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build();

        when(promotionRepository.save(any(Promotion.class))).thenAnswer(inv -> {
            Promotion p = inv.getArgument(0);
            p.setId(5L);
            return p;
        });

        PromotionDto created = promotionService.createPromotion(form);

        assertThat(created.getId()).isEqualTo(5L);
        assertThat(created.getName()).isEqualTo("2+1 Books");
        assertThat(created.getDescription()).isEqualTo("Buy 2 get 1 free");
        assertThat(created.getDiscountPercentage()).isNull();
        assertThat(created.getDiscountAmount()).isNull();
    }

    @Test
    void updatePromotionUpdatesAllFieldsAndThrowsWhenMissing() {
        Promotion existing = Promotion.builder()
                .id(2L)
                .name("Old")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(true)
                .build();

        PromotionForm updateForm = PromotionForm.builder()
                .name("  50 RON Off >= 300  ")
                .description(null)
                .type(PromotionType.THRESHOLD)
                .targetCategory(null)
                .discountAmount(new BigDecimal("50"))
                .minOrderAmount(new BigDecimal("300.5"))
                .priority(3)
                .bundlePromotion(false)
                .active(false)
                .build();

        when(promotionRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(promotionRepository.save(any(Promotion.class))).thenAnswer(inv -> inv.getArgument(0));

        PromotionDto updated = promotionService.updatePromotion(2L, updateForm);

        assertThat(updated.getName()).isEqualTo("50 RON Off >= 300");
        assertThat(updated.getDescription()).isNull();
        assertThat(updated.getType()).isEqualTo(PromotionType.THRESHOLD);
        assertThat(updated.getDiscountPercentage()).isNull();
        assertThat(updated.getDiscountAmount().getAmount()).isEqualByComparingTo("50.00");
        assertThat(updated.getDiscountAmount().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(updated.getMinOrderAmount().getAmount()).isEqualByComparingTo("300.50");
        assertThat(updated.getMinOrderAmount().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(updated.getPriority()).isEqualTo(3);
        assertThat(updated.isBundlePromotion()).isFalse();
        assertThat(updated.isActive()).isFalse();

        when(promotionRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> promotionService.updatePromotion(404L, updateForm))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void toggleActiveFlipsFlagAndThrowsWhenMissing() {
        Promotion promo = Promotion.builder().id(3L).name("Promo").active(true).build();
        when(promotionRepository.findById(3L)).thenReturn(Optional.of(promo));
        when(promotionRepository.save(any(Promotion.class))).thenAnswer(inv -> inv.getArgument(0));

        PromotionDto toggled = promotionService.toggleActive(3L);
        assertThat(toggled.isActive()).isFalse();

        when(promotionRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> promotionService.toggleActive(404L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void deletePromotionDeletesExistingOrThrowsWhenMissing() {
        Promotion promo = Promotion.builder().id(4L).name("To Delete").build();
        when(promotionRepository.findById(4L)).thenReturn(Optional.of(promo));

        promotionService.deletePromotion(4L);
        verify(promotionRepository).delete(promo);

        when(promotionRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> promotionService.deletePromotion(404L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void paginatedQueriesNormalizePageableAndMapPromotionDtos() {
        Promotion active = Promotion.builder()
                .id(1L)
                .name("Active Promo")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .active(true)
                .build();
        Promotion inactive = Promotion.builder()
                .id(2L)
                .name("Inactive Promo")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("20.00"))
                .priority(2)
                .active(false)
                .build();

        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "id"));
        when(promotionRepository.findAllByOrderByPriorityAsc(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(active, inactive), inv.getArgument(0), 2));
        when(promotionRepository.findByActiveTrueOrderByPriorityAscIdAsc(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(active), inv.getArgument(0), 1));

        Page<PromotionDto> allPage = promotionService.getAllPromotions(oversizedAndSorted);
        Page<PromotionDto> activePage = promotionService.getActivePromotions(oversizedAndSorted);

        ArgumentCaptor<Pageable> allCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(promotionRepository).findAllByOrderByPriorityAsc(allCaptor.capture());
        assertThat(allCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(allCaptor.getValue().getSort().isUnsorted()).isTrue();
        assertThat(allPage.getContent()).extracting(PromotionDto::getName)
                .containsExactly("Active Promo", "Inactive Promo");

        ArgumentCaptor<Pageable> activeCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(promotionRepository).findByActiveTrueOrderByPriorityAscIdAsc(activeCaptor.capture());
        assertThat(activeCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(activeCaptor.getValue().getSort().isUnsorted()).isTrue();
        assertThat(activePage.getContent()).extracting(PromotionDto::getName)
                .containsExactly("Active Promo");
    }
}
