package com.retail.app.controller;

import com.retail.app.dto.ChangePasswordRequest;
import com.retail.app.model.User;
import com.retail.app.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@CrossOrigin("*")
public class UserController {

    private final UserService userService;

    // Bütün işçiləri gətir
    @GetMapping
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    // Yeni işçi yarat
    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody User user) {
        return ResponseEntity.ok(userService.createUser(user));
    }

    // İşçini sil
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok("İşçi silindi");
    }
    @GetMapping("/store-users")
    public ResponseEntity<List<User>> getStoreUsers() {
        return ResponseEntity.ok(userService.getStoreUsers());
    }

    @PutMapping("/{id}/change-password")
    @PreAuthorize("hasRole('ADMIN')") // Yalnız Admin işlədə bilsin
    public ResponseEntity<?> changePassword(@PathVariable Long id, @RequestBody ChangePasswordRequest request) {
        userService.changeUserPasswordByAdmin(id, request.getNewPassword());
        return ResponseEntity.ok("Şifrə uğurla dəyişdirildi!");
    }
}