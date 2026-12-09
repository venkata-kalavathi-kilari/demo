package com.example.demo.repository;

import com.example.demo.model.RequisitionItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RequisitionItemRepository extends JpaRepository<RequisitionItem, Long> {
    List<RequisitionItem> findAllByRequisitionId(Long requisitionId);
}
