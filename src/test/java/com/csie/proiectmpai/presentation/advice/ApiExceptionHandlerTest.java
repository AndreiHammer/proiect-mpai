package com.csie.proiectmpai.presentation.advice;

import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:apiexceptiontestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerOrderRepository customerOrderRepository;

    @MockitoSpyBean
    private ProductService productService;

    @Test
    void returns404ProblemDetailForMissingEntity() throws Exception {
        mockMvc.perform(get("/api/mpai/shop/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/products/999999"));

        mockMvc.perform(get("/api/mpai/shop/orders/999999")
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/orders/999999"));
    }

    @Test
    void returns400ProblemDetailForValidationMalformedJsonTypeMismatchAndDomainErrors() throws Exception {
        mockMvc.perform(post("/api/mpai/shop/cart/items")
                        .with(httpBasic("andreiciocan", "andreiciocan"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": null,
                                  "quantity": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors.productId").exists())
                .andExpect(jsonPath("$.errors.quantity").exists());

        mockMvc.perform(post("/api/mpai/shop/cart/items")
                        .with(httpBasic("andreiciocan", "andreiciocan"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Malformed Request"));

        mockMvc.perform(post("/api/mpai/shop/orders/1/actions/INVALID_ACTION")
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"));

        CustomerOrder newOrder = customerOrderRepository.findByOrderNumber("ORD-DEMO-0003").orElseThrow();
        mockMvc.perform(post("/api/mpai/shop/orders/" + newOrder.getId() + "/actions/DELIVER")
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Invalid Operation"));
    }

    @Test
    void returns403ProblemDetailWhenServiceThrowsAccessDenied() throws Exception {
        CustomerOrder andreiOrder = customerOrderRepository.findByOrderNumber("ORD-DEMO-0003").orElseThrow();

        mockMvc.perform(post("/api/mpai/shop/orders/" + andreiOrder.getId() + "/actions/SHIP")
                        .with(httpBasic("andreiciocan", "andreiciocan")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/orders/" + andreiOrder.getId() + "/actions/SHIP"));
    }

    @Test
    void returns409ProblemDetailOnOptimisticLockingFailure() throws Exception {
        doThrow(new ObjectOptimisticLockingFailureException("Product", 999991L))
                .when(productService).getProductById(999991L);

        mockMvc.perform(get("/api/mpai/shop/products/999991"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Concurrent Modification"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/products/999991"));
    }

    @Test
    void returns500ProblemDetailWithoutLeakingInternalErrorMessage() throws Exception {
        doThrow(new RuntimeException("sensitive internal db detail"))
                .when(productService).getProductById(999992L);

        mockMvc.perform(get("/api/mpai/shop/products/999992"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.title").value("Internal Server Error"))
                .andExpect(jsonPath("$.detail").value(not(containsString("sensitive internal db detail"))))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/products/999992"));
    }

    @Test
    void returns409ProblemDetailForDuplicateSku() throws Exception {
        mockMvc.perform(post("/api/mpai/shop/admin/products")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "BOOK-001",
                                  "name": "Duplicate Book",
                                  "category": "BOOKS",
                                  "price": 99.00,
                                  "stockQuantity": 5
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Duplicate Resource"))
                .andExpect(jsonPath("$.instance").value("/api/mpai/shop/admin/products"));
    }
}
