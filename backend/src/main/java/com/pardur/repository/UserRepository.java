package com.pardur.repository;

import com.pardur.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {
    java.util.Optional<User> findByMcpTokenHash(String hash);
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
}
