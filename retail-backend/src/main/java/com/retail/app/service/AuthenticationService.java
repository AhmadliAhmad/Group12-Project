package com.retail.app.service;

import com.retail.app.dto.AuthResponse;
import com.retail.app.dto.LoginRequest;
import com.retail.app.dto.RegisterRequest;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.repository.StoreRepository;
import com.retail.app.repository.UserRepository;
import com.retail.app.security.JwtService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserService userService; // Bizim yazdığımız servis

    // --- 1. QEYDİYYAT (REGISTER) ---
    public AuthResponse register(RegisterRequest request) {
        var user = new User();
        user.setUsername(request.getUsername());
        user.setFullName(request.getFullName());
        user.setPassword(request.getPassword()); // Şifrə UserService-də kodlaşacaq

        if (request.getRole() != null) {
            user.setRole(request.getRole());
        } else {
            user.setRole(Role.SELLER);
        }

        if (request.getStore() != null) {
            user.setStore(request.getStore());
        }

        // UserService çağırılır (Yoxlamalar orada gedir)
        userService.createUser(user);

        var jwtToken = jwtService.generateToken(user);

        // --- DÜZƏLİŞ: Burada da Builder istifadə edirik ---
        return AuthResponse.builder()
                .token(jwtToken)
                .role(user.getRole().name())
                .fullName(user.getFullName())
                .storeId(user.getStore() != null ? user.getStore().getId() : null)
                .storeName(user.getStore() != null ? user.getStore().getName() : null)
                .build();
    }

    // --- 2. GİRİŞ (LOGIN) ---
    public AuthResponse authenticate(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        var user = userRepository.findByUsername(request.getUsername())
                .orElseThrow();
        var jwtToken = jwtService.generateToken(user);

        // Builder pattern (Artıq AuthResponse-da @Builder var deyə işləyəcək)
        return AuthResponse.builder()
                .token(jwtToken)
                .role(user.getRole().name())
                .fullName(user.getFullName())
                .storeId(user.getStore() != null ? user.getStore().getId() : null)
                .storeName(user.getStore() != null ? user.getStore().getName() : null)
                .build();
    }

    // --- 3. STARTUP ADMIN ---
    @PostConstruct
    public void createDefaultAdmin() {
        if (userRepository.findByUsername("admin").isEmpty()) {
            System.out.println("--- DEFAULT ADMIN YARADILIR ---");

            Store mainStore = null;
            if (storeRepository.count() == 0) {
                mainStore = new Store();
                mainStore.setName("Baş Ofis / Anbar");
                mainStore.setAddress("Mərkəz");
                mainStore.setPhone("000-00-00");
                mainStore = storeRepository.save(mainStore);
            } else {
                mainStore = storeRepository.findAll().get(0);
            }

            User admin = new User();
            admin.setUsername("admin");
            admin.setFullName("Baş Admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setRole(Role.ADMIN);
            admin.setStore(mainStore);

            userRepository.save(admin);
            System.out.println("-> Admin yaradıldı.");
        }
    }
}