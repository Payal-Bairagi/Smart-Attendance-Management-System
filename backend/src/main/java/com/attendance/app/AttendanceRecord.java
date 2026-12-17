package com.attendance.app;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="attendance_records",uniqueConstraints=@UniqueConstraint(columnNames={"session_id","student_id"}))
public class AttendanceRecord {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="session_id") AttendanceSession session;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="student_id") Account student;
    @Enumerated(EnumType.STRING) @Column(nullable=false) Mark status=Mark.UNMARKED;
    @Column(nullable=false,length=20) String source="NONE";
    Instant markedAt;
    protected AttendanceRecord(){}
    AttendanceRecord(AttendanceSession session,Account student){this.session=session;this.student=student;}
    void mark(Mark mark,String by) {status=mark; source=mark==Mark.UNMARKED?"NONE":by;markedAt=mark==Mark.UNMARKED?null:Instant.now();}
}
