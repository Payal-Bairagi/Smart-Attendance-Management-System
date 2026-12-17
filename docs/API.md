# API overview

All endpoints are under /api. JSON unless otherwise stated. State-changing requests require the CSRF header obtained from GET /auth/csrf. Authentication uses a same-origin JSESSIONID cookie. On login the CSRF token is refreshed.

| Method | Path | Access / function |
|---|---|---|
| GET | /auth/csrf | Public, token and header name |
| POST | /auth/login | Public, form-urlencoded email/password |
| GET | /auth/me | Signed-in user |
| POST | /auth/logout | Signed-in user |
| POST | /auth/password | Change own password |
| GET, POST | /users | Admin: list/create accounts |
| PUT | /users/{id} | Admin: edit name, active status, roll, optional password |
| GET | /courses | Courses visible to user |
| POST | /courses | Admin: create course |
| GET | /enrollment-options | Staff: active student candidates |
| POST | /courses/{id}/students | Assigned teacher/admin: enroll student |
| DELETE | /courses/{id}/students/{studentId} | Assigned teacher/admin: remove enrollment |
| GET | /sessions | Visible sessions |
| POST | /sessions | Assigned teacher/admin: create session and snapshot roster |
| GET | /sessions/{id}/records | Staff or enrolled student (own record only) |
| PUT | /sessions/{id}/records | Assigned teacher/admin: manual marks |
| POST | /sessions/{id}/qr | Assigned teacher/admin: generate timed QR |
| POST | /sessions/{id}/close | Assigned teacher/admin: close session |
| POST | /checkin | Student: submit QR token |
| POST | /checkin/image | Student: multipart image, max 5MB |
| GET | /dashboard | Role-specific attendance overview |
| GET | /reports?courseId=&from=&to= | Role-specific completed-session reports |

Example create session:
```json
{"courseId":1,"date":"2026-12-17","topic":"Java collections"}
```
Use the current day for QR check-in. Example manual mark:
```json
{"marks":[{"studentId":3,"status":"PRESENT"}]}
```
Generate QR: `{"minutes":5}`. Check-in: `{"token":"<generated-token>"}`.
