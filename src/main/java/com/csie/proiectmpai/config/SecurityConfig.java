package com.csie.proiectmpai.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Profile("h2")
    @Order(1)
    public SecurityFilterChain h2SecurityFilterChain(HttpSecurity http) {
        return http
                .securityMatcher("/h2-console/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) {
        return http
                .securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET,
                                "/api/mpai/shop/products/**",
                                "/api/mpai/shop/promotions/**").permitAll()
                        .requestMatchers("/api/mpai/shop/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/mpai/shop/orders/audit",
                                "/api/mpai/shop/orders/*/audit").hasRole("ADMIN")
                        .requestMatchers("/api/mpai/shop/cart/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/mpai/shop/orders/**").hasAnyRole("CUSTOMER", "ADMIN")
                        .anyRequest().authenticated()
                )
                .httpBasic(basic -> basic.authenticationEntryPoint(apiAuthenticationEntryPoint()))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(apiAuthenticationEntryPoint())
                        .accessDeniedHandler(apiAccessDeniedHandler())
                )
                .build();
    }

    @Bean
    @Order(3)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http
                .authorizeHttpRequests(auth -> auth
                        // Public MVC pages, static assets & OpenAPI / Swagger UI
                        .requestMatchers(
                                "/", "/catalog", "/login", "/register", "/css/**", "/error",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
                        ).permitAll()
                        // Admin-only MVC endpoints
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // Authenticated user MVC routes (cart & orders)
                        .requestMatchers("/cart/**").hasRole("CUSTOMER")
                        .requestMatchers("/orders/**").hasAnyRole("CUSTOMER", "ADMIN")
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
                .build();
    }

    private AuthenticationEntryPoint apiAuthenticationEntryPoint() {
        return (request, response, _) -> {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required to access this resource."
            );
            problem.setTitle("Unauthorized");
            problem.setInstance(URI.create(request.getRequestURI()));

            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"mpai-shop\"");
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), problem);
        };
    }

    private AccessDeniedHandler apiAccessDeniedHandler() {
        return (request, response, _) -> {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.FORBIDDEN,
                    "You do not have permission to access this resource."
            );
            problem.setTitle("Forbidden");
            problem.setInstance(URI.create(request.getRequestURI()));

            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), problem);
        };
    }
}
