package com.example.demo.repository;

import com.example.demo.model.ProcurementOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrderRepository extends JpaRepository<ProcurementOrder, Long> {
    List<ProcurementOrder> findByStatus(String status);
}