package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.User;

public interface UserRepository extends org.springframework.data.jpa.repository.JpaRepository<User, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<User> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id=:id")
    java.util.Optional<User> lockCheckoutOwner(@org.springframework.data.repository.query.Param("id") Long id);
    java.util.Optional<User> findByUsername(String username);
    java.util.Optional<User> findByEmail(String email);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.email=:email")
    java.util.Optional<User> lockByEmail(@org.springframework.data.repository.query.Param("email") String email);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    java.util.List<User> findByPhoneIn(java.util.Collection<String> phones);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE User u SET u.loyaltyPoints=COALESCE(u.loyaltyPoints,0)+:points WHERE u.id=:id")
    int addPoints(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("points") int points);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE User u SET u.loyaltyPoints=CASE WHEN u.loyaltyPoints>:points THEN u.loyaltyPoints-:points ELSE 0 END WHERE u.id=:id")
    int subtractPointsFloor(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("points") int points);
    java.util.List<User> findByRole(String role);
}
