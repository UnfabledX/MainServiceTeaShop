package com.leka.teashop.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUserName(String userName);

    boolean existsByUserName(String userName);

    boolean existsByEmail(String userEmail);

    Optional<User> findUserByVerificationToken(String token);

    Optional<User> findUserByPasswordResetToken(String token);

    Optional<User> findUserByEmail(String email);

    @Modifying
    @Query("update User u set u.passwordResetToken = null, u.passwordResetExpires = null "
            + "where u.passwordResetExpires < :now")
    int clearPasswordResetTokensExpiredBefore(LocalDateTime now);
}
