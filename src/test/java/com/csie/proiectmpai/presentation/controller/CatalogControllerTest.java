package com.csie.proiectmpai.presentation.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
                .andExpect(view().name("catalog"))
                .andExpect(model().attribute("hasActiveFilter", false))
                .andExpect(model().attribute("products", hasSize(10)))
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
                .andExpect(view().name("catalog"))
                .andExpect(model().attribute("hasActiveFilter", true))
                .andExpect(model().attribute("products", hasSize(1)))
                .andExpect(content().string(containsString("Clean Code")));
    }

    @Test
    void showCatalogWithUnmatchedKeywordShowsEmptyState() throws Exception {
        mockMvc.perform(get("/catalog")
                        .param("keyword", "no-such-product"))
                .andExpect(status().isOk())
                .andExpect(view().name("catalog"))
                .andExpect(model().attribute("hasActiveFilter", true))
                .andExpect(model().attribute("products", hasSize(0)))
                .andExpect(content().string(containsString("No products match your filters")));
    }
}
