package com.shahid.attendance;

import com.shahid.attendance.Models.AttendanceRecord;
import com.shahid.attendance.Models.Student;
import com.shahid.attendance.Models.User;

import java.util.List;
import java.util.Optional;

/**
 * Persistence abstraction. The in-memory implementation is the default so the
 * project runs anywhere with only a JDK; DbAttendanceRepository provides the
 * JDBC/MySQL implementation used when DB environment variables are set.
 */
public interface AttendanceRepository {
    Optional<User> findUser(String username);

    List<Student> listStudents();

    Student addStudent(String name, String rollNumber, String username, String password);

    /** Insert or update attendance for one student on one date. */
    void markAttendance(String studentId, String date, String status);

    List<AttendanceRecord> attendanceForDate(String date);

    List<AttendanceRecord> attendanceForStudent(String studentId);
}
