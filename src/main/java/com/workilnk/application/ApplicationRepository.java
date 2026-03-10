package com.workilnk.application;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    List<Application> findByTaskId(Long taskId);
    List<Application> findByWorkerId(Long workerId);

    // ===== ADDED =====
    Optional<Application> findByTaskIdAndWorkerId(Long taskId, Long workerId);
    
    @Query("select a.task.id from Application a where a.worker.id = :workerId")
    List<Long> findTaskIdsByWorkerId(@Param("workerId") Long workerId);

    @Query("select count(a) from Application a where a.task.id = :taskId and a.status not in ('REJECTED', 'WITHDRAWN')")
    int countActiveByTaskId(@Param("taskId") Long taskId);

    @Query("select count(a) from Application a where a.task.id = :taskId")
    int countByTaskId(@Param("taskId") Long taskId);
}
