package com.attendance.app;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RecordRepository extends JpaRepository<AttendanceRecord,Long> {
    List<AttendanceRecord> findBySessionId(Long id);
    Optional<AttendanceRecord> findBySessionIdAndStudentId(Long sessionId,Long studentId);
}
