package com.attendance.app;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name="attendance_sessions", uniqueConstraints=@UniqueConstraint(columnNames="qr_token"))
public class AttendanceSession {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) Course course;
    @Column(nullable=false) LocalDate sessionDate;
    @Column(nullable=false,length=100) String topic;
    @Column(nullable=false) Instant createdAt;
    @Column(nullable=false) boolean closed;
    @Column(name="qr_token",length=100) String qrToken;
    Instant expiresAt;
    protected AttendanceSession() {}
    AttendanceSession(Course course,LocalDate date,String topic) {
        this.course=course;this.sessionDate=date;this.topic=topic;this.createdAt=Instant.now();
    }
}
