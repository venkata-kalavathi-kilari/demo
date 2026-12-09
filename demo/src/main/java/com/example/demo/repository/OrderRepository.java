package com.example.demo.repository;

import com.example.demo.model.ProcurementOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<ProcurementOrder, Long> {
    List<ProcurementOrder> findByStatus(String status);
    Optional<ProcurementOrder> findByRequisitionNumber(String requisitionNumber);
    List<ProcurementOrder> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
    boolean existsBySupplierId(Long supplierId);
}