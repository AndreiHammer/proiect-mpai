package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:authmvcdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void loginPageRendersFormWithCsrfAndQueryParamMessages() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_LOGIN))
                .andExpect(content().string(containsString("_csrf")))
                .andExpect(content().string(containsString("Sign In")))
                .andExpect(content().string(containsString("Demo accounts:")));

        mockMvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_LOGIN))
                .andExpect(content().string(containsString("Invalid username or password")));

        mockMvc.perform(get("/login").param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_LOGIN))
                .andExpect(content().string(containsString("You have been signed out")));
    }

    @Test
    void registerPageRendersFormAndHandlesValidationDuplicateAndSuccessfulRegistration() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_REGISTER))
                .andExpect(model().attributeExists(Constants.MODEL_REGISTRATION_FORM))
                .andExpect(content().string(containsString("_csrf")));

        // Validation errors (invalid username, email, blank fullName, short password, mismatched confirmPassword)
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "bad user!")
                        .param("email", "not-an-email")
                        .param("fullName", "")
                        .param("password", "123")
                        .param("confirmPassword", "456"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_REGISTER))
                .andExpect(model().attributeHasFieldErrors(
                        Constants.MODEL_REGISTRATION_FORM,
                        "username", "email", "fullName", "password", "passwordsMatching"));

        // Duplicate username
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "andreiciocan")
                        .param("email", "unique@example.com")
                        .param("fullName", "Duplicate User")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().isOk())
                .andExpect(view().name(Constants.VIEW_REGISTER))
                .andExpect(model().attribute(Constants.FLASH_ERROR, containsString("andreiciocan")));

        // Successful registration followed by login
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "freshuser")
                        .param("email", "freshuser@example.com")
                        .param("fullName", "Fresh User")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists(Constants.FLASH_SUCCESS));

        User created = userRepository.findByUsername("freshuser").orElseThrow();
        assertThat(created.getRole()).isEqualTo(UserRole.CUSTOMER);

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "freshuser")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/catalog"));
    }
}
