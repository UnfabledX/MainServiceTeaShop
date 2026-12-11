package com.leka.teashop.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.boot.security.autoconfigure.web.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Access rules. Anything not listed requires a logged-in user. Admin controllers are
 * additionally annotated with {@code @PreAuthorize("hasRole('ADMIN')")}, so a page missing
 * from {@link #ADMIN_PATHS} is still protected.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    static final String[] PUBLIC_PATHS = {
            "/", "/error",
            "/catalog", "/products/*", "/showAllProductsForSale", "/search", "/payment-and-delivery",
            "/cart", "/cart/**",
            "/login", "/register", "/verifyEmail", "/renew",
            "/resetPassword", "/confirmReset", "/applyNewPassword",
            "/image/*", "/css/**", "/js/**", "/images/**", "/assets/**", "/webjars/**",
            "/blog", "/blog/**"
    };

    static final String[] ADMIN_PATHS = {
            "/adminPanel", "/allUsers", "/editUser", "/editUser/*",
            "/editAddress", "/editAddress/*", "/createAddress/*",
            "/allOrders", "/ordersInProcess", "/changeOrderStatus/*", "/changeInProgressStatus/*",
            "/changePaymentAndDeliveryContent",
            "/allProducts", "/product", "/addProduct", "/editProduct/*", "/updateProduct/*",
            "/delete/*", "/activate/*", "/load",
            "/blog/create-post", "/blog/addPost", "/blog/edit-post/*", "/blog/editPost/*",
            "/blog/deletePost/*", "/blog/edit-about", "/blog/editAbout"
    };

    private final CustomAuthenticationFailureHandler loginFailureHandler;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // actuator runs on the separate management port, which is not published
                        .requestMatchers(EndpointRequest.toAnyEndpoint()).permitAll()
                        .requestMatchers(PathRequest.toStaticResources().atCommonLocations()).permitAll()
                        .requestMatchers(ADMIN_PATHS).hasRole("ADMIN")
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/")
                        .failureHandler(loginFailureHandler)
                        .permitAll())
                .logout(logout -> logout
                        // The new pages sign out with a POST form; the old ones still use a link.
                        // Back to POST only once the last old page is gone.
                        .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher("/logout"))
                        .logoutSuccessUrl("/login?logout")
                        .permitAll())
                .exceptionHandling(exceptions -> exceptions.accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }
}
