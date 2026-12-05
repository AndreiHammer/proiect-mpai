package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.CatalogFilterForm;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class CatalogController {

    private final ProductService productService;

    @GetMapping("/")
    public String home() {
        return "redirect:/catalog";
    }

    @GetMapping("/catalog")
    public String showCatalog(@ModelAttribute("filter") CatalogFilterForm filter, Model model) {
        final boolean filtered = hasActiveFilter(filter);
        final List<ProductDto> products = filtered
                ? productService.getFilteredProductCatalog(filter)
                : productService.getAllProducts();

        model.addAttribute("products", products);
        model.addAttribute("categories", ProductCategory.values());
        model.addAttribute("hasActiveFilter", filtered);

        return "catalog";
    }

    private boolean hasActiveFilter(CatalogFilterForm filter) {
        if (filter == null) {
            return false;
        }
        return filter.getCategory() != null
                || filter.getMinPrice() != null
                || filter.getMaxPrice() != null
                || (filter.getKeyword() != null && !filter.getKeyword().isBlank())
                || filter.isInStock();
    }
}
