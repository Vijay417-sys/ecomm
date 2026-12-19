package com.ecomm.backend.repository;

import com.ecomm.backend.entity.PasswordReset;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface PasswordResetRepository
  extends JpaRepository<PasswordReset, String>
{
  void deleteAllByUserId(Long id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from PasswordReset r where r.tokenHash = :hash")
  Optional<PasswordReset> findLocked(@Param("hash") String hash);
}
