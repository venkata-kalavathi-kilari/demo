package com.example.demo.repository;

import com.example.demo.model.Approval;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApprovalRepository extends JpaRepository<Approval, Long> {
    List<Approval> findAllByRequisitionIdOrderByDecidedAtDesc(Long requisitionId);
    List<Approval> findAllByOrderByDecidedAtDesc();
}
