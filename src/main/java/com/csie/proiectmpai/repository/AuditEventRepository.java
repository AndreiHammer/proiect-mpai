package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    List<AuditEvent> findAllByOrderByCreatedAtDescIdDesc();

    List<AuditEvent> findByOrderNumberOrderByCreatedAtDescIdDesc(String orderNumber);

    List<AuditEvent> findByEventTypeOrderByCreatedAtDescIdDesc(AuditEventType eventType);

    List<AuditEvent> findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
            String orderNumber, AuditEventType eventType);
}
