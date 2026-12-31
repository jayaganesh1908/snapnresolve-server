package com.snapnresolve.server.complaint;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and saves complaints, and the upvotes table.
 * Methods with @Query have the SQL written out; the others Spring builds from the method name.
 */
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findByReporterIdOrderByCreatedAtDesc(Long reporterId);

    List<Complaint> findByTechnicianId(Long technicianId);

    // open complaints in one building from the last few hours: used for the duplicate check
    @Query("select c from Complaint c where lower(c.building) = lower(:building) "
            + "and c.status <> 'Resolved' and c.createdAt >= :since order by c.createdAt desc")
    List<Complaint> findOpenInBuildingSince(@Param("building") String building,
                                            @Param("since") OffsetDateTime since);

    @Query("select count(c) from Complaint c where c.technicianId = :technicianId and c.status <> 'Resolved'")
    long countOpenForTechnician(@Param("technicianId") Long technicianId);

    // ---------------------------------------------------------------- upvotes

    @Query(value = "select count(*) from upvotes where complaint_id = :complaintId and user_id = :userId",
            nativeQuery = true)
    Long countUpvote(@Param("complaintId") Long complaintId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "insert into upvotes (complaint_id, user_id) values (:complaintId, :userId) on conflict do nothing",
            nativeQuery = true)
    int addUpvote(@Param("complaintId") Long complaintId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from upvotes where complaint_id = :complaintId and user_id = :userId",
            nativeQuery = true)
    int removeUpvote(@Param("complaintId") Long complaintId, @Param("userId") Long userId);

    // count the upvote rows again and save the number on the complaint (priority uses it)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update complaints set upvote_count = "
            + "(select count(*) from upvotes where complaint_id = :complaintId) where id = :complaintId",
            nativeQuery = true)
    int refreshUpvoteCount(@Param("complaintId") Long complaintId);

    // which complaints has this user upvoted? (for "has_upvoted" in the list)
    @Query(value = "select complaint_id from upvotes where user_id = :userId", nativeQuery = true)
    List<Long> findUpvotedComplaintIds(@Param("userId") Long userId);
}
