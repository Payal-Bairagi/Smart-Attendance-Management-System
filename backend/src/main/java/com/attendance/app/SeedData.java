package com.attendance.app;

import org.springframework.stereotype.Component;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Component
public class SeedData implements CommandLineRunner {
    private final AccountRepository accounts;private final CourseRepository courses;private final SessionRepository sessions;private final RecordRepository records;private final PasswordEncoder encoder;
    @Value("${app.demo}") boolean demo;
    @Value("${app.admin.email}") String adminEmail;
    @Value("${app.admin.password}") String adminPassword;
    public SeedData(AccountRepository a,CourseRepository c,SessionRepository s,RecordRepository r,PasswordEncoder e){accounts=a;courses=c;sessions=s;records=r;encoder=e;}
    @Override @Transactional public void run(String... args){
        if(accounts.count()>0)return;
        if(!demo){if(adminEmail.isBlank()||adminPassword.length()<8||adminPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalStateException("Set ADMIN_EMAIL and ADMIN_PASSWORD (8+ characters, max 72 bytes) for first start.");
            accounts.save(new Account("Administrator",adminEmail.trim().toLowerCase(Locale.ROOT),encoder.encode(adminPassword),Role.ADMIN,null));return;}
        accounts.save(new Account("Admin","admin@attendance.demo",encoder.encode("Admin@123"),Role.ADMIN,null));
        var t=accounts.save(new Account("Priya Sharma","teacher@attendance.demo",encoder.encode("Teacher@123"),Role.TEACHER,null));
        var students=new ArrayList<Account>();
        String[] names={"Aarav Patil","Ananya Joshi","Rohan Deshmukh","Isha Kulkarni","Kabir Shah","Meera Pawar"};
        for(int i=0;i<names.length;i++)students.add(accounts.save(new Account(names[i],i==0?"student@attendance.demo":"student"+(i+1)+"@attendance.demo",encoder.encode("Student@123"),Role.STUDENT,"STU"+String.format("%03d",i+1))));
        var c=courses.save(new Course("CS101","Java Programming",t));c.students.addAll(students);
        var c2=courses.save(new Course("CS202","Database Management",t));c2.students.addAll(students);
        var today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        for(int day=1;day<=5;day++){
            var s=sessions.save(new AttendanceSession(day%2==0?c2:c,today.minusDays(day),day%2==0?"SQL fundamentals":"Core Java concepts"));s.closed=true;
            for(int i=0;i<students.size();i++){var r=new AttendanceRecord(s,students.get(i));r.mark((i+day)%5==0||i==2&&day%2==1?Mark.ABSENT:(i+day)%7==0?Mark.LATE:Mark.PRESENT,"MANUAL");records.save(r);}
        }
    }
}
