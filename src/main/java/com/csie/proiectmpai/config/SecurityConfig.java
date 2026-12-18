package com.csie.proiectmpai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Profile("h2")
    @Order(1)
    public SecurityFilterChain h2SecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/h2-console/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        // Public MVC pages & static assets
                        .requestMatchers("/", "/catalog", "/login", "/register", "/css/**", "/error").permitAll()
                        // Public REST read endpoints
                        .requestMatchers(HttpMethod.GET,
                                "/api/mpai/shop/products/**",
                                "/api/mpai/shop/promotions/**").permitAll()
                        // Admin-only MVC & REST endpoints
                        .requestMatchers("/admin/**", "/api/mpai/shop/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/mpai/shop/orders/audit",
                                "/api/mpai/shop/orders/*/audit").hasRole("ADMIN")
                        // Authenticated user routes (cart & orders)
                        .requestMatchers("/cart/**", "/api/mpai/shop/cart/**").hasRole("CUSTOMER")
                        .requestMatchers("/orders/**", "/api/mpai/shop/orders/**").hasAnyRole("CUSTOMER", "ADMIN")
                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )
                .formLogin(form -> {
                    SavedRequestAwareAuthenticationSuccessHandler customerHandler =
                            new SavedRequestAwareAuthenticationSuccessHandler();
                    customerHandler.setDefaultTargetUrl("/catalog");
                    customerHandler.setAlwaysUseDefaultTargetUrl(false);

                    form.loginPage("/login")
                            .successHandler((request, response, authentication) -> {
                                boolean isAdmin = authentication.getAuthorities().stream()
                                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
                                if (isAdmin) {
                                    response.sendRedirect("/admin/products");
                                } else {
                                    customerHandler.onAuthenticationSuccess(request, response, authentication);
                                }
                            })
                            .failureUrl("/login?error")
                            .permitAll();
                })
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                // Keep CSRF enabled for Thymeleaf forms; ignore only for optional REST API testing
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/api/mpai/shop/**")
                )
                // Optional: allows testing /api/mpai/shop/** with Basic Auth in Postman/curl
                .httpBasic(Customizer.withDefaults())

        .build();
    }
}
