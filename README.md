# Attendly — Smart Attendance Management System

An original full-stack college project built in Java 17 with Spring Boot, Spring MVC REST APIs, Spring Data JPA/Hibernate, Spring Security and ZXing QR codes. The responsive frontend is bundled with the backend (HTML, CSS and JavaScript), so there is no separate Node.js server or npm installation.

## Run in 2 minutes (Windows / Eclipse)

### Option A — ready-built JAR
1. Install Java 17 or later. Check in CMD: `java -version`.
2. Extract the ZIP. Open the `smart-attendance` folder.
3. Double-click `run-windows.bat`, or open Command Prompt in that folder and run:
   ```bat
   java -jar smart-attendance.jar
   ```
4. Wait for “Attendly ready at http://localhost:8084/”. Open **http://localhost:8084/**.
5. Press Ctrl+C in the console to stop.

### Option B — Eclipse / Spring Tool Suite (source code)
1. Install JDK 17 or later and Eclipse IDE for Enterprise Java Developers (or Spring Tool Suite).
2. Choose **File → Import → Maven → Existing Maven Projects → Next**.
3. Browse to the extracted **smart-attendance/backend** directory (the one containing pom.xml). Select the POM and click Finish.
4. Wait for Maven dependencies to download. If needed, right-click project → Maven → Update Project.
5. Open `src/main/java/com/attendance/app/AttendanceApplication.java`.
6. Right-click → Run As → Java Application (or Spring Boot App).
7. Open **http://localhost:8083/** in your browser.

### Option C — Maven CLI
Install Maven 3.9+ and JDK 17+. In the backend folder:
```sh
mvn clean test
mvn spring-boot:run
# or build and run
mvn clean package
java -jar target/smart-attendance-1.0.0.jar
```
On macOS/Linux the included `run-linux.sh` launches the included JAR.

## Demo logins

| Role | Email | Password |
|---|---|---|
| Admin | admin@attendance.demo | Admin@123 |
| Teacher | teacher@attendance.demo | Teacher@123 |
| Student | student@attendance.demo | Student@123 |

Additional students: student2@attendance.demo through student6@attendance.demo, all with password Student@123. The sample data is created at first run only.

The default H2 file database is created automatically in `data/` relative to the working directory. It persists when the app is restarted. No database credentials, setup or external services are required. Stop the app before moving this folder. To reset the demo, stop the app and remove the local data folder (this deletes all data). Do not use demo credentials with real attendance data.

## Demonstration walkthrough

1. Login as Admin. Open **Users** to add or edit students and teachers. Open **Courses** to create subjects, assign teachers and enroll students.
2. Login as Teacher (use a different browser or private window to keep both sessions). Open **Attendance sessions → New session**. Choose CS101, today's date and a lecture topic.
3. Manual attendance: select PRESENT, LATE, or ABSENT beside each student and click Save changes.
4. QR attendance: leave the test student's status UNMARKED. Click Generate QR, select validity (1–30 minutes), and download the QR image.
5. Login as the test student in another browser. Open **QR check-in**. Upload the QR PNG (on a phone the image input may offer the camera), or enter its displayed code. Attendance is marked PRESENT on confirmation. A repeated or expired code is rejected.
6. Teacher closes the session. All still-unmarked students become ABSENT. A teacher can correct a closed session manually, but cannot reopen QR check-in.
7. Use Reports to filter by course and dates, search a student, view the percentage and export a CSV. Under 75% displays a low-attendance warning. Reports include **closed** sessions; PRESENT and LATE count as attended.

QR check-in uses ZXing to decode photo or upload on the server, not continuous live video scanning. For phone testing, the teacher and student should both reach the same computer over a trusted local network (local firewall may require allowing the port); use `http://<computer-LAN-IP>:8083/` on the phone. Do not expose the local demo to the open internet.

## Optional Neon PostgreSQL database

The included `neon` Spring profile uses environment variables instead of hard-coded passwords. Create a PostgreSQL database in Neon first. In PowerShell, set your own real values **only locally**, then run from the extracted project folder:
```powershell
$env:SPRING_PROFILES_ACTIVE="neon"
$env:DB_URL="jdbc:postgresql://YOUR_NEON_HOST/YOUR_DATABASE?sslmode=require"
$env:DB_USER="YOUR_NEON_USER"
$env:DB_PASSWORD="YOUR_NEON_PASSWORD"
$env:ADMIN_EMAIL="your-admin@example.com"
$env:ADMIN_PASSWORD="YourUniqueStrongPassword"
java -jar smart-attendance.jar
```
Hibernate creates tables on first startup. The first administrator is created using ADMIN_EMAIL and ADMIN_PASSWORD; demo seeding is disabled by default for Neon. To test with dummy data only, set APP_DEMO=true before first startup instead. For Eclipse, configure these environment variables in Run Configurations → Environment. The Neon profile has not been tested against your live tenant because no credentials were supplied.

## Architecture / features

- **Spring MVC REST API:** role-aware course, user, attendance and report endpoints
- **Spring Security:** server-side session authentication, CSRF protection and BCrypt passwords
- **Data JPA:** entities with relationships and uniqueness constraints; transactional manual/QR updates; one attendance record per student per session
- **ZXing:** unique QR tokens, generated PNGs, image decoding, expiry and invalidation
- **Reports:** dashboard counts, percentage, low-attendance indicators, date filters and CSV export
- **H2 + PostgreSQL:** local file database and optional Neon configuration

See docs/API.md and docs/DATABASE.md for architecture and endpoint details.

## GitHub upload

Create an empty GitHub repository. In the extracted project folder:
```sh
git init
git add .
git commit -m "Initial smart attendance project"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPOSITORY.git
git push -u origin main
```
The executable JAR, target directory, local database and environment files are excluded by .gitignore. Never commit actual database passwords, real student records or personal details.

## Limitations and production notes

This is a college/demo project, not a production-ready institution deployment. QR tokens are session-specific and expire, but a student can share a still-valid code or image with another enrolled student. Location, device verification, and biometric identity checks are not implemented. Real deployment should add HTTPS, strong credentials, audit logging, rate limits, managed migrations, backup, access review, and privacy/retention controls. Attendance dates use Asia/Kolkata. Changing an enrollment affects future sessions; historical session rosters are preserved. Course creation and assignment are admin functions; a teacher can manage the assigned course roster. Session-based authentication was chosen instead of JWT to keep the single-app deployment simple and secure by default.
