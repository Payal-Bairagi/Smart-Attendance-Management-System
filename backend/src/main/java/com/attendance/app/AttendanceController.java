package com.attendance.app;

import static com.attendance.app.Dto.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import com.google.zxing.*;
import com.google.zxing.client.j2se.*;
import com.google.zxing.common.HybridBinarizer;

@RestController
@RequestMapping("/api")
@Transactional
public class AttendanceController {
    private final AccountRepository accounts;
    private final CourseRepository courses;
    private final SessionRepository sessions;
    private final RecordRepository records;
    private final PasswordEncoder passwords;
    @org.springframework.beans.factory.annotation.Value("${app.demo}") private boolean demo;
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entityManager;

    public AttendanceController(AccountRepository accounts, CourseRepository courses, SessionRepository sessions,
                                RecordRepository records, PasswordEncoder passwords) {
        this.accounts=accounts; this.courses=courses; this.sessions=sessions; this.records=records; this.passwords=passwords;
    }
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"You do not have access to this resource.");}
    private ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Record not found.");}
    private Account me(Principal p){
        Account a=accounts.findByEmail(p.getName()).orElseThrow(this::denied);
        if(!a.active) throw denied();
        return a;
    }
    private Account account(Long id){return accounts.findById(id).orElseThrow(this::missing);}
    private User user(Account a){return new User(a.id,a.name,a.email,a.role,a.rollNumber,a.active);}
    private void admin(Account a){if(a.role!=Role.ADMIN) throw denied();}
    private void staff(Account a){if(a.role==Role.STUDENT) throw denied();}
    private boolean manages(Account a,Course c){return a.role==Role.ADMIN || (a.role==Role.TEACHER && a.id.equals(c.teacher.id));}
    private boolean sees(Account a,Course c){return manages(a,c)||c.students.stream().anyMatch(s->s.id.equals(a.id));}
    private Course course(Long id){return courses.findById(id).orElseThrow(this::missing);}
    private AttendanceSession session(Long id){return sessions.findById(id).orElseThrow(this::missing);}
    private AttendanceSession lock(Long id){var s=sessions.lockById(id).orElseThrow(this::missing);entityManager.refresh(s,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);return s;}
    private void manage(Account a,Course c){if(!manages(a,c))throw denied();}
    private CourseView view(Course c,Account a){
        return new CourseView(c.id,c.code,c.title,user(c.teacher),a.role==Role.STUDENT?List.of():
            c.students.stream().sorted(Comparator.comparing(s->s.name)).map(this::user).toList());
    }
    private List<AttendanceRecord> roster(AttendanceSession s,Account a){
        var list=records.findBySessionId(s.id);
        return a.role==Role.STUDENT ? list.stream().filter(r->r.student.id.equals(a.id)).toList() : list;
    }
    private boolean visible(Account a,AttendanceSession s) {
        return manages(a,s.course) || (a.role==Role.STUDENT && records.findBySessionIdAndStudentId(s.id,a.id).isPresent());
    }
    private int count(List<AttendanceRecord> rs,Mark m){return (int)rs.stream().filter(r->r.status==m).count();}
    private SessionView view(AttendanceSession s,Account a){
        var rs=roster(s,a);
        return new SessionView(s.id,s.course.id,s.course.code,s.course.title,s.sessionDate,s.topic,s.closed,s.createdAt,s.expiresAt,
            rs.size(),count(rs,Mark.PRESENT),count(rs,Mark.ABSENT),count(rs,Mark.LATE),count(rs,Mark.UNMARKED),
            a.role==Role.STUDENT && !rs.isEmpty()?rs.get(0).status:null);
    }
    private List<AttendanceSession> visibleSessions(Account a){
        return sessions.findAll().stream().filter(s->visible(a,s)).sorted(Comparator.comparing((AttendanceSession s)->s.sessionDate).thenComparing(s->s.id).reversed()).toList();
    }
    private double percent(int present,int late,int total){return total==0?0:Math.round((present+late)*1000.0/total)/10.0;}

    @GetMapping("/auth/config") public Map<String,Boolean> config(){return Map.of("demo",demo);}
    @GetMapping("/auth/csrf") public Map<String,String> csrf(CsrfToken t){return Map.of("token",t.getToken(),"header",t.getHeaderName());}
    @GetMapping("/auth/me") public User current(Principal p){return user(me(p));}
    @PostMapping("/auth/password") public void password(Principal p,@Valid @RequestBody ChangePassword in){
        var a=me(p); if(!passwords.matches(in.currentPassword(),a.passwordHash))throw bad("Current password is incorrect.");
        a.passwordHash=encode(in.newPassword());
    }
    private String encode(String value){
        if(value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw bad("Password must be at most 72 bytes.");
        return passwords.encode(value);
    }
    private String roll(Role role,String n){if(role!=Role.STUDENT)return null;if(n==null||n.isBlank())throw bad("Roll number is required for students.");return n.trim();}
    @GetMapping("/users") public List<User> users(Principal p){admin(me(p));return accounts.findAllByOrderByNameAsc().stream().map(this::user).toList();}
    @PostMapping("/users") public User createUser(Principal p,@Valid @RequestBody CreateUser in){
        admin(me(p));
        var email=in.email().trim().toLowerCase(Locale.ROOT);
        String roll=roll(in.role(),in.rollNumber());
        if(accounts.existsByEmail(email)||(roll!=null&&accounts.existsByRollNumber(roll)))throw bad("Email or roll number already exists.");
        return user(accounts.save(new Account(in.name().trim(),email,encode(in.password()),in.role(),roll)));
    }
    @PutMapping("/users/{id}") public User editUser(Principal p,@PathVariable("id") Long id,@Valid @RequestBody EditUser in){
        var self=me(p);admin(self);var a=account(id);
        if(id.equals(self.id)&&!in.active())throw bad("You cannot deactivate your own account.");
        String roll=roll(a.role,in.rollNumber());
        if(roll!=null&&!Objects.equals(a.rollNumber,roll)&&accounts.existsByRollNumber(roll))throw bad("Roll number already exists.");
        a.rollNumber=roll;a.name=in.name().trim();a.active=in.active();
        if(in.password()!=null&&!in.password().isBlank())a.passwordHash=encode(in.password());
        return user(a);
    }
    @GetMapping("/courses") public List<CourseView> listCourses(Principal p){
        var a=me(p);return courses.findAll().stream().filter(c->sees(a,c)).sorted(Comparator.comparing(c->c.code)).map(c->view(c,a)).toList();
    }
    @PostMapping("/courses") public CourseView createCourse(Principal p,@Valid @RequestBody CourseInput in){
        var a=me(p);admin(a);var teacher=account(in.teacherId());
        if(teacher.role!=Role.TEACHER||!teacher.active)throw bad("Choose an active teacher.");
        var code=in.code().trim().toUpperCase(Locale.ROOT);if(courses.existsByCode(code))throw bad("Course code already exists.");
        return view(courses.save(new Course(code,in.title().trim(),teacher)),a);
    }
    @PostMapping("/courses/{id}/students") public CourseView enroll(Principal p,@PathVariable("id") Long id,@Valid @RequestBody Enrollment in){
        var a=me(p);var c=course(id);manage(a,c);var student=account(in.studentId());
        if(student.role!=Role.STUDENT||!student.active)throw bad("Choose an active student.");
        c.students.add(student);return view(c,a);
    }
    @DeleteMapping("/courses/{id}/students/{studentId}") public CourseView unenroll(Principal p,@PathVariable("id") Long id,@PathVariable("studentId") Long studentId){
        var a=me(p);var c=course(id);manage(a,c);c.students.removeIf(s->s.id.equals(studentId));return view(c,a);
    }
    @GetMapping("/enrollment-options") public List<User> options(Principal p){
        staff(me(p));return accounts.findAllByOrderByNameAsc().stream().filter(a->a.role==Role.STUDENT&&a.active).map(this::user).toList();
    }
    @GetMapping("/sessions") public List<SessionView> listSessions(Principal p){var a=me(p);return visibleSessions(a).stream().map(s->view(s,a)).toList();}
    @PostMapping("/sessions") public SessionView createSession(Principal p,@Valid @RequestBody SessionInput in){
        var a=me(p);var c=course(in.courseId());manage(a,c);
        if(in.date().isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata"))))throw bad("Attendance date cannot be in the future.");
        var active=c.students.stream().filter(s->s.active).toList();
        if(active.isEmpty())throw bad("Enroll at least one active student first.");
        var s=sessions.save(new AttendanceSession(c,in.date(),in.topic().trim()));
        records.saveAll(active.stream().map(student->new AttendanceRecord(s,student)).toList());
        return view(s,a);
    }
    @GetMapping("/sessions/{id}/records") public List<RecordView> listRecords(Principal p,@PathVariable("id") Long id){
        var a=me(p);var s=session(id);if(!visible(a,s))throw denied();
        return roster(s,a).stream().sorted(Comparator.comparing(r->r.student.name))
            .map(r->new RecordView(r.student.id,r.student.name,r.student.rollNumber,r.status,r.source,r.markedAt)).toList();
    }
    @PutMapping("/sessions/{id}/records") public SessionView mark(Principal p,@PathVariable("id") Long id,@Valid @RequestBody MarksInput in){
        var a=me(p);var s=lock(id);manage(a,s.course);
        if(s.closed&&in.marks().stream().anyMatch(m->m.status()==Mark.UNMARKED))throw bad("Closed sessions cannot have unmarked records.");
        var seen=new HashSet<Long>();
        for(var m:in.marks()){
            if(!seen.add(m.studentId()))throw bad("Duplicate student in request.");
            var r=records.findBySessionIdAndStudentId(s.id,m.studentId()).orElseThrow(()->bad("Student is not in this session."));
            if(r.status!=m.status())r.mark(m.status(),"MANUAL");
        }
        return view(s,a);
    }
    @PostMapping("/sessions/{id}/close") public SessionView close(Principal p,@PathVariable("id") Long id){
        var a=me(p);var s=lock(id);manage(a,s.course);
        if(!s.closed){for(var r:records.findBySessionId(s.id))if(r.status==Mark.UNMARKED)r.mark(Mark.ABSENT,"AUTO");s.closed=true;s.qrToken=null;s.expiresAt=null;}
        return view(s,a);
    }
    @PostMapping("/sessions/{id}/qr") public QrView createQr(Principal p,@PathVariable("id") Long id,@Valid @RequestBody QrInput in){
        var a=me(p);var s=lock(id);manage(a,s.course);
        if(s.closed)throw bad("Session is closed.");
        if(!s.sessionDate.equals(LocalDate.now(ZoneId.of("Asia/Kolkata"))))throw bad("QR check-in is available only for today's session.");
        s.qrToken=UUID.randomUUID().toString().replace("-","");s.expiresAt=Instant.now().plusSeconds(in.minutes()*60L);
        try{
            var matrix=new MultiFormatWriter().encode(s.qrToken,BarcodeFormat.QR_CODE,300,300);
            var buffer=new ByteArrayOutputStream();MatrixToImageWriter.writeToStream(matrix,"PNG",buffer);
            return new QrView(s.qrToken,s.expiresAt,"data:image/png;base64,"+Base64.getEncoder().encodeToString(buffer.toByteArray()));
        }catch(Exception e){throw new IllegalStateException("Could not generate QR",e);}
    }
    @PostMapping("/checkin") public SessionView checkin(Principal p,@Valid @RequestBody Checkin in){return doCheckin(me(p),in.token().trim());}
    @PostMapping("/checkin/image") public SessionView checkinImage(Principal p,@RequestParam("image") MultipartFile image){
        var a=me(p); if(a.role!=Role.STUDENT)throw denied();
        if(image.isEmpty()||image.getSize()>5_000_000)throw bad("Choose a QR image up to 5 MB.");
        String token;
        try(var input=ImageIO.createImageInputStream(image.getInputStream())){
            if(input==null)throw bad("Invalid image.");
            var readers=ImageIO.getImageReaders(input);if(!readers.hasNext())throw bad("Unsupported image format.");
            var reader=readers.next();
            try{reader.setInput(input,true,true);if((long)reader.getWidth(0)*reader.getHeight(0)>16_000_000)throw bad("Image is too large. Use a smaller picture.");
                BufferedImage img=reader.read(0);
                token=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(img))),Map.of(DecodeHintType.POSSIBLE_FORMATS,List.of(BarcodeFormat.QR_CODE),DecodeHintType.TRY_HARDER,true)).getText();
            }finally{reader.dispose();}
        }catch(ResponseStatusException e){throw e;}catch(Exception e){throw bad("Could not read QR code. Try a clearer image or enter its code.");}
        return doCheckin(a,token.trim());
    }
    private SessionView doCheckin(Account a,String token){
        if(a.role!=Role.STUDENT)throw denied();
        var found=sessions.findByQrToken(token).orElseThrow(()->bad("Invalid or expired QR code."));
        var s=lock(found.id);
        // Recheck after locking (a new QR or closure may have invalidated the old token).
        if(s.closed||!token.equals(s.qrToken)||s.expiresAt==null||!s.expiresAt.isAfter(Instant.now()))throw bad("Invalid or expired QR code.");
        var r=records.findBySessionIdAndStudentId(s.id,a.id).orElseThrow(()->bad("You are not enrolled in this session."));
        if(r.status==Mark.PRESENT||r.status==Mark.LATE)throw bad("Attendance is already recorded.");
        if(r.status==Mark.ABSENT)throw bad("Teacher has marked attendance manually. Contact the teacher for a correction.");
        r.mark(Mark.PRESENT,"QR");return view(s,a);
    }
    @GetMapping("/reports") public List<Report> reports(Principal p,@RequestParam(name="courseId",required=false) Long courseId,
            @RequestParam(name="from",required=false) LocalDate from,@RequestParam(name="to",required=false) LocalDate to){
        var a=me(p);if(from!=null&&to!=null&&from.isAfter(to))throw bad("Start date must be before end date.");
        Map<String,List<AttendanceRecord>> grouped=new LinkedHashMap<>();
        for(var s:visibleSessions(a)){
            if(!s.closed||(courseId!=null&&!courseId.equals(s.course.id))||(from!=null&&s.sessionDate.isBefore(from))||(to!=null&&s.sessionDate.isAfter(to)))continue;
            for(var r:roster(s,a))grouped.computeIfAbsent(s.course.id+":"+r.student.id,k->new ArrayList<>()).add(r);
        }
        return grouped.values().stream().map(rs->{var r=rs.get(0);var c=r.session.course;int pr=count(rs,Mark.PRESENT),late=count(rs,Mark.LATE),abs=count(rs,Mark.ABSENT);
              return new Report(c.id,c.code,c.title,r.student.id,r.student.name,r.student.rollNumber,rs.size(),pr,late,abs,percent(pr,late,rs.size()));})
              .sorted(Comparator.comparing(Report::courseCode).thenComparing(Report::name)).toList();
    }
    @GetMapping("/dashboard") public Dashboard dashboard(Principal p){
        var a=me(p);var cs=courses.findAll().stream().filter(c->sees(a,c)).toList();var ss=visibleSessions(a);
        var rs=ss.stream().filter(s->s.closed).flatMap(s->roster(s,a).stream()).toList();
        int pr=count(rs,Mark.PRESENT),late=count(rs,Mark.LATE),abs=count(rs,Mark.ABSENT);
        int students=a.role==Role.STUDENT?1:(int)cs.stream().flatMap(c->c.students.stream()).map(s->s.id).distinct().count();
        return new Dashboard(cs.size(),students,ss.size(),(int)ss.stream().filter(s->!s.closed).count(),pr,abs,late,percent(pr,late,rs.size()),ss.stream().limit(5).map(s->view(s,a)).toList());
    }
}
