package com.attendance.app;
import java.time.*;
import java.util.*;
import jakarta.validation.constraints.*;

public class Dto {
    public record User(Long id,String name,String email,Role role,String rollNumber,boolean active){}
    public record CreateUser(@NotBlank @Size(max=100) String name,@NotBlank @Email @Size(max=160) String email,
        @NotBlank @Size(min=8,max=72) String password,@NotNull Role role,@Size(max=40) String rollNumber){}
    public record EditUser(@NotBlank @Size(max=100) String name,@Size(max=40) String rollNumber,
        @Size(min=8,max=72) String password,boolean active){}
    public record ChangePassword(@NotBlank String currentPassword,@NotBlank @Size(min=8,max=72) String newPassword){}
    public record CourseView(Long id,String code,String title,User teacher,List<User> students){}
    public record CourseInput(@NotBlank @Size(max=30) String code,@NotBlank @Size(max=120) String title,@NotNull Long teacherId){}
    public record Enrollment(@NotNull Long studentId){}
    public record SessionView(Long id,Long courseId,String courseCode,String courseTitle,LocalDate date,String topic,
        boolean closed,Instant createdAt,Instant expiresAt,int total,int present,int absent,int late,int unmarked,Mark myStatus){}
    public record SessionInput(@NotNull Long courseId,@NotNull LocalDate date,@NotBlank @Size(max=100) String topic){}
    public record RecordView(Long studentId,String name,String rollNumber,Mark status,String source,Instant markedAt){}
    public record MarkInput(@NotNull Long studentId,@NotNull Mark status){}
    public record MarksInput(@NotNull @Size(min=1,max=1000) List<@NotNull @jakarta.validation.Valid MarkInput> marks){}
    public record QrInput(@Min(1) @Max(30) int minutes){}
    public record QrView(String token,Instant expiresAt,String image){}
    public record Checkin(@NotBlank @Size(max=100) String token){}
    public record Report(Long courseId,String courseCode,String courseTitle,Long studentId,String name,String rollNumber,
        int total,int present,int late,int absent,double percentage){}
    public record Dashboard(int courses,int students,int sessions,int openSessions,int present,int absent,int late,
        double percentage,List<SessionView> recent){}
}
