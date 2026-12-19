package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:adminmvcdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
@WithMockUser(username = "admin", roles = "ADMIN")
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CartService cartService;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
    }

    @Test
    void adminProductsHandlesMissingEditDuplicateSkuAndMissingDelete() throws Exception {
        mockMvc.perform(get("/admin/products/999999/edit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        mockMvc.perform(post("/admin/products")
                        .with(csrf())
                        .param("sku", "BOOK-001")
                        .param("name", "Duplicate SKU Book")
                        .param("category", "BOOKS")
                        .param("price", "50.00")
                        .param("stockQuantity", "5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"))
                .andExpect(flash().attribute(Constants.FLASH_ERROR, containsString("BOOK-001")));

        mockMvc.perform(post("/admin/products/999999/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));
    }

    @Test
    void adminPromotionsHandlesEditUpdateCrossFieldErrorAndMissingIds() throws Exception {
        mockMvc.perform(get("/admin/promotions/999999/edit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        mockMvc.perform(post("/admin/promotions")
                        .with(csrf())
                        .param("name", "Over 100 Percent")
                        .param("type", "PERCENTAGE")
                        .param("discountPercentage", "150.00")
                        .param("priority", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PROMOTIONS))
                .andExpect(model().attributeHasFieldErrors(
                        Constants.MODEL_PROMOTION_FORM, "discountPercentage", "discountPercentageValidForType"));

        Promotion existing = promotionRepository.findAllByOrderByPriorityAsc(PageRequest.of(0, 20))
                .getContent().getFirst();
        String originalName = existing.getName();

        mockMvc.perform(get("/admin/promotions/" + existing.getId() + "/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_PROMOTIONS))
                .andExpect(content().string(containsString("Update Promotion")));

        mockMvc.perform(post("/admin/promotions")
                        .with(csrf())
                        .param("id", existing.getId().toString())
                        .param("name", originalName + " Updated")
                        .param("description", existing.getDescription())
                        .param("type", existing.getType().name())
                        .param("targetCategory",
                                existing.getTargetCategory() != null ? existing.getTargetCategory().name() : "")
                        .param("discountPercentage",
                                existing.getDiscountPercentage() != null
                                        ? existing.getDiscountPercentage().toPlainString()
                                        : "")
                        .param("discountAmount",
                                existing.getDiscountAmount() != null
                                        ? existing.getDiscountAmount().getAmount().toPlainString()
                                        : "")
                        .param("minOrderAmount",
                                existing.getMinOrderAmount() != null
                                        ? existing.getMinOrderAmount().getAmount().toPlainString()
                                        : "")
                        .param("priority", existing.getPriority().toString())
                        .param("bundlePromotion", Boolean.toString(existing.isBundlePromotion()))
                        .param("active", Boolean.toString(existing.isActive())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        assertThat(promotionRepository.findById(existing.getId()).orElseThrow().getName())
                .isEqualTo(originalName + " Updated");

        mockMvc.perform(post("/admin/promotions/999999/toggle").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));

        mockMvc.perform(post("/admin/promotions/999999/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/promotions"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));
    }

    @Test
    void adminAuditShowsAllEventsAndFiltersByEventTypeWithGlobalCartCount() throws Exception {
        mockMvc.perform(get("/admin/audit"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_AUDIT))
                .andExpect(model().attribute(Constants.MODEL_CART_COUNT, is(0)))
                .andExpect(model().attributeExists(Constants.MODEL_AUDIT_EVENTS, Constants.MODEL_AUDIT_TYPES))
                .andExpect(content().string(containsString("Catalog și promoții inițializate")))
                .andExpect(content().string(containsString("ORD-DEMO-0001")));

        mockMvc.perform(get("/admin/audit").param("eventType", "SYSTEM_INIT"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_AUDIT))
                .andExpect(model().attribute(Constants.MODEL_SELECTED_EVENT_TYPE, is(AuditEventType.SYSTEM_INIT)))
                .andExpect(content().string(containsString("Catalog și promoții inițializate")))
                .andExpect(content().string(not(containsString("ORD-DEMO-0001"))));
    }

    @Test
    void adminCartsShowsAllCustomersIncludingEmptyCartsAndSupportsFiltering() throws Exception {
        User andrei = userRepository.findByUsername("andreiciocan").orElseThrow();
        Product book = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        cartService.addToCart(andrei.getId(), book.getId(), 2);

        mockMvc.perform(get("/admin/carts"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ADMIN_CARTS))
                .andExpect(model().attribute(Constants.MODEL_USER_CARTS, hasSize(2)))
                .andExpect(content().string(containsString("Andrei Ciocan")))
                .andExpect(content().string(containsString("Matei Ciobanu")))
                .andExpect(content().string(containsString("Clean Code")))
                .andExpect(content().string(containsString("200.00 RON")))
                .andExpect(content().string(containsString("Empty cart")));

        mockMvc.perform(get("/admin/carts").param("userId", andrei.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_USER_CARTS, hasSize(1)))
                .andExpect(content().string(containsString("Andrei Ciocan")))
                .andExpect(content().string(not(containsString("This customer's cart is currently empty."))));

        mockMvc.perform(get("/api/mpai/shop/admin/carts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void adminRestListEndpointsReturnPaginatedResponses() throws Exception {
        mockMvc.perform(get("/api/mpai/shop/admin/products")
                        .param("page", "0")
                        .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.totalPages").value(4));

        mockMvc.perform(get("/api/mpai/shop/admin/promotions")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        mockMvc.perform(get("/api/mpai/shop/admin/audit")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1));

        mockMvc.perform(get("/api/mpai/shop/admin/carts")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void adminMvcListPagesRenderPaginationControls() throws Exception {
        mockMvc.perform(get("/admin/products")
                        .param("page", "0")
                        .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_PRODUCTS, hasSize(3)))
                .andExpect(model().attributeExists(Constants.MODEL_PAGINATION))
                .andExpect(content().string(containsString("Page 1 of 4")));

        mockMvc.perform(get("/admin/promotions")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_PROMOTIONS, hasSize(2)))
                .andExpect(model().attributeExists(Constants.MODEL_PAGINATION))
                .andExpect(content().string(containsString("Page 1 of 3")));

        mockMvc.perform(get("/admin/audit")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_AUDIT_EVENTS, hasSize(1)))
                .andExpect(model().attributeExists(Constants.MODEL_PAGINATION))
                .andExpect(content().string(containsString("Page 1 of")));

        mockMvc.perform(get("/admin/carts")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute(Constants.MODEL_USER_CARTS, hasSize(1)))
                .andExpect(model().attributeExists(Constants.MODEL_PAGINATION))
                .andExpect(content().string(containsString("Page 1 of 2")));
    }
}
