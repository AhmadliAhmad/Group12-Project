package com.retail.app.service;

import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.repository.StoreRepository;
import com.retail.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityUtils securityUtils;

    // --- 1. İŞÇİLƏRİN SİYAHISI ---
    public List<User> getAllUsers() {
        User currentUser = securityUtils.getCurrentUser();

        // Əgər Super Admin deyilsə (və ya Baş Ofis deyilsə) -> Yalnız öz mağazasının işçiləri
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        if (!isHeadOfficeOrAdmin) {
            return userRepository.findAllByStoreId(currentUser.getStore().getId());
        }

        // Admin hamısını görür
        return userRepository.findAll();
    }

    // --- 2. YENİ İŞÇİ YARAT ---
    @Transactional
    public User createUser(User user) {
        // 1. DUBLİKAT YOXLANIŞI (500 Xətasının qarşısını alır)
        // QEYD: UserRepository-də findByUsername metodu olmalıdır
        Optional<User> existingUser = userRepository.findByUsername(user.getUsername());
        if (existingUser.isPresent()) {
            throw new RuntimeException("Bu istifadəçi adı (" + user.getUsername() + ") artıq mövcuddur! Başqa ad seçin.");
        }

        // 2. Şifrəni kodlaşdırırıq
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        // 3. MAĞAZA TƏYİNİ
        // Variant A: Frontend-dən Mağaza ID-si gəlib (Məsələn: Admin Müdür yaradır)
        if (user.getStore() != null && user.getStore().getId() != null) {
            Store store = storeRepository.findById(user.getStore().getId())
                    .orElseThrow(() -> new RuntimeException("Seçilən mağaza sistemdə tapılmadı!"));
            user.setStore(store);
        }
        // Variant B: Frontend-dən Mağaza gəlməyib (Məsələn: Müdür Satıcı yaradır)
        else {
            User currentUser = securityUtils.getCurrentUser();

            // Yaradan adamın mağazası varsa, işçini də ora əlavə et
            if (currentUser.getStore() != null) {
                user.setStore(currentUser.getStore());
            }
            // Yaradan adamın mağazası yoxdursa (Admin) və işçi üçün mağaza seçməyibsə -> XƏTA
            // (Yalnız yeni Admin yaradılırsa mağaza boş ola bilər)
            else if (user.getRole() != Role.ADMIN) {
                throw new RuntimeException("Satıcı və ya Müdür yaratmaq üçün mütləq mağaza seçilməlidir!");
            }
        }

        return userRepository.save(user);
    }

    public List<User> getStoreUsers() {
        User currentUser = securityUtils.getCurrentUser();
        if (currentUser.getStore() == null) {
            return new ArrayList<>(); // Mağazası yoxdursa boş qaytar
        }
        // Həmin mağazadakı bütün işçiləri tap
        return userRepository.findAllByStoreId(currentUser.getStore().getId());
    }
    // --- 3. İŞÇİNİ SİL ---
    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new RuntimeException("İşçi tapılmadı");
        }
        userRepository.deleteById(id);
    }

    // --- 4. Tək İşçini Gətir ---
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("İşçi tapılmadı"));
    }
    @Transactional
    public void changeUserPasswordByAdmin(Long userId, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("İstifadəçi tapılmadı!"));

        // Şifrəni kodlaşdırıb yadda saxlayırıq
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}