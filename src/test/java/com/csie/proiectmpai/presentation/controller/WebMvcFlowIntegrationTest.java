package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:webmvcflowdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class WebMvcFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private UserRepository userRepository;

    private CustomUserDetails adminDetails;
    private CustomUserDetails andreiDetails;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        adminDetails = CustomUserDetails.from(userRepository.findByUsername("admin").orElseThrow());
        andreiDetails = CustomUserDetails.from(userRepository.findByUsername("andreiciocan").orElseThrow());
    }

    @Test
    void adminProductsCrudAndValidationFlowWorks() throws Exception {
        mockMvc.perform(get("/admin").with(user(adminDetails)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        mockMvc.perform(get("/admin/products").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PRODUCTS))
                .andExpect(content().string(containsString("BOOK-001")));

        mockMvc.perform(post("/admin/products")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("sku", "")
                        .param("name", "")
                        .param("category", "BOOKS")
                        .param("price", "0.00")
                        .param("stockQuantity", "-1"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PRODUCTS))
                .andExpect(model().attributeHasFieldErrors(
                        Constants.MODEL_PRODUCT_FORM, "sku", "name", "price", "stockQuantity"));

        mockMvc.perform(post("/admin/products")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("sku", "BOOK-ADMIN-1")
                        .param("name", "Admin Test Book")
                        .param("description", "Created via Admin MVC")
                        .param("category", "BOOKS")
                        .param("price", "125.00")
                        .param("stockQuantity", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        Product created = productRepository.findBySkuIgnoreCase("BOOK-ADMIN-1").orElseThrow();

        mockMvc.perform(get("/admin/products/" + created.getId() + "/edit").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PRODUCTS))
                .andExpect(content().string(containsString("Update Product")));

        mockMvc.perform(post("/admin/products")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("id", created.getId().toString())
                        .param("sku", "BOOK-ADMIN-1")
                        .param("name", "Admin Test Book Updated")
                        .param("description", "Updated")
                        .param("category", "BOOKS")
                        .param("price", "130.00")
                        .param("stockQuantity", "6"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        assertThat(productRepository.findById(created.getId()).orElseThrow().getName())
                .isEqualTo("Admin Test Book Updated");

        mockMvc.perform(post("/admin/products/" + created.getId() + "/delete")
                        .with(user(adminDetails))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        assertThat(productRepository.findById(created.getId())).isEmpty();
    }

    @Test
    void adminPromotionsCrudToggleAndValidationFlowWorks() throws Exception {
        mockMvc.perform(get("/admin/promotions").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PROMOTIONS))
                .andExpect(content().string(containsString("2+1 Gratis la Cărți")));

        mockMvc.perform(post("/admin/promotions")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("name", "Invalid Threshold")
                        .param("type", "THRESHOLD")
                        .param("discountAmount", "50.00")
                        .param("priority", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PROMOTIONS))
                .andExpect(model().attributeHasFieldErrors(
                        Constants.MODEL_PROMOTION_FORM, "minOrderAmountValidForThreshold"));

        mockMvc.perform(post("/admin/promotions")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("name", "Admin 10% Home")
                        .param("description", "10% off Home")
                        .param("type", "PERCENTAGE")
                        .param("targetCategory", "HOME")
                        .param("discountPercentage", "10.00")
                        .param("priority", "9")
                        .param("bundlePromotion", "true")
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        Promotion created = promotionRepository.findAllByOrderByPriorityAsc(PageRequest.of(0, 20))
                .getContent().stream()
                .filter(p -> "Admin 10% Home".equals(p.getName()))
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/admin/promotions/" + created.getId() + "/toggle")
                        .with(user(adminDetails))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attribute(Constants.FLASH_SUCCESS, containsString("inactive")));

        assertThat(promotionRepository.findById(created.getId()).orElseThrow().isActive()).isFalse();

        mockMvc.perform(post("/admin/promotions/" + created.getId() + "/delete")
                        .with(user(adminDetails))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"));
    }

    @Test
    void endToEndFlowKeepsLowStockAlertsAdminOnlyAndCompletesOrderLifecycle() throws Exception {
        mockMvc.perform(post("/admin/products")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("sku", "E2E-LOW-1")
                        .param("name", "E2E Low Stock Gadget")
                        .param("category", "ELECTRONICS")
                        .param("price", "200.00")
                        .param("stockQuantity", "4"))
                .andExpect(status().is3xxRedirection());

        Product product = productRepository.findBySkuIgnoreCase("E2E-LOW-1").orElseThrow();

        mockMvc.perform(post("/cart/add")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("productId", product.getId().toString())
                        .param("quantity", "1")
                        .param("redirectTo", "/cart"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        MvcResult checkoutResult = mockMvc.perform(post("/cart/checkout")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("customerName", "Flow Customer")
                        .param("customerEmail", "flow@example.com")
                        .param("shippingAddress", "Str. Victoriei nr. 1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/orders/*"))
                .andReturn();

        String orderUrl = checkoutResult.getResponse().getRedirectedUrl();
        assertThat(orderUrl).isNotNull();

        mockMvc.perform(get(orderUrl).with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ORDER_DETAIL))
                .andExpect(content().string(containsString("Order Created")))
                .andExpect(content().string(not(containsString("Low Stock Alert"))));

        mockMvc.perform(get("/admin/audit")
                        .with(user(adminDetails))
                        .param("eventType", "LOW_STOCK_ALERT"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_AUDIT))
                .andExpect(content().string(containsString("E2E-LOW-1")));

        mockMvc.perform(post(orderUrl + "/action")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("action", "PAY"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post(orderUrl + "/action")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("action", "SHIP"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post(orderUrl + "/action")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("action", "DELIVER"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get(orderUrl).with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Delivered")));
    }

    @Test
    void adminRestEndpointsWorkEndToEnd() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/mpai/shop/admin/products")
                        .with(user(adminDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "REST-ADM-1",
                                  "name": "Rest Admin Item",
                                  "category": "ACCESSORIES",
                                  "price": 75.00,
                                  "stockQuantity": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku", is("REST-ADM-1")))
                .andExpect(jsonPath("$.price.amount", is("75.00")))
                .andExpect(jsonPath("$.price.currency", is("RON")))
                .andReturn();

        Integer productId = com.jayway.jsonpath.JsonPath.read(
                createResult.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(delete("/api/mpai/shop/admin/products/" + productId).with(user(adminDetails)))
                .andExpect(status().isNoContent());

        MvcResult promoResult = mockMvc.perform(post("/api/mpai/shop/admin/promotions")
                        .with(user(adminDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rest Promo",
                                  "type": "PERCENTAGE",
                                  "targetCategory": "BOOKS",
                                  "discountPercentage": 5.00,
                                  "priority": 10,
                                  "bundlePromotion": true,
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active", is(true)))
                .andReturn();

        Integer promoId = com.jayway.jsonpath.JsonPath.read(
                promoResult.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(patch("/api/mpai/shop/admin/promotions/" + promoId + "/toggle")
                        .with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(false)));

        mockMvc.perform(delete("/api/mpai/shop/admin/promotions/" + promoId).with(user(adminDetails)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/mpai/shop/admin/audit").with(user(adminDetails)))
                .andExpect(status().isOk());
    }
}
