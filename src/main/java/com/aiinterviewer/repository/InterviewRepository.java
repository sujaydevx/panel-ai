package com.aiinterviewer.repository;

import com.aiinterviewer.entity.Interview;
import com.aiinterviewer.entity.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, UUID> {

    /** Find all interviews by status, ordered newest first. */
    List<Interview> findByStatusOrderByCreatedAtDesc(InterviewStatus status);
}
