-- Online Attendance System — MySQL schema (for the JDBC persistence layer)
-- Usage:
--   mysql -u root -p < schema.sql
-- Then run the app with DB_URL / DB_USER / DB_PASSWORD set (see README.md).

CREATE DATABASE IF NOT EXISTS attendance_db;
USE attendance_db;

CREATE TABLE IF NOT EXISTS students (
    id          VARCHAR(32)  PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    roll_number VARCHAR(32)  NOT NULL,
    username    VARCHAR(64)  NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS users (
    username     VARCHAR(64)  PRIMARY KEY,
    password     VARCHAR(255) NOT NULL,
    role         ENUM('TEACHER', 'STUDENT') NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    student_id   VARCHAR(32)  NULL,
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS attendance (
    student_id      VARCHAR(32) NOT NULL,
    attendance_date DATE        NOT NULL,
    status          ENUM('PRESENT', 'ABSENT', 'LATE') NOT NULL,
    PRIMARY KEY (student_id, attendance_date),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- Demo seed data (same logins as the in-memory mode)
INSERT IGNORE INTO students (id, name, roll_number, username) VALUES
    ('S1', 'Rahul Sharma', '101', 'student1'),
    ('S2', 'Priya Verma',  '102', 'student2'),
    ('S3', 'Aman Khan',    '103', 'student3');

INSERT IGNORE INTO users (username, password, role, display_name, student_id) VALUES
    ('teacher',  'teacher123', 'TEACHER', 'Demo Teacher', NULL),
    ('student1', 'student123', 'STUDENT', 'Rahul Sharma', 'S1'),
    ('student2', 'student123', 'STUDENT', 'Priya Verma',  'S2'),
    ('student3', 'student123', 'STUDENT', 'Aman Khan',    'S3');
