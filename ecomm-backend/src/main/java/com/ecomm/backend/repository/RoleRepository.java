package com.ecomm.backend.repository;

import com.ecomm.backend.entity.AccountRole;
import com.ecomm.backend.enums.Role;

public interface RoleRepository
  extends
    org.springframework.data.jpa.repository.JpaRepository<AccountRole, Role> {}
