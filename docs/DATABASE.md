# Database design

The following tables are managed by Hibernate:

- accounts: id, name, email (unique), password_hash, role, roll_number (unique, student only), active.
- courses: id, code (unique), title, teacher_id → accounts.
- course_enrollments: course_id → courses, student_id → accounts. Many-to-many.
- attendance_sessions: id, course_id → courses, session_date, topic, created_at, closed, qr_token (unique), expires_at.
- attendance_records: id, session_id → attendance_sessions, student_id → accounts, status, source, marked_at. Unique (session_id, student_id).

Role: ADMIN / TEACHER / STUDENT.
Attendance status: UNMARKED / PRESENT / ABSENT / LATE.
Source: NONE / MANUAL / QR / AUTO.

The session roster is snapshotted when a session is created. One student can be marked once per session, with teacher corrections updating the same row. Closing a session automatically marks any unmarked students absent and invalidates its QR.

Attendance percentage = (PRESENT + LATE) / total closed-session records × 100. Unmarked open sessions are not treated as absences.
