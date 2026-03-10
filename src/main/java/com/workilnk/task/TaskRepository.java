package com.workilnk.task;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByPostedById(Long userId);

    List<Task> findByPostedByIdAndStatus(Long userId, TaskStatus status);

    List<Task> findByStatusAndPostedBy_IdNot(TaskStatus status, Long userId);

    // Search by category
    List<Task> findByStatusAndCategory(TaskStatus status, TaskCategory category);

    // Search open tasks by category (excluding poster's own)
    List<Task> findByStatusAndCategoryAndPostedBy_IdNot(TaskStatus status, TaskCategory category, Long userId);

    // Advanced search for browse tasks
    @Query("""
        SELECT t FROM Task t WHERE t.status = 'POSTED' AND t.postedBy.id <> :userId
        AND (:category IS NULL OR t.category = :category)
        AND (:location IS NULL OR LOWER(t.toLocation) LIKE LOWER(CONCAT('%',:location,'%')) OR LOWER(t.fromLocation) LIKE LOWER(CONCAT('%',:location,'%')))
        AND (:minBudget IS NULL OR t.maxBudget >= :minBudget)
        AND (:maxBudget IS NULL OR t.minBudget <= :maxBudget)
        AND (:search IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%',:search,'%')) OR LOWER(t.description) LIKE LOWER(CONCAT('%',:search,'%')))
        ORDER BY CASE t.priority WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 WHEN 'LOW' THEN 3 ELSE 4 END ASC
        """)
    List<Task> searchOpenTasks(
        @Param("userId") Long userId,
        @Param("category") TaskCategory category,
        @Param("location") String location,
        @Param("minBudget") java.math.BigDecimal minBudget,
        @Param("maxBudget") java.math.BigDecimal maxBudget,
        @Param("search") String search
    );

    // Poster tasks sorted by priority
    @Query("""
        SELECT t FROM Task t WHERE t.postedBy.id = :userId AND t.status = :status
        ORDER BY CASE t.priority WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 WHEN 'LOW' THEN 3 ELSE 4 END ASC
        """)
    List<Task> findByPostedByIdAndStatusOrderByPriority(@Param("userId") Long userId, @Param("status") TaskStatus status);

    // Deadline alert — tasks ending today/tomorrow
    List<Task> findByStatusAndEndDateBetween(TaskStatus status, java.time.LocalDate from, java.time.LocalDate to);
}