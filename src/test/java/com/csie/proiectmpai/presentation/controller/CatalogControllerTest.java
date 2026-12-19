package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catalogmvcdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class CatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void homeRedirectsToCatalog() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));
    }

    @Test
    void showCatalogWithoutFiltersReturnsAllSeededProducts() throws Exception {
        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CATALOG))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("hasActiveFilter", is(false))))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("products", hasSize(10))))
                .andExpect(content().string(containsString("Clean Code")));
    }

    @Test
    void showCatalogWithFiltersUsesFilteredCatalog() throws Exception {
        mockMvc.perform(get("/catalog")
                        .param("category", "BOOKS")
                        .param("minPrice", "95")
                        .param("maxPrice", "110")
                        .param("keyword", "clean")
                        .param("inStock", "true"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CATALOG))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("hasActiveFilter", is(true))))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("products", hasSize(1))))
                .andExpect(content().string(containsString("Clean Code")));
    }

    @Test
    void showCatalogWithUnmatchedKeywordShowsEmptyState() throws Exception {
        mockMvc.perform(get("/catalog")
                        .param("keyword", "no-such-product"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CATALOG))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("hasActiveFilter", is(true))))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("products", hasSize(0))))
                .andExpect(content().string(containsString("No products match your filters")));
    }

    @Test
    void restProductsReturnsPaginatedResponseAndClampsOversizedPageSize() throws Exception {
        mockMvc.perform(get("/api/mpai/shop/products")
                        .param("page", "0")
                        .param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(4))
                .andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        mockMvc.perform(get("/api/mpai/shop/products")
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.content", hasSize(10)));
    }

    @Test
    void restFilteredProductsReturnsPaginatedResponse() throws Exception {
        mockMvc.perform(get("/api/mpai/shop/products/filter")
                        .param("category", "BOOKS")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)));
    }

    @Test
    void restPromotionsReturnPaginatedResponses() throws Exception {
        mockMvc.perform(get("/api/mpai/shop/promotions")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5));

        mockMvc.perform(get("/api/mpai/shop/promotions/active")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(2)));
    }

    @Test
    void mvcCatalogPreservesFiltersInPaginationLinks() throws Exception {
        mockMvc.perform(get("/catalog")
                        .param("category", "BOOKS")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CATALOG))
                .andExpect(model().attribute(Constants.MODEL_PAGE, hasProperty("products", hasSize(1))))
                .andExpect(content().string(containsString("Page 1 of")))
                .andExpect(content().string(containsString("category=BOOKS")));
    }
}
