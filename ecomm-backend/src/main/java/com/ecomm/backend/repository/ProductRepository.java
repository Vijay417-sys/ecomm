package com.ecomm.backend.repository;

import com.ecomm.backend.entity.*;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository
  extends
    JpaRepository<Product, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Product>
{
  @org.springframework.data.jpa.repository.Lock(
    jakarta.persistence.LockModeType.PESSIMISTIC_WRITE
  )
  java.util.Optional<Product> findLockedById(Long id);

  List<Product> findByPricePaiseGreaterThanAndPrice(long paise, java.math.BigDecimal price);

  boolean existsBySku(String sku);

  List<Product> findByGroupRef(Category category);
}
