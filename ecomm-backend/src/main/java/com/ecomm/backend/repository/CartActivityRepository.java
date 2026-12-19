package com.ecomm.backend.repository;

import com.ecomm.backend.entity.CartActivity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartActivityRepository
  extends JpaRepository<CartActivity, Long>
{
  List<CartActivity> findAllByOrderByCreatedAtDesc();
}
