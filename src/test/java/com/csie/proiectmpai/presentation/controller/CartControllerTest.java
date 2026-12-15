package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cartmvcdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    private Product cleanCode;
    private Product headphones;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        cleanCode = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        headphones = productRepository.findBySkuIgnoreCase("ELEC-001").orElseThrow();
    }

    @Test
    void showCartWhenEmptyRendersEmptyState() throws Exception {
        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CART))
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(0)))
                .andExpect(content().string(containsString("Your cart is empty")));
    }

    @Test
    void addToCartAndViewCartShowsStackedPromotionsBreakdown() throws Exception {
        mockMvc.perform(post("/cart/add")
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "3")
                        .param("redirectTo", "/catalog"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .param("productId", headphones.getId().toString())
                        .param("quantity", "1")
                        .param("redirectTo", "/cart"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CART))
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(4)))
                .andExpect(content().string(containsString("500.00 RON")))
                .andExpect(content().string(containsString("-180.00 RON")))
                .andExpect(content().string(containsString("320.00 RON")))
                .andExpect(content().string(containsString("2+1 Gratis la Cărți")))
                .andExpect(content().string(containsString("Reducere 15% Electronice")))
                .andExpect(content().string(containsString("50 RON reducere la coș")))
                .andExpect(content().string(containsString("Pay later")))
                .andExpect(content().string(containsString("Pay now")));
    }

    @Test
    void updateRemoveClearAndStockErrorFlowWorkInMvc() throws Exception {
        mockMvc.perform(post("/cart/add")
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "2"))
                .andExpect(status().is3xxRedirection());

        Long cartItemId = cartItemRepository.findByProductId(cleanCode.getId()).orElseThrow().getId();

        mockMvc.perform(post("/cart/update")
                        .param("cartItemId", cartItemId.toString())
                        .param("quantity", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        mockMvc.perform(post("/cart/remove")
                        .param("cartItemId", cartItemId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .param("productId", headphones.getId().toString())
                        .param("quantity", "1"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/cart/clear"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));
    }

    @Test
    void cartRestControllerEndpointsReturnJsonAndStackedDiscounts() throws Exception {
        mockMvc.perform(post("/api/mpai/shop/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + cleanCode.getId() + ",\"quantity\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(3))
                .andExpect(jsonPath("$.subtotal.amount").value("300.00"))
                .andExpect(jsonPath("$.subtotal.currency").value("RON"))
                .andExpect(jsonPath("$.totalDiscount.amount").value("100.00"))
                .andExpect(jsonPath("$.totalDiscount.currency").value("RON"))
                .andExpect(jsonPath("$.finalTotal.amount").value("200.00"))
                .andExpect(jsonPath("$.finalTotal.currency").value("RON"))
                .andExpect(jsonPath("$.appliedDiscounts", hasSize(1)))
                .andExpect(jsonPath("$.appliedDiscounts[0].discountAmount.amount").value("100.00"))
                .andExpect(jsonPath("$.appliedDiscounts[0].discountAmount.currency").value("RON"));

        mockMvc.perform(get("/api/mpai/shop/cart/count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartItemCount").value(3));

        Long cartItemId = cartItemRepository.findByProductId(cleanCode.getId()).orElseThrow().getId();

        mockMvc.perform(put("/api/mpai/shop/cart/items/" + cartItemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(1))
                .andExpect(jsonPath("$.finalTotal.amount").value("100.00"))
                .andExpect(jsonPath("$.finalTotal.currency").value("RON"));

        mockMvc.perform(get("/api/mpai/shop/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        mockMvc.perform(delete("/api/mpai/shop/cart/items/" + cartItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(delete("/api/mpai/shop/cart"))
                .andExpect(status().isNoContent());
    }
}
