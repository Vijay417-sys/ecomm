package com.ecomm.backend.repository;

import com.ecomm.backend.entity.Cart;

public interface CartRepository
  extends org.springframework.data.jpa.repository.JpaRepository<Cart, Long>
{
  @org.springframework.data.jpa.repository.Lock(
    jakarta.persistence.LockModeType.PESSIMISTIC_WRITE
  )
  java.util.Optional<Cart> findLockedById(Long id);
}
