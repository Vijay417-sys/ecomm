package com.ecomm.backend.repository;

import com.ecomm.backend.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {
  // Resolve the provider identifier without loading any entity state before the order lock.
  @Query("select o.number from ShopOrder o where o.payment.gatewayPayment = ?1")
  Optional<String> numberForPayment(String id);

  List<ShopOrder> findByCustomerIdOrderByIdDesc(Long id);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  Optional<ShopOrder> findLockedByNumber(String number);

  @Query("select o.number from ShopOrder o where o.payment.gatewayOrder = ?1")
  Optional<String> numberForGatewayOrder(String id);
}
