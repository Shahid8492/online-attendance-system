package com.shahid.attendance;

import com.shahid.attendance.Models.AttendanceRecord;
import com.shahid.attendance.Models.Role;
import com.shahid.attendance.Models.Student;
import com.shahid.attendance.Models.User;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Online Attendance System - a small web app served by the JDK's built-in
 * HTTP server (com.sun.net.httpserver), so it runs with only a JDK installed.
 *
 * Roles:
 *   Teacher - log in, add students, mark attendance for a date, view records.
 *   Student - log in, view own attendance history and percentage.
 *
 * Storage: in-memory by default. Set DB_URL / DB_USER / DB_PASSWORD to use
 * the JDBC/MySQL repository instead (see schema.sql and README.md).
 */
public class Main {
    private final AttendanceRepository repo;
    private final Map<String, User> sessions = new ConcurrentHashMap<>();

    public Main(AttendanceRepository repo) {
        this.repo = repo;
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        AttendanceRepository repo;
        String dbUrl = System.getenv("DB_URL");
        if (dbUrl != null && !dbUrl.isBlank()) {
            repo = new DbAttendanceRepository(dbUrl,
                    System.getenv().getOrDefault("DB_USER", "root"),
                    System.getenv().getOrDefault("DB_PASSWORD", ""));
            System.out.println("Using JDBC/MySQL storage: " + dbUrl);
        } else {
            repo = new InMemoryAttendanceRepository();
            System.out.println("Using in-memory storage (set DB_URL/DB_USER/DB_PASSWORD for MySQL).");
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        Main app = new Main(repo);
        server.createContext("/", app::handle);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Online Attendance System running at http://localhost:" + port);
        System.out.println("Demo teacher login: teacher / teacher123");
        System.out.println("Demo student login: student1 / student123");
    }

    // ------------------------------------------------------------------ routing

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            switch (path) {
                case "/", "/index.html" -> serveStatic(ex, "index.html", "text/html; charset=utf-8");
                case "/style.css" -> serveStatic(ex, "style.css", "text/css; charset=utf-8");
                case "/app.js" -> serveStatic(ex, "app.js", "text/javascript; charset=utf-8");
                case "/api/health" -> json(ex, 200, "{\"status\":\"ok\"}");
                case "/api/login" -> { requireMethod(ex, method, "POST"); login(ex); }
                case "/api/logout" -> { requireMethod(ex, method, "POST"); logout(ex); }
                case "/api/students" -> {
                    if (method.equals("GET")) listStudents(ex);
                    else if (method.equals("POST")) addStudent(ex);
                    else json(ex, 405, error("Method not allowed"));
                }
                case "/api/attendance" -> {
                    if (method.equals("GET")) attendanceForDate(ex);
                    else if (method.equals("POST")) markAttendance(ex);
                    else json(ex, 405, error("Method not allowed"));
                }
                case "/api/my-attendance" -> myAttendance(ex);
                default -> json(ex, 404, error("Not found: " + path));
            }
        } catch (IllegalArgumentException e) {
            json(ex, 400, error(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            json(ex, 500, error("Internal server error"));
        }
    }

    // ------------------------------------------------------------------ endpoints

    private void login(HttpExchange ex) throws IOException {
        String body = readBody(ex);
        String username = Json.getString(body, "username");
        String password = Json.getString(body, "password");
        User user = repo.findUser(username == null ? "" : username).orElse(null);
        if (user == null || !user.password().equals(password)) {
            json(ex, 401, error("Invalid username or password"));
            return;
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, user);
        json(ex, 200, "{\"token\":\"" + token + "\",\"role\":\"" + user.role()
                + "\",\"name\":\"" + Json.esc(user.displayName())
                + "\",\"studentId\":" + (user.studentId() == null ? "null" : "\"" + user.studentId() + "\"") + "}");
    }

    private void logout(HttpExchange ex) throws IOException {
        String token = token(ex);
        if (token != null) sessions.remove(token);
        json(ex, 200, "{\"status\":\"logged out\"}");
    }

    private void listStudents(HttpExchange ex) throws IOException {
        if (requireTeacher(ex) == null) return;
        String items = repo.listStudents().stream()
                .map(s -> "{\"id\":\"" + s.id() + "\",\"name\":\"" + Json.esc(s.name())
                        + "\",\"rollNumber\":\"" + Json.esc(s.rollNumber())
                        + "\",\"username\":\"" + Json.esc(s.username()) + "\"}")
                .collect(Collectors.joining(","));
        json(ex, 200, "{\"students\":[" + items + "]}");
    }

    private void addStudent(HttpExchange ex) throws IOException {
        if (requireTeacher(ex) == null) return;
        String body = readBody(ex);
        String name = required(Json.getString(body, "name"), "name");
        String roll = required(Json.getString(body, "rollNumber"), "rollNumber");
        String username = required(Json.getString(body, "username"), "username");
        String password = required(Json.getString(body, "password"), "password");
        Student s = repo.addStudent(name, roll, username, password);
        json(ex, 201, "{\"id\":\"" + s.id() + "\",\"name\":\"" + Json.esc(s.name())
                + "\",\"rollNumber\":\"" + Json.esc(s.rollNumber())
                + "\",\"username\":\"" + Json.esc(s.username()) + "\"}");
    }

    private void markAttendance(HttpExchange ex) throws IOException {
        if (requireTeacher(ex) == null) return;
        String body = readBody(ex);
        String date = required(Json.getString(body, "date"), "date");
        List<String> records = Json.getObjects(body, "records");
        if (records.isEmpty()) throw new IllegalArgumentException("No attendance records provided");
        int count = 0;
        for (String record : records) {
            String studentId = required(Json.getString(record, "studentId"), "studentId");
            String status = required(Json.getString(record, "status"), "status").toUpperCase();
            if (!List.of("PRESENT", "ABSENT", "LATE").contains(status)) {
                throw new IllegalArgumentException("Invalid status: " + status);
            }
            repo.markAttendance(studentId, date, status);
            count++;
        }
        json(ex, 200, "{\"status\":\"saved\",\"date\":\"" + Json.esc(date) + "\",\"count\":" + count + "}");
    }

    private void attendanceForDate(HttpExchange ex) throws IOException {
        if (requireTeacher(ex) == null) return;
        String date = queryParam(ex, "date");
        if (date == null) throw new IllegalArgumentException("date query parameter is required");
        json(ex, 200, "{\"date\":\"" + Json.esc(date) + "\",\"records\":"
                + recordsJson(repo.attendanceForDate(date)) + "}");
    }

    private void myAttendance(HttpExchange ex) throws IOException {
        User user = currentUser(ex);
        if (user == null) { json(ex, 401, error("Login required")); return; }
        if (user.role() != Role.STUDENT) { json(ex, 403, error("Student login required")); return; }
        List<AttendanceRecord> records = repo.attendanceForStudent(user.studentId());
        long present = records.stream().filter(r -> r.status().equals("PRESENT") || r.status().equals("LATE")).count();
        double percentage = records.isEmpty() ? 0 : (present * 100.0 / records.size());
        json(ex, 200, "{\"studentId\":\"" + user.studentId() + "\",\"name\":\"" + Json.esc(user.displayName())
                + "\",\"totalDays\":" + records.size() + ",\"presentDays\":" + present
                + ",\"percentage\":" + String.format("%.1f", percentage)
                + ",\"records\":" + recordsJson(records) + "}");
    }

    // ------------------------------------------------------------------ helpers

    private String recordsJson(List<AttendanceRecord> records) {
        return "[" + records.stream()
                .map(r -> "{\"studentId\":\"" + r.studentId() + "\",\"date\":\"" + r.date()
                        + "\",\"status\":\"" + r.status() + "\"}")
                .collect(Collectors.joining(",")) + "]";
    }

    private String token(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        return (auth != null && auth.startsWith("Bearer ")) ? auth.substring(7) : null;
    }

    private User currentUser(HttpExchange ex) {
        String token = token(ex);
        return token == null ? null : sessions.get(token);
    }

    private User requireTeacher(HttpExchange ex) throws IOException {
        User user = currentUser(ex);
        if (user == null) { json(ex, 401, error("Login required")); return null; }
        if (user.role() != Role.TEACHER) { json(ex, 403, error("Teacher login required")); return null; }
        return user;
    }

    private void requireMethod(HttpExchange ex, String actual, String expected) {
        if (!actual.equals(expected)) throw new IllegalArgumentException("Method not allowed");
    }

    private String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }

    private String queryParam(HttpExchange ex, String name) {
        String query = ex.getRequestURI().getRawQuery();
        if (query == null) return null;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) {
                return URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void serveStatic(HttpExchange ex, String file, String contentType) throws IOException {
        byte[] bytes = null;
        Path devPath = Path.of("src/main/resources/static", file);
        if (Files.exists(devPath)) {
            bytes = Files.readAllBytes(devPath);
        } else {
            try (InputStream in = getClass().getResourceAsStream("/static/" + file)) {
                if (in != null) bytes = in.readAllBytes();
            }
        }
        if (bytes == null) { json(ex, 404, error("Static file not found: " + file)); return; }
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(bytes); }
    }

    private void json(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(bytes); }
    }

    private String error(String message) {
        return "{\"error\":\"" + Json.esc(message) + "\"}";
    }
}
