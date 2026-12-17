# Verification

The supplied executable was compiled to Java 17 bytecode and run using a Java 21 runtime. The Maven package contains the Spring Boot application and required dependencies.

The API smoke test passed against both an in-memory H2 database and the default persistent H2 file database. It checked:
- Administrator, teacher and student sign-in and logout.
- Anonymous access blocked; student access to user administration blocked.
- Administrator account creation.
- CSRF protection, session creation and teacher manual attendance.
- Student manual writes blocked.
- QR image generation, image decoding and QR check-in.
- Invalidated and duplicate QR codes rejected.
- A student sees only their own session record.
- Closing a session marks remaining unmarked students absent and invalidates QR.
- Teacher correction after closing; dashboard and report endpoints.

To reproduce, start the app with a disposable in-memory database (the test creates demo records):
```sh
java -jar smart-attendance.jar --spring.datasource.url="jdbc:h2:mem:smoke;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
```
In another terminal with Python 3.9+:
```sh
python tests/smoke_test.py
```
The browser UI JavaScript syntax was checked. Automated full browser rendering was unavailable in the test environment, so verify the UI on your own browser using the walkthrough in README.md. Live Neon PostgreSQL was not exercised.
