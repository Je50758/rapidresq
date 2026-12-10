package com.disaster.repository;

import com.disaster.models.UserNotification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserNotificationRepository extends JpaRepository<UserNotification, String> {

    List<UserNotification> findByUsernameOrderByCreatedAtDesc(String username, Pageable pageable);

    List<UserNotification> findByUsernameAndReadFlagFalseOrderByCreatedAtDesc(String username, Pageable pageable);

    long countByUsernameAndReadFlagFalse(String username);

    Optional<UserNotification> findByIdAndUsername(String id, String username);
}
