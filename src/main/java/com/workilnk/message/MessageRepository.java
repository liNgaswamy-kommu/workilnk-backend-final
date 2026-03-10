package com.workilnk.message;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByTaskIdOrderBySentAtAsc(Long taskId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.task.id = :taskId AND m.sender.id <> :userId AND m.read = false")
    int countUnreadForUser(@Param("taskId") Long taskId, @Param("userId") Long userId);

    @Modifying
    @Query("UPDATE Message m SET m.read = true WHERE m.task.id = :taskId AND m.sender.id <> :userId")
    void markReadForUser(@Param("taskId") Long taskId, @Param("userId") Long userId);
}