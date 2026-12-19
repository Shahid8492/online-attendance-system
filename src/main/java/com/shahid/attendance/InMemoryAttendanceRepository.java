package com.shahid.attendance;

import com.shahid.attendance.Models.AttendanceRecord;
import com.shahid.attendance.Models.Role;
import com.shahid.attendance.Models.Student;
import com.shahid.attendance.Models.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/** Default repository: seeded demo data held in memory. No database needed. */
public class InMemoryAttendanceRepository implements AttendanceRepository {
    private final Map<String, User> users = new LinkedHashMap<>();
    private final Map<String, Student> students = new LinkedHashMap<>();
    // key: studentId + "|" + date
    private final Map<String, AttendanceRecord> attendance = new LinkedHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(4);

    public InMemoryAttendanceRepository() {
        users.put("teacher", new User("teacher", "teacher123", Role.TEACHER, "Demo Teacher", null));
        seedStudent("S1", "Rahul Sharma", "101", "student1", "student123");
        seedStudent("S2", "Priya Verma", "102", "student2", "student123");
        seedStudent("S3", "Aman Khan", "103", "student3", "student123");
        // A little sample history so dashboards are not empty on first run.
        markAttendance("S1", "2026-12-17", "PRESENT");
        markAttendance("S2", "2026-12-17", "PRESENT");
        markAttendance("S3", "2026-12-17", "ABSENT");
        markAttendance("S1", "2026-12-18", "PRESENT");
        markAttendance("S2", "2026-12-18", "LATE");
        markAttendance("S3", "2026-12-18", "PRESENT");
    }

    private void seedStudent(String id, String name, String roll, String username, String password) {
        students.put(id, new Student(id, name, roll, username));
        users.put(username, new User(username, password, Role.STUDENT, name, id));
    }

    @Override
    public synchronized Optional<User> findUser(String username) {
        return Optional.ofNullable(users.get(username));
    }

    @Override
    public synchronized List<Student> listStudents() {
        return new ArrayList<>(students.values());
    }

    @Override
    public synchronized Student addStudent(String name, String rollNumber, String username, String password) {
        if (users.containsKey(username)) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }
        String id = "S" + nextId.getAndIncrement();
        Student student = new Student(id, name, rollNumber, username);
        students.put(id, student);
        users.put(username, new User(username, password, Role.STUDENT, name, id));
        return student;
    }

    @Override
    public synchronized void markAttendance(String studentId, String date, String status) {
        if (!students.containsKey(studentId)) {
            throw new IllegalArgumentException("Unknown student: " + studentId);
        }
        attendance.put(studentId + "|" + date, new AttendanceRecord(studentId, date, status));
    }

    @Override
    public synchronized List<AttendanceRecord> attendanceForDate(String date) {
        return attendance.values().stream()
                .filter(r -> r.date().equals(date))
                .sorted(Comparator.comparing(AttendanceRecord::studentId))
                .toList();
    }

    @Override
    public synchronized List<AttendanceRecord> attendanceForStudent(String studentId) {
        return attendance.values().stream()
                .filter(r -> r.studentId().equals(studentId))
                .sorted(Comparator.comparing(AttendanceRecord::date))
                .toList();
    }
}
