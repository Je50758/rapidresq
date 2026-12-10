package com.disaster.repository;

import com.disaster.models.ReunificationClaim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReunificationClaimRepository extends JpaRepository<ReunificationClaim, String> {
    List<ReunificationClaim> findByPersonIdOrderByCreatedAtDesc(String personId);
}
