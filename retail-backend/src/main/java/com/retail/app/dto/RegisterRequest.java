package com.retail.app.dto;

import com.retail.app.model.Store;
import com.retail.app.model.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequest {

    private String fullName;
    private String username;
    private String password;

    // Rol mütləq Enum olmalıdır
    private Role role;

    // --- DÜZƏLİŞ: Long storeId əvəzinə Store obyekti ---
    // Frontend-dən gələn "store: { id: 1 }" JSON-u bura avtomatik oturacaq.
    private Store store;
}