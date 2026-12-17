package com.attendance.app;
import jakarta.persistence.*;
import java.util.*;

@Entity
@Table(name="courses", uniqueConstraints=@UniqueConstraint(columnNames="code"))
public class Course {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false,length=30) String code;
    @Column(nullable=false,length=120) String title;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) Account teacher;
    @ManyToMany
    @JoinTable(name="course_enrollments",joinColumns=@JoinColumn(name="course_id"),inverseJoinColumns=@JoinColumn(name="student_id"))
    Set<Account> students=new LinkedHashSet<>();
    protected Course() {}
    Course(String code,String title,Account teacher){this.code=code;this.title=title;this.teacher=teacher;}
}
