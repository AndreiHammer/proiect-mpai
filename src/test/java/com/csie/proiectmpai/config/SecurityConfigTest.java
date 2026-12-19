package com.csie.proiectmpai.config;

import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:securitytestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerOrderRepository customerOrderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private CustomUserDetails andreiDetails;
    private CustomUserDetails adminDetails;

    @BeforeEach
    void setUp() {
        andreiDetails = CustomUserDetails.from(userRepository.findByUsername("andreiciocan").orElseThrow());
        adminDetails = CustomUserDetails.from(userRepository.findByUsername("admin").orElseThrow());
    }

    @Test
    void publicEndpointsAreAccessibleAnonymously() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));

        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mpai/shop/products"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mpai/shop/promotions/active"))
                .andExpect(status().isOk());
    }

    @Test
    void openApiAndSwaggerEndpointsAreAccessibleAnonymously() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/mpai/shop/products']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"));

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void protectedMvcEndpointsRedirectAnonymousUsersToLogin() throws Exception {
        mockMvc.perform(get("/cart").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/orders").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/admin/products").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void customerIsForbiddenFromAdminEndpointsAndAdminOrderAudit() throws Exception {
        mockMvc.perform(get("/admin").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/products").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/promotions").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/audit").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/mpai/shop/admin/products").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/mpai/shop/orders/audit").with(user(andreiDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerIsForbiddenFromShipAndDeliverOrderActions() throws Exception {
        CustomerOrder andreiOrder = customerOrderRepository.findByOrderNumber("ORD-DEMO-0003").orElseThrow();

        mockMvc.perform(post("/orders/" + andreiOrder.getId() + "/action")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("action", "SHIP"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/orders/" + andreiOrder.getId() + "/action")
                        .with(user(andreiDetails))
                        .with(csrf())
                        .param("action", "DELIVER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void mvcPostWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(post("/cart/clear").with(user(andreiDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAdminEndpointsAndOrderAudit() throws Exception {
        mockMvc.perform(get("/admin/products").with(user(adminDetails)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/admin/promotions").with(user(adminDetails)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/admin/audit").with(user(adminDetails)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mpai/shop/admin/products").with(user(adminDetails)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mpai/shop/orders/audit").with(user(adminDetails)))
                .andExpect(status().isOk());
    }

    @Test
    void formLoginAndLogoutWorkWithSeededBcryptCredentials() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "andreiciocan")
                        .param("password", "andreiciocan"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "admin")
                        .param("password", "admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "andreiciocan")
                        .param("password", "wrongpassword"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

        mockMvc.perform(post("/logout")
                        .accept(MediaType.TEXT_HTML)
                        .with(user(andreiDetails))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void registrationCreatesNewCustomerAndAuthenticatedUsersRedirectFromAuthPages() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "newcustomer")
                        .param("email", "newcustomer@example.com")
                        .param("fullName", "New Customer")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        User created = userRepository.findByUsername("newcustomer").orElseThrow();
        assertThat(created.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(passwordEncoder.matches("secret123", created.getPasswordHash())).isTrue();

        mockMvc.perform(get("/login").with(user(andreiDetails)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));

        mockMvc.perform(get("/register").with(user(andreiDetails)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));
    }

    @Test
    void navbarShowsRoleAppropriateLinksForAnonymousCustomerAndAdmin() throws Exception {
        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/login\"")))
                .andExpect(content().string(containsString("href=\"/register\"")))
                .andExpect(content().string(not(containsString("href=\"/admin/products\""))))
                .andExpect(content().string(not(containsString("action=\"/logout\""))));

        mockMvc.perform(get("/catalog").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/cart\"")))
                .andExpect(content().string(containsString("href=\"/orders\"")))
                .andExpect(content().string(containsString("andreiciocan")))
                .andExpect(content().string(containsString("action=\"/logout\"")))
                .andExpect(content().string(not(containsString("href=\"/admin/products\""))))
                .andExpect(content().string(not(containsString("href=\"/admin/carts\""))));

        mockMvc.perform(get("/catalog").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/admin/products\"")))
                .andExpect(content().string(containsString("admin")))
                .andExpect(content().string(containsString("action=\"/logout\"")))
                .andExpect(content().string(not(containsString("href=\"/cart\""))))
                .andExpect(content().string(not(containsString("action=\"/cart/add\""))));

        mockMvc.perform(get("/admin/products").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/admin/products\"")))
                .andExpect(content().string(containsString("href=\"/admin/promotions\"")))
                .andExpect(content().string(containsString("href=\"/orders\"")))
                .andExpect(content().string(containsString("href=\"/admin/carts\"")))
                .andExpect(content().string(containsString("href=\"/admin/audit\"")));

        mockMvc.perform(get("/orders").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/admin/carts\"")));

        mockMvc.perform(get("/orders").with(user(andreiDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("href=\"/admin/carts\""))))
                .andExpect(content().string(not(containsString("href=\"/admin/products\""))));
    }

    @Test
    void adminIsForbiddenFromCartAndCheckoutEndpoints() throws Exception {
        mockMvc.perform(get("/cart").with(user(adminDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/cart/add")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("productId", "1")
                        .param("quantity", "1"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/cart/checkout")
                        .with(user(adminDetails))
                        .with(csrf())
                        .param("customerName", "Admin")
                        .param("customerEmail", "admin@mpaishop.ro")
                        .param("shippingAddress", "HQ"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/mpai/shop/cart").with(user(adminDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/mpai/shop/cart/checkout")
                        .with(user(adminDetails))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Admin",
                                  "customerEmail": "admin@mpaishop.ro",
                                  "shippingAddress": "HQ"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/carts").with(user(andreiDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/mpai/shop/admin/carts").with(user(andreiDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    void consumerCatalogHidesExactStockQuantitiesWhileAdminProductsShowsThem() throws Exception {
        mockMvc.perform(get("/catalog"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("In Stock")))
                .andExpect(content().string(not(containsString("In stock ("))))
                .andExpect(content().string(not(containsString("(15)"))));

        mockMvc.perform(get("/admin/products").with(user(adminDetails)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">15<")));
    }

    @Test
    void anonymousApiRequestsReturnJson401WithoutRedirectOrSession() throws Exception {
        MvcResult cartResult = mockMvc.perform(get("/api/mpai/shop/cart").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/cart"))
                .andReturn();
        assertThat(cartResult.getRequest().getSession(false)).isNull();

        mockMvc.perform(get("/api/mpai/shop/admin/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/mpai/shop/cart/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Test",
                                  "customerEmail": "test@example.com",
                                  "shippingAddress": "Test Street 1"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void apiBasicAuthWorksStatelesslyWithoutCsrfToken() throws Exception {
        MvcResult cartGet = mockMvc.perform(get("/api/mpai/shop/cart")
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(cartGet.getRequest().getSession(false)).isNull();

        Product inStockProduct = productRepository.findAll().stream()
                .filter(p -> p.getStockQuantity() > 0)
                .findFirst()
                .orElseThrow();

        MvcResult addCart = mockMvc.perform(post("/api/mpai/shop/cart/items")
                        .with(httpBasic("andreiciocan", "andreiciocan"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": %d,
                                  "quantity": 1
                                }
                                """.formatted(inStockProduct.getId())))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(addCart.getRequest().getSession(false)).isNull();

        MvcResult clearCart = mockMvc.perform(delete("/api/mpai/shop/cart")
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(clearCart.getRequest().getSession(false)).isNull();

        MvcResult adminProducts = mockMvc.perform(get("/api/mpai/shop/admin/products")
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(adminProducts.getRequest().getSession(false)).isNull();

        MvcResult invalidCreds = mockMvc.perform(get("/api/mpai/shop/cart")
                        .with(httpBasic("andreiciocan", "wrongpassword")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andReturn();
        assertThat(invalidCreds.getRequest().getSession(false)).isNull();

        MvcResult forbidden = mockMvc.perform(get("/api/mpai/shop/admin/products")
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/admin/products"))
                .andReturn();
        assertThat(forbidden.getRequest().getSession(false)).isNull();
    }

    @Test
    void mvcFormLoginSessionCookieIsNotAcceptedByStatelessApi() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "andreiciocan")
                        .param("password", "andreiciocan"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mpai/shop/cart").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/mpai/shop/cart/checkout")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerName": "Andrei Ciocan",
                                  "customerEmail": "andrei@mpaishop.ro",
                                  "shippingAddress": "Str. Victoriei 10"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void mvcEndpointsDoNotAuthenticateWithHttpBasic() throws Exception {
        mockMvc.perform(get("/cart")
                        .accept(MediaType.TEXT_HTML)
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}
