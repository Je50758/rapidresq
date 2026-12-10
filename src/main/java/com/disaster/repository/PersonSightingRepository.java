package com.disaster.repository;

import com.disaster.models.PersonSighting;
import com.disaster.models.SightingState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PersonSightingRepository extends JpaRepository<PersonSighting, String> {
    List<PersonSighting> findByPersonIdOrderByCreatedAtDesc(String personId);
    List<PersonSighting> findByPersonIdAndStateOrderByCreatedAtDesc(String personId, SightingState state);
}
