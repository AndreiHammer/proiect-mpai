package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.CatalogPageDto;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.ProductService;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class CatalogController {

    private final ProductService productService;
    private final PromotionService promotionService;
    private final CartService cartService;

    @GetMapping("/")
    public String home() {
        return "redirect:/catalog";
    }

    @GetMapping("/catalog")
    public ModelAndView showCatalog(@ModelAttribute(Constants.MODEL_FILTER) CatalogFilterForm filter) {
        final boolean filtered = filter != null && filter.hasActiveFilter();
        final List<ProductDto> products = filtered
                ? productService.getFilteredProductCatalog(filter)
                : productService.getAllProducts();

        final CatalogPageDto page = CatalogPageDto.builder()
                .products(products)
                .categories(ProductCategory.values())
                .hasActiveFilter(filtered)
                .activePromotions(promotionService.getActivePromotions())
                .build();

        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_CATALOG, Constants.MODEL_PAGE, page);
        modelAndView.addObject(Constants.MODEL_CART_COUNT, cartService.getCartItemCount());
        return modelAndView;
    }
}
