package com.smartfleet.smartfleetbackend.Config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.servlet.DispatcherType;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private static final AuthenticationEntryPoint UNAUTHORIZED_ENTRY_POINT = (request, response, exception) -> {
        response.setStatus(401);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication is required or the token is invalid.\"}");
    };

    private static final AccessDeniedHandler FORBIDDEN_HANDLER = (request, response, exception) -> {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        log.warn("Authorization denied dispatcherType={} method={} path={} principal={} authorities={}",
                request.getDispatcherType(), request.getMethod(), request.getRequestURI(),
                authentication == null ? "anonymous" : authentication.getName(),
                authentication == null ? "none" : authentication.getAuthorities());
        Object originalPath = request.getAttribute("jakarta.servlet.error.request_uri");
        Object originalStatus = request.getAttribute("jakarta.servlet.error.status_code");
        Object originalException = request.getAttribute("jakarta.servlet.error.exception");
        if (originalException instanceof Throwable cause) {
            log.error("Original error dispatch request path={} status={} exceptionType={} message={}",
                    originalPath, originalStatus, cause.getClass().getName(), cause.getMessage(), cause);
        } else {
            log.error("Error dispatch has no servlet exception attribute: originalPath={} originalStatus={} exceptionAttribute={}",
                    originalPath, originalStatus, originalException);
        }
        response.setStatus(403);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":\"FORBIDDEN\",\"message\":\"The signed-in role or driver/resource ownership does not allow this request. Check the backend log for the denied path.\"}");
    };

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/users/login").permitAll()

                        .requestMatchers("/api/users/**")
                        .hasRole("ADMIN")

                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/vehicles", "/api/vehicles/**")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers("/api/vehicles/**")
                        .hasRole("ADMIN")

                        .requestMatchers("/api/drivers/**", "/api/vehicle-qr/**")
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.POST, "/api/assignments/qr")
                        .hasRole("DRIVER")
                        .requestMatchers("/api/assignments/driver/**")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers("/api/assignments/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/trips/start")
                        .hasRole("DRIVER")
                        .requestMatchers(HttpMethod.GET, "/api/geocoding/search")
                        .hasRole("DRIVER")
                        .requestMatchers(HttpMethod.GET, "/api/trips/driver/**")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers(HttpMethod.GET, "/api/trips/*")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers(HttpMethod.GET, "/api/trips/*/destination-check")
                        .hasRole("DRIVER")
                        .requestMatchers(HttpMethod.POST,
                                "/api/trips/*/end", "/api/trips/*/complete")
                        .hasRole("DRIVER")
                        .requestMatchers("/api/trips/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/gps")
                        .hasRole("DRIVER")
                        .requestMatchers("/api/gps/**")
                        .hasAnyRole("ADMIN", "MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/evidence/upload")
                        .hasRole("DRIVER")
                        .requestMatchers(HttpMethod.GET, "/api/evidence/trip/*")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers("/api/evidence/**")
                        .hasRole("ADMIN")

                        .requestMatchers("/api/driver/dashboard/**")
                        .hasAnyRole("ADMIN", "MANAGER", "DRIVER")
                        .requestMatchers("/api/ocr/**")
                        .denyAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(UNAUTHORIZED_ENTRY_POINT)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));

        http.exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(UNAUTHORIZED_ENTRY_POINT)
                .accessDeniedHandler(FORBIDDEN_HANDLER));

        return http.build();
    }
}

