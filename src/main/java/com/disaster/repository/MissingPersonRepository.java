package com.disaster.repository;

import com.disaster.models.MissingPerson;
import com.disaster.models.MissingPersonStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MissingPersonRepository extends JpaRepository<MissingPerson, String> {
    List<MissingPerson> findAllByOrderByCreatedAtDesc();
    List<MissingPerson> findByStatusInOrderByCreatedAtDesc(List<MissingPersonStatus> statuses);
}
