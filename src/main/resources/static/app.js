// Online Attendance System frontend — talks to the Java server's JSON API.
let session = null; // { token, role, name, studentId }
let studentsCache = [];

const $ = (id) => document.getElementById(id);

async function api(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (session) headers["Authorization"] = "Bearer " + session.token;
  const res = await fetch(path, { ...options, headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || ("Request failed: " + res.status));
  return data;
}

function show(sectionId) {
  for (const id of ["loginSection", "teacherSection", "studentSection"]) {
    $(id).classList.toggle("hidden", id !== sectionId);
  }
  $("userBar").classList.toggle("hidden", !session);
  if (session) $("userInfo").textContent = session.name + " (" + session.role + ")";
}

$("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  $("loginError").textContent = "";
  try {
    session = await api("/api/login", {
      method: "POST",
      body: JSON.stringify({ username: $("loginUsername").value, password: $("loginPassword").value }),
    });
    if (session.role === "TEACHER") {
      show("teacherSection");
      const today = new Date().toISOString().slice(0, 10);
      $("attendanceDate").value = today;
      $("viewDate").value = today;
      await loadStudents();
    } else {
      show("studentSection");
      await loadMyAttendance();
    }
  } catch (err) {
    $("loginError").textContent = err.message;
  }
});

$("logoutBtn").addEventListener("click", async () => {
  try { await api("/api/logout", { method: "POST" }); } catch (_) {}
  session = null;
  show("loginSection");
});

// ---------------- Teacher: add student ----------------
$("addStudentForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    const s = await api("/api/students", {
      method: "POST",
      body: JSON.stringify({
        name: $("newName").value, rollNumber: $("newRoll").value,
        username: $("newUsername").value, password: $("newPassword").value,
      }),
    });
    $("addStudentMsg").textContent = "Added student " + s.name + " (" + s.id + "). They can now log in as " + s.username + ".";
    e.target.reset();
    await loadStudents();
  } catch (err) {
    $("addStudentMsg").textContent = err.message;
  }
});

// ---------------- Teacher: mark attendance ----------------
async function loadStudents() {
  const data = await api("/api/students");
  studentsCache = data.students;
  const tbody = document.querySelector("#markTable tbody");
  tbody.innerHTML = "";
  for (const s of studentsCache) {
    const tr = document.createElement("tr");
    tr.innerHTML = "<td>" + s.rollNumber + "</td><td>" + s.name + "</td>" +
      '<td><select data-student="' + s.id + '">' +
      '<option value="PRESENT">Present</option><option value="ABSENT">Absent</option>' +
      '<option value="LATE">Late</option></select></td>';
    tbody.appendChild(tr);
  }
  $("markTable").classList.remove("hidden");
  $("saveAttendanceBtn").classList.remove("hidden");
}

$("loadStudentsBtn").addEventListener("click", () => loadStudents().catch((e) => ($("markMsg").textContent = e.message)));

$("saveAttendanceBtn").addEventListener("click", async () => {
  const records = [...document.querySelectorAll("#markTable select")].map((sel) => ({
    studentId: sel.dataset.student, status: sel.value,
  }));
  try {
    const data = await api("/api/attendance", {
      method: "POST",
      body: JSON.stringify({ date: $("attendanceDate").value, records }),
    });
    $("markMsg").textContent = "Attendance saved for " + data.date + " (" + data.count + " students).";
  } catch (err) {
    $("markMsg").textContent = err.message;
  }
});

// ---------------- Teacher: view records ----------------
$("viewBtn").addEventListener("click", async () => {
  try {
    if (!studentsCache.length) await loadStudents();
    const names = Object.fromEntries(studentsCache.map((s) => [s.id, s.name]));
    const data = await api("/api/attendance?date=" + encodeURIComponent($("viewDate").value));
    const tbody = document.querySelector("#viewTable tbody");
    tbody.innerHTML = "";
    for (const r of data.records) {
      const tr = document.createElement("tr");
      tr.innerHTML = "<td>" + r.studentId + "</td><td>" + (names[r.studentId] || "") +
        "</td><td>" + r.date + '</td><td class="status-' + r.status + '">' + r.status + "</td>";
      tbody.appendChild(tr);
    }
    $("viewTable").classList.remove("hidden");
    $("viewMsg").textContent = data.records.length ? "" : "No attendance marked for this date yet.";
  } catch (err) {
    $("viewMsg").textContent = err.message;
  }
});

// ---------------- Student: my attendance ----------------
async function loadMyAttendance() {
  const data = await api("/api/my-attendance");
  $("mySummary").textContent =
    "Present " + data.presentDays + " of " + data.totalDays + " days (" + data.percentage + "%)";
  const tbody = document.querySelector("#myTable tbody");
  tbody.innerHTML = "";
  for (const r of data.records) {
    const tr = document.createElement("tr");
    tr.innerHTML = "<td>" + r.date + '</td><td class="status-' + r.status + '">' + r.status + "</td>";
    tbody.appendChild(tr);
  }
}

show("loginSection");
