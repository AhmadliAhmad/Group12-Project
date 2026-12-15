package com.retail.app.config;

import com.retail.app.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final AuthenticationProvider authenticationProvider;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        // 1. Preflight
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // 2. Auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**").permitAll()

                        // 3. DELETE - Admin
                        .requestMatchers(HttpMethod.DELETE, "/**").hasAnyAuthority("ADMIN", "ROLE_ADMIN")

                        // 4. İSTİFADƏÇİ VƏ FİLİAL (Yaratmaq/Düzəltmək)
                        // ✅ Düzəliş: Həm "ADMIN", həm "ROLE_ADMIN" qəbul edirik ki, xəta olmasın.
                        .requestMatchers(HttpMethod.POST, "/api/users/**", "/api/stores/**").hasAnyAuthority("ADMIN", "ROLE_ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/users/**", "/api/stores/**").hasAnyAuthority("ADMIN", "ROLE_ADMIN")

                        // 5. GET (Oxumaq) - Hamı görə bilsin
                        .requestMatchers(HttpMethod.GET, "/api/users/**", "/api/stores/**").authenticated()

                        .requestMatchers("/api/purchases/**").hasAnyAuthority("ADMIN", "MUDUR", "SELLER", "ROLE_ADMIN", "ROLE_MUDUR", "ROLE_SELLER")
                        // 6. DİGƏR ƏMƏLİYYATLAR (Məhsul, Müştəri və s.)
                        // .authenticated() qoyuruq ki, rol adından asılı olmayaraq giriş edən hər kəs işlədə bilsin.
                        .requestMatchers(HttpMethod.POST, "/api/products/**", "/api/purchases/**", "/api/companies/**", "/api/customers/**").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/products/**", "/api/companies/**", "/api/customers/**").authenticated()

                        // 7. SATIŞ
                        .requestMatchers("/api/sales/**").authenticated()

                        // 8. DİGƏR (Oxumaq)
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()

                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
