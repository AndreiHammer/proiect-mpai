package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        "spring.datasource.url=jdbc:h2:mem:ordermvcdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerOrderRepository customerOrderRepository;

    private Product book;
    private Product headphones;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        book = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        headphones = productRepository.findBySkuIgnoreCase("ELEC-001").orElseThrow();
        book.setStockQuantity(15);
        headphones.setStockQuantity(8);
        productRepository.save(book);
        productRepository.save(headphones);
    }

    @Test
    void ordersPageListsSeededOrders() throws Exception {
        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ORDERS))
                .andExpect(model().attributeExists(Constants.MODEL_ORDERS))
                .andExpect(content().string(containsString("ORD-DEMO-0001")))
                .andExpect(content().string(containsString("ORD-DEMO-0003")));
    }

    @Test
    void orderDetailRedirectsWithFlashErrorWhenOrderMissing() throws Exception {
        mockMvc.perform(get("/orders/999999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders"))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));
    }

    @Test
    void checkoutValidationErrorsRenderInlineOnCartPage() throws Exception {
        cartService.addToCart(book.getId(), 1);

        mockMvc.perform(post("/cart/checkout")
                        .param("customerName", "")
                        .param("customerEmail", "not-an-email")
                        .param("shippingAddress", ""))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_CART))
                .andExpect(model().attributeHasFieldErrors(
                        Constants.MODEL_CHECKOUT_FORM, "customerName", "customerEmail", "shippingAddress"));

        assertThat(cartItemRepository.getTotalQuantity()).isEqualTo(1);
    }

    @Test
    void mvcCheckoutCreatesOrderAndTransitionsThroughLifecycleActions() throws Exception {
        cartService.addToCart(book.getId(), 3);
        cartService.addToCart(headphones.getId(), 1);

        MvcResult checkoutResult = mockMvc.perform(post("/cart/checkout")
                        .param("customerName", "Ionut Mihai")
                        .param("customerEmail", "ionut@example.com")
                        .param("shippingAddress", "Bd. Unirii nr. 10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/orders/*"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS))
                .andReturn();

        String redirectUrl = checkoutResult.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).isNotNull();
        Long orderId = Long.valueOf(redirectUrl.substring(redirectUrl.lastIndexOf('/') + 1));

        mockMvc.perform(get(redirectUrl))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ORDER_DETAIL))
                .andExpect(content().string(containsString("320.00 RON")))
                .andExpect(content().string(containsString("Mark as Paid")))
                .andExpect(content().string(containsString("Cancel Order")));

        mockMvc.perform(post("/orders/" + orderId + "/action")
                        .param("action", "PAY"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/" + orderId))
                .andExpect(flash().attribute(Constants.FLASH_SUCCESS, containsString("Paid")));

        CustomerOrder paidOrder = customerOrderRepository.findById(orderId).orElseThrow();
        assertThat(paidOrder.getStatus()).isEqualTo(OrderStatus.PAID);

        mockMvc.perform(post("/orders/" + orderId + "/action")
                        .param("action", "CANCEL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/" + orderId))
                .andExpect(flash().attribute(Constants.FLASH_SUCCESS, containsString("Cancelled")));

        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(15);
        assertThat(productRepository.findById(headphones.getId()).orElseThrow().getStockQuantity()).isEqualTo(8);
    }

    @Test
    void illegalOrderTransitionRedirectsWithFlashError() throws Exception {
        CustomerOrder delivered = customerOrderRepository.findByOrderNumber("ORD-DEMO-0001").orElseThrow();

        mockMvc.perform(post("/orders/" + delivered.getId() + "/action")
                        .param("action", "CANCEL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/" + delivered.getId()))
                .andExpect(flash().attributeExists(Constants.FLASH_ERROR));
    }

    @Test
    void restCheckoutAndOrderEndpointsWorkEndToEnd() throws Exception {
        cartService.addToCart(book.getId(), 2);

        MvcResult result = mockMvc.perform(post("/api/mpai/shop/cart/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Rest Customer",
                                  "customerEmail": "rest@example.com",
                                  "shippingAddress": "Str. Academiei nr. 14"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderStatus", is("NEW")))
                .andExpect(jsonPath("$.finalTotal.amount", is("200.00")))
                .andExpect(jsonPath("$.finalTotal.currency", is("RON")))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String orderNumber = com.jayway.jsonpath.JsonPath.read(body, "$.orderNumber");
        Integer orderId = com.jayway.jsonpath.JsonPath.read(body, "$.id");

        mockMvc.perform(get("/api/mpai/shop/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        mockMvc.perform(get("/api/mpai/shop/orders/" + orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber", is(orderNumber)));

        mockMvc.perform(get("/api/mpai/shop/orders/" + orderNumber + "/by-number"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName", is("Rest Customer")));

        mockMvc.perform(post("/api/mpai/shop/orders/" + orderId + "/actions/PAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus", is("PAID")));

        mockMvc.perform(get("/api/mpai/shop/orders/" + orderId + "/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/mpai/shop/orders/audit").param("eventType", "ORDER_CREATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType", is("ORDER_CREATED")));
    }

    @Test
    void mvcCheckoutWithPayNowCreatesPaidOrderImmediately() throws Exception {
        cartService.addToCart(book.getId(), 1);

        MvcResult checkoutResult = mockMvc.perform(post("/cart/checkout")
                        .param("customerName", "Elena Radu")
                        .param("customerEmail", "elena@example.com")
                        .param("shippingAddress", "Str. Aviatorilor nr. 20")
                        .param("payNow", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/orders/*"))
                .andExpect(flash().attribute(Constants.FLASH_SUCCESS, containsString("placed and paid successfully")))
                .andReturn();

        String redirectUrl = checkoutResult.getResponse().getRedirectedUrl();
        assertThat(redirectUrl).isNotNull();
        Long orderId = Long.valueOf(redirectUrl.substring(redirectUrl.lastIndexOf('/') + 1));

        CustomerOrder paidOrder = customerOrderRepository.findById(orderId).orElseThrow();
        assertThat(paidOrder.getStatus()).isEqualTo(OrderStatus.PAID);

        mockMvc.perform(get(redirectUrl))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_ORDER_DETAIL))
                .andExpect(content().string(containsString("Ship Order")))
                .andExpect(content().string(containsString("Cancel Order")))
                .andExpect(content().string(not(containsString("Mark as Paid"))));
    }

    @Test
    void restCheckoutWithPayNowReturnsPaidOrderAndTwoAuditEvents() throws Exception {
        cartService.addToCart(book.getId(), 1);

        MvcResult result = mockMvc.perform(post("/api/mpai/shop/cart/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Rest Paid Customer",
                                  "customerEmail": "rest.paid@example.com",
                                  "shippingAddress": "Str. Academiei nr. 14",
                                  "payNow": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderStatus", is("PAID")))
                .andExpect(jsonPath("$.allowedActions", hasSize(2)))
                .andExpect(jsonPath("$.allowedActions[0]", is("SHIP")))
                .andExpect(jsonPath("$.allowedActions[1]", is("CANCEL")))
                .andReturn();

        Integer orderId = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(get("/api/mpai/shop/orders/" + orderId + "/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }
}
