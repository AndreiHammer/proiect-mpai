package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.CatalogPageDto;
import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.service.ProductService;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.Constants;
import com.csie.proiectmpai.utils.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequiredArgsConstructor
public class CatalogController {

    private final ProductService productService;
    private final PromotionService promotionService;

    @GetMapping("/")
    public String home() {
        return "redirect:/catalog";
    }

    @GetMapping("/catalog")
    public ModelAndView showCatalog(
            @ModelAttribute(Constants.MODEL_FILTER) CatalogFilterForm filter,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final boolean filtered = filter != null && filter.hasActiveFilter();
        final PageResponseDto<ProductDto> productPage = PageResponseDto.from(filtered
                ? productService.getFilteredProductCatalog(filter, pageable)
                : productService.getAllProducts(pageable));

        final CatalogPageDto page = CatalogPageDto.builder()
                .productPage(productPage)
                .categories(ProductCategory.values())
                .hasActiveFilter(filtered)
                .activePromotions(promotionService.getActivePromotions())
                .build();

        return new ModelAndView(Constants.VIEW_CATALOG, Constants.MODEL_PAGE, page);
    }
}
