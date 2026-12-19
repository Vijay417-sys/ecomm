package com.ecomm.backend.repository;

import com.ecomm.backend.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
  Optional<Coupon> findByCode(String code);
}
