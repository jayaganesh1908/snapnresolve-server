package com.snapnresolve.server.complaint;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {

    List<StatusHistory> findByComplaintIdOrderByCreatedAtAscIdAsc(Long complaintId);
}
