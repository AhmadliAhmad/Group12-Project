package com.retail.app.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // 1. URL və Headeri yoxlayırıq
        final String authHeader = request.getHeader("Authorization");
        System.out.println(">>> SORĞU GƏLDİ: " + request.getRequestURI());

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            System.out.println("--- Token yoxdur və ya 'Bearer' ilə başlamır ---");
            filterChain.doFilter(request, response);
            return;
        }

        try {
            final String jwt = authHeader.substring(7);
            System.out.println("--- Token tapıldı: " + jwt.substring(0, 10) + "..."); // Tokenin baş hissəsi

            // 2. Tokenin içindən istifadəçi adını çıxarırıq
            final String userEmail = jwtService.extractUsername(jwt);
            System.out.println("--- İstifadəçi adı (Tokendən): " + userEmail);

            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                // 3. Bazadan istifadəçini axtarırıq
                UserDetails userDetails = this.userDetailsService.loadUserByUsername(userEmail);
                System.out.println("--- Bazada istifadəçi tapıldı: " + userDetails.getUsername());

                // 4. Tokenin valid olub-olmadığını yoxlayırıq
                if (jwtService.isTokenValid(jwt, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities()
                    );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    System.out.println("+++ UĞURLU: Giriş təsdiqləndi! +++");
                } else {
                    System.out.println("!!! XƏTA: Token etibarsızdır (isTokenValid = false) !!!");
                }
            }
        } catch (Exception e) {
            System.out.println("!!! KRİTİK XƏTA (Filter): " + e.getMessage());
            e.printStackTrace(); // Xətanın tam səbəbi
        }

        filterChain.doFilter(request, response);
    }
}