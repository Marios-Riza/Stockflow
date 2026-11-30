package com.stockflow.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import java.util.List;

@Configuration
public class SecurityConfig {
    public static final String ISSUER = "stockflow";
    public static final String AUDIENCE = "stockflow-api";

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    SecretKey jwtKey(@Value("${stockflow.jwt.secret}") String value) {
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(value); }
        catch (IllegalArgumentException ex) { throw new IllegalStateException("STOCKFLOW_JWT_SECRET must be base64"); }
        if (bytes.length < 32) throw new IllegalStateException("STOCKFLOW_JWT_SECRET must contain at least 32 random bytes");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key, SessionVerifier verifier) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return token -> {
            Jwt jwt = decoder.decode(token);
            if (jwt.getAudience() == null || !jwt.getAudience().contains(AUDIENCE)
                    || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(java.time.Instant.now())
                    || !verifier.isValid(jwt)) {
                throw new BadJwtException("Invalid or revoked session");
            }
            return jwt;
        };
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, @Value("${stockflow.docs.enabled:false}") boolean docsEnabled) throws Exception {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt ->
                List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role"))));

        http.headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> {
                    if (docsEnabled) a.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**",
                            "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    a.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/products/manage", "/api/products/manage/**").hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/**",
                                "/api/categories", "/api/categories/**").permitAll()
                        .requestMatchers("/api/admin", "/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/auth/me", "/api/auth/me/**", "/api/auth/logout",
                                "/api/auth/change-password").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/orders", "/api/orders/**").hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/*/cancel").hasAnyRole("ADMIN", "MANAGER", "CUSTOMER")
                        .requestMatchers("/api/orders", "/api/orders/**", "/api/products", "/api/products/**",
                                "/api/categories", "/api/categories/**", "/api/customers", "/api/customers/**",
                                "/api/suppliers", "/api/suppliers/**", "/api/purchase-orders", "/api/purchase-orders/**",
                                "/api/stock-movements", "/api/stock-movements/**", "/api/reports", "/api/reports/**").hasAnyRole("ADMIN", "MANAGER")
                        .anyRequest().denyAll();
                })
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req,res,ex) -> error(res,401,"Authentication required"))
                        .accessDeniedHandler((req,res,ex) -> error(res,403,"Access denied")))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint((req,res,ex) -> error(res,401,"Invalid or missing access token"))
                        .accessDeniedHandler((req,res,ex) -> error(res,403,"Access denied"))
                        .jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }

    private static void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        if (status == 401) response.setHeader("WWW-Authenticate", "Bearer");
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\",\"errors\":{}}");
    }
}
