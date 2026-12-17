package com.inventory.management.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security settings. There are two separate "chains":
 *  1. The API chain (/api/**): stateless, HTTP Basic login, no CSRF token, JSON errors.
 *  2. The web chain (everything else): form login, sessions, CSRF protection.
 * Spring checks the chains in @Order, so an /api/** request always goes to the API chain.
 * Inside each chain, the rules are checked from top to bottom, so specific rules come first.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;

    public SecurityConfig(RestAuthenticationEntryPoint restAuthenticationEntryPoint,
                          RestAccessDeniedHandler restAccessDeniedHandler) {
        this.restAuthenticationEntryPoint = restAuthenticationEntryPoint;
        this.restAccessDeniedHandler = restAccessDeniedHandler;
    }

    /** Passwords are checked and created with BCrypt. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // =====================================================================
    // Chain 1: the REST API
    // =====================================================================
    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")
            // No cookies and no session are used, so there is nothing a forged page could reuse
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(basic -> basic.authenticationEntryPoint(restAuthenticationEntryPoint))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(restAuthenticationEntryPoint)
                .accessDeniedHandler(restAccessDeniedHandler))
            .authorizeHttpRequests(auth -> auth
                // Products: ADMIN and STAFF can read; only ADMIN can create, change or delete
                .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/*", "/api/products/*/history")
                    .hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/products/**").hasRole("ADMIN")
                // Categories: ADMIN and STAFF can read; only ADMIN can create, change or delete
                .requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/*")
                    .hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/categories/**").hasRole("ADMIN")
                // Suppliers: ADMIN only
                .requestMatchers("/api/suppliers/**").hasRole("ADMIN")
                // Customers: ADMIN and STAFF can read and register; only ADMIN can update
                .requestMatchers(HttpMethod.PUT, "/api/customers/*").hasRole("ADMIN")
                .requestMatchers("/api/customers/**").hasAnyRole("ADMIN", "STAFF")
                // Orders: ADMIN and STAFF (who may cancel which order is checked in OrderService)
                .requestMatchers("/api/orders/**").hasAnyRole("ADMIN", "STAFF")
                // Reports: ADMIN only
                .requestMatchers("/api/reports/**").hasRole("ADMIN")
                // Stock: low-stock list for ADMIN and STAFF; everything else ADMIN only
                .requestMatchers("/api/stock/low").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/stock/**").hasRole("ADMIN")
                // Everything else (for example /api/auth/me) needs a valid login
                .anyRequest().authenticated());

        return http.build();
    }

    // =====================================================================
    // Chain 2: the web pages
    // =====================================================================
    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Public: static files and the pages a visitor must reach before login
                .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                .requestMatchers("/login", "/access-denied", "/error").permitAll()
                // Role-based dashboards
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/staff/**").hasRole("STAFF")
                // Users and reports: ADMIN only
                .requestMatchers("/users/**").hasRole("ADMIN")
                .requestMatchers("/reports/**").hasRole("ADMIN")
                // Products: ADMIN and STAFF can view and search; only ADMIN can add, edit or delete
                .requestMatchers("/products/new", "/products/*/edit").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/products", "/products/*").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/products/**").hasRole("ADMIN")
                // Categories: ADMIN only
                .requestMatchers("/categories/**").hasRole("ADMIN")
                // Customers: ADMIN and STAFF can view, search and register; only ADMIN can edit
                .requestMatchers("/customers/*/edit").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/customers/*").hasRole("ADMIN")
                .requestMatchers("/customers/**").hasAnyRole("ADMIN", "STAFF")
                // Suppliers: ADMIN only
                .requestMatchers("/suppliers/**").hasRole("ADMIN")
                // Orders: ADMIN and STAFF (who may cancel which order is checked in OrderService)
                .requestMatchers("/orders/**").hasAnyRole("ADMIN", "STAFF")
                // Stock: the low-stock page is visible to ADMIN and STAFF; everything else is ADMIN only
                .requestMatchers("/stock/low").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/stock/**").hasRole("ADMIN")
                // Everything else needs a logged-in user
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/dashboard", true)
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll())
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/access-denied"));

        return http.build();
    }
}