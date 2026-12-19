package com.ecomm.backend.repository;

import com.ecomm.backend.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface InventoryTransactionRepository
  extends JpaRepository<InventoryTransaction, Long> {}
