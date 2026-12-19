package com.shahid.attendance;

import com.shahid.attendance.Models.AttendanceRecord;
import com.shahid.attendance.Models.Role;
import com.shahid.attendance.Models.Student;
import com.shahid.attendance.Models.User;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC/MySQL implementation. Activated only when DB_URL, DB_USER and
 * DB_PASSWORD environment variables are set (see README and schema.sql).
 * Requires the MySQL Connector/J jar on the classpath.
 */
public class DbAttendanceRepository implements AttendanceRepository {
    private final String url;
    private final String user;
    private final String password;

    public DbAttendanceRepository(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    @Override
    public Optional<User> findUser(String username) {
        String sql = "SELECT username, password, role, display_name, student_id FROM users WHERE username = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new User(
                        rs.getString("username"),
                        rs.getString("password"),
                        Role.valueOf(rs.getString("role")),
                        rs.getString("display_name"),
                        rs.getString("student_id")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
    }

    @Override
    public List<Student> listStudents() {
        String sql = "SELECT id, name, roll_number, username FROM students ORDER BY roll_number";
        List<Student> result = new ArrayList<>();
        try (Connection c = connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                result.add(new Student(rs.getString("id"), rs.getString("name"),
                        rs.getString("roll_number"), rs.getString("username")));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
    }

    @Override
    public Student addStudent(String name, String rollNumber, String username, String password) {
        String id = "S" + System.currentTimeMillis();
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO students (id, name, roll_number, username) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, id);
                ps.setString(2, name);
                ps.setString(3, rollNumber);
                ps.setString(4, username);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO users (username, password, role, display_name, student_id) VALUES (?, ?, 'STUDENT', ?, ?)")) {
                ps.setString(1, username);
                ps.setString(2, password);
                ps.setString(3, name);
                ps.setString(4, id);
                ps.executeUpdate();
            }
            c.commit();
            return new Student(id, name, rollNumber, username);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not add student (username may already exist)", e);
        }
    }

    @Override
    public void markAttendance(String studentId, String date, String status) {
        String sql = "INSERT INTO attendance (student_id, attendance_date, status) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE status = VALUES(status)";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setString(2, date);
            ps.setString(3, status);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
    }

    @Override
    public List<AttendanceRecord> attendanceForDate(String date) {
        return queryAttendance(
                "SELECT student_id, attendance_date, status FROM attendance WHERE attendance_date = ? ORDER BY student_id",
                date);
    }

    @Override
    public List<AttendanceRecord> attendanceForStudent(String studentId) {
        return queryAttendance(
                "SELECT student_id, attendance_date, status FROM attendance WHERE student_id = ? ORDER BY attendance_date",
                studentId);
    }

    private List<AttendanceRecord> queryAttendance(String sql, String param) {
        List<AttendanceRecord> result = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AttendanceRecord(rs.getString("student_id"),
                            rs.getString("attendance_date"), rs.getString("status")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Database error", e);
        }
    }
}
