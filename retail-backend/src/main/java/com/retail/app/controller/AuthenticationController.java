package com.retail.app.controller;

import com.retail.app.dto.LoginRequest;
import com.retail.app.dto.AuthResponse;
import com.retail.app.dto.RegisterRequest;
import com.retail.app.service.AuthenticationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin("*")
public class AuthenticationController {

    private final AuthenticationService service;

    // GİRİŞ (LOGIN)
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(service.authenticate(request));
    }

    // YENİ İŞÇİ ƏLAVƏ ET (Admin Panel üçün)
    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody RegisterRequest request) {
        service.register(request);
        return ResponseEntity.ok("İstifadəçi uğurla yaradıldı");
    }
}