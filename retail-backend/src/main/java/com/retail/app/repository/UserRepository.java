package com.retail.app.repository;

import com.retail.app.model.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // 1. Login və Dublikat yoxlanışı üçün istifadə olunur.
    // @EntityGraph: İstifadəçini tapanda "store" məlumatlarını da dərhal yükləyir (Lazy Loading xətasını önləyir)
    @EntityGraph(attributePaths = "store")
    Optional<User> findByUsername(String username);

    // 2. Dublikat yoxlanışı üçün daha sürətli metod (UserService-də bunu da istifadə edə bilərik)
    boolean existsByUsername(String username);

    // 3. Konkret bir mağazanın işçilərini gətirmək üçün
    List<User> findAllByStoreId(Long storeId);
}