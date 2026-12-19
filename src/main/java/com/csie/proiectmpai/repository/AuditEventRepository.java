package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    Page<AuditEvent> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    Page<AuditEvent> findByOrderNumberOrderByCreatedAtDescIdDesc(String orderNumber, Pageable pageable);

    Page<AuditEvent> findByEventTypeOrderByCreatedAtDescIdDesc(AuditEventType eventType, Pageable pageable);

    Page<AuditEvent> findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
            String orderNumber, AuditEventType eventType, Pageable pageable);
}
