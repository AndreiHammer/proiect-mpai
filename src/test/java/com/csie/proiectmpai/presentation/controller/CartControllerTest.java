package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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

    @Autowired
    private UserRepository userRepository;

    private Product cleanCode;
    private Product headphones;
    private CustomUserDetails andreiDetails;
    private CustomUserDetails mateiDetails;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        cleanCode = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        headphones = productRepository.findBySkuIgnoreCase("ELEC-001").orElseThrow();
        andreiDetails = CustomUserDetails.from(userRepository.findByUsername("andreiciocan").orElseThrow());
        mateiDetails = CustomUserDetails.from(userRepository.findByUsername("mateiciobanu").orElseThrow());
    }

    @Test
    void showCartWhenEmptyRendersEmptyState() throws Exception {
        mockMvc.perform(get("/cart").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CART))
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(0)))
                .andExpect(content().string(containsString("Your cart is empty")));
    }

    @Test
    void addToCartAndViewCartShowsStackedPromotionsBreakdown() throws Exception {
        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "3")
                        .param("redirectTo", "/catalog"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", headphones.getId().toString())
                        .param("quantity", "1")
                        .param("redirectTo", "/cart"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(get("/cart").with(user(andreiDetails)))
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
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "2"))
                .andExpect(status().is3xxRedirection());

        Long cartItemId = cartItemRepository.findByUserIdAndProductId(
                andreiDetails.getUserId(), cleanCode.getId()).orElseThrow().getId();

        mockMvc.perform(post("/cart/update")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("cartItemId", cartItemId.toString())
                        .param("quantity", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        mockMvc.perform(post("/cart/remove")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("cartItemId", cartItemId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", headphones.getId().toString())
                        .param("quantity", "1"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/cart/clear")
                        .with(user(andreiDetails))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));
    }

    @Test
    void cartRestControllerEndpointsReturnJsonAndStackedDiscounts() throws Exception {
        mockMvc.perform(post("/api/mpai/shop/cart/items")
                        .with(user(andreiDetails))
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

        mockMvc.perform(get("/api/mpai/shop/cart/count").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartItemCount").value(3));

        Long cartItemId = cartItemRepository.findByUserIdAndProductId(
                andreiDetails.getUserId(), cleanCode.getId()).orElseThrow().getId();

        mockMvc.perform(put("/api/mpai/shop/cart/items/" + cartItemId)
                        .with(user(andreiDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(1))
                .andExpect(jsonPath("$.finalTotal.amount").value("100.00"))
                .andExpect(jsonPath("$.finalTotal.currency").value("RON"));

        mockMvc.perform(get("/api/mpai/shop/cart").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));

        mockMvc.perform(delete("/api/mpai/shop/cart/items/" + cartItemId).with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(delete("/api/mpai/shop/cart").with(user(andreiDetails)))
                .andExpect(status().isNoContent());
    }

    @Test
    void multiUserCartsAreIsolatedBetweenCustomers() throws Exception {
        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", cleanCode.getId().toString())
                        .param("quantity", "2"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/cart/add")
                        .with(user(mateiDetails))
                        .with(csrf())
                        .param("productId", headphones.getId().toString())
                        .param("quantity", "1"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/cart").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(2)))
                .andExpect(content().string(containsString("Clean Code")))
                .andExpect(content().string(not(containsString("Căști Wireless ANC"))));

        mockMvc.perform(get("/cart").with(user(mateiDetails)))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(1)))
                .andExpect(content().string(containsString("Căști Wireless ANC")))
                .andExpect(content().string(not(containsString("Clean Code"))));

        Long andreiItemId = cartItemRepository.findByUserIdAndProductId(
                andreiDetails.getUserId(), cleanCode.getId()).orElseThrow().getId();

        mockMvc.perform(post("/cart/remove")
                        .with(user(mateiDetails))
                        .with(csrf())
                        .param("cartItemId", andreiItemId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        assertThat(cartItemRepository.getTotalQuantityByUserId(andreiDetails.getUserId())).isEqualTo(2);
    }
}
