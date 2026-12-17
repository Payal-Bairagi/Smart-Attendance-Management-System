package com.attendance.app;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
public interface SessionRepository extends JpaRepository<AttendanceSession,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AttendanceSession s where s.id=:id")
    Optional<AttendanceSession> lockById(@Param("id") Long id);
    Optional<AttendanceSession> findByQrToken(String token);
}
