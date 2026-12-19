package com.shahid.attendance;

/** Simple domain models for the attendance system. */
public final class Models {
    private Models() {}

    public enum Role { TEACHER, STUDENT }

    public record User(String username, String password, Role role, String displayName, String studentId) {}

    public record Student(String id, String name, String rollNumber, String username) {}

    public record AttendanceRecord(String studentId, String date, String status) {}
}
