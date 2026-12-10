package com.disaster.repository;

import com.disaster.models.StockDistribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockDistributionRepository extends JpaRepository<StockDistribution, String> {
    List<StockDistribution> findByWarehouseIdOrderByDistributedAtDesc(String warehouseId);

    List<StockDistribution> findAllByOrderByDistributedAtDesc();
}
