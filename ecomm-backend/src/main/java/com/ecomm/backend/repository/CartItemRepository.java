package com.ecomm.backend.repository;

import com.ecomm.backend.entity.CartItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
  List<CartItem> findByCartId(Long userId);

  List<CartItem> findAllByOrderByAddedAtDesc();

  Optional<CartItem> findByCartIdAndProductId(Long userId, Long productId);
}
