# Online Attendance System

A role-based web application to record and manage student attendance online,
with separate **teacher** and **student** modules.

Built by **Shahid Azeem**.

## Features

- **Teacher login** — add students (creates their login), mark attendance
  (Present / Absent / Late) for any date, and view attendance records by date.
- **Student login** — view own attendance history, present-day count and
  attendance percentage.
- JSON API with token-based session authentication and role checks.
- Runs anywhere with only a JDK (built-in `com.sun.net.httpserver`, no
  external dependencies). In-memory storage by default, with a real
  JDBC/MySQL persistence layer available via environment variables.

## Tech Stack

- **Java** (JDK 17+) — HTTP server, API, business logic
- **HTML, CSS, JavaScript** — frontend
- **JDBC + MySQL** — optional persistent storage (`DbAttendanceRepository`, `schema.sql`)

## Run It (JDK only, in-memory demo data)

From this folder:

```bash
javac -d out $(find src/main/java -name "*.java")
java -cp out com.shahid.attendance.Main
```

Then open <http://localhost:8080> in your browser.
Use a different port with `PORT=9000 java -cp out com.shahid.attendance.Main`.

### Demo logins

| Role    | Username   | Password     |
|---------|------------|--------------|
| Teacher | `teacher`  | `teacher123` |
| Student | `student1` | `student123` |
| Student | `student2` | `student123` |
| Student | `student3` | `student123` |

Demo flow: log in as teacher → add a student → mark attendance for today →
view records → log out → log in as that student to see the attendance.

## Run With MySQL (JDBC)

1. Create the database and tables:

   ```bash
   mysql -u root -p < schema.sql
   ```

2. Download MySQL Connector/J (the `mysql-connector-j-*.jar`) and run with it
   on the classpath, setting the DB environment variables:

   ```bash
   javac -d out $(find src/main/java -name "*.java")
   DB_URL="jdbc:mysql://localhost:3306/attendance_db" \
   DB_USER="root" DB_PASSWORD="your-password" \
   java -cp "out:mysql-connector-j-8.4.0.jar" com.shahid.attendance.Main
   ```

   When `DB_URL` is set, the app uses `DbAttendanceRepository` (JDBC);
   otherwise it uses the in-memory repository.

## API

| Method | Endpoint                     | Role    | Description                        |
|--------|------------------------------|---------|------------------------------------|
| POST   | `/api/login`                 | any     | Log in, returns session token      |
| POST   | `/api/logout`                | any     | Log out                            |
| GET    | `/api/students`              | teacher | List students                      |
| POST   | `/api/students`              | teacher | Add a student + login              |
| POST   | `/api/attendance`            | teacher | Mark attendance for a date         |
| GET    | `/api/attendance?date=YYYY-MM-DD` | teacher | Records for a date          |
| GET    | `/api/my-attendance`         | student | Own history + percentage           |
| GET    | `/api/health`                | any     | Health check                       |

Authenticated requests send `Authorization: Bearer <token>`.

## Project Structure

```
online-attendance-system/
├── README.md
├── schema.sql                     # MySQL schema + demo seed data
└── src/main/
    ├── java/com/shahid/attendance/
    │   ├── Main.java              # HTTP server, routing, API endpoints
    │   ├── Models.java            # User, Student, AttendanceRecord, Role
    │   ├── AttendanceRepository.java      # persistence interface
    │   ├── InMemoryAttendanceRepository.java  # default demo storage
    │   ├── DbAttendanceRepository.java        # JDBC/MySQL storage
    │   └── Json.java              # minimal JSON helpers
    └── resources/static/
        ├── index.html             # login + teacher/student dashboards
        ├── style.css
        └── app.js                 # frontend logic (fetch API)
```
