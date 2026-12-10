package com.disaster.repository;

import com.disaster.models.SosRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SosRequestRepository extends JpaRepository<SosRequest, String> {
    List<SosRequest> findByUsernameOrderByCreatedAtDesc(String username);
    List<SosRequest> findByStatusNotInOrderByCreatedAtDesc(List<com.disaster.models.SosStatus> statuses);
}
