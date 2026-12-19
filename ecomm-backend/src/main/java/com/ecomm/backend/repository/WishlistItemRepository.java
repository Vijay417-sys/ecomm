package com.ecomm.backend.repository;

import com.ecomm.backend.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface WishlistItemRepository
  extends JpaRepository<WishlistItem, Long>
{
  List<WishlistItem> findByWishlistId(Long id);
  Optional<WishlistItem> findByWishlistIdAndProductId(Long u, Long p);
}
