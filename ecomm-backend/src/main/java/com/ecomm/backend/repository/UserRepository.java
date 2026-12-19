package com.ecomm.backend.repository;

import com.ecomm.backend.entity.User;
import com.ecomm.backend.enums.Role;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
  boolean existsByEmail(String email);
  boolean existsByIdAndAccessCode(Long id, Role role);
  Optional<User> findByEmail(String email);
}
