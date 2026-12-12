# KYUCampusGrade (SPC 2401 group assignment)

Distributed grading service with a Java RMI backend and an initial browser interface built with
Spring Boot and Thymeleaf. The RMI `GradeService` supports lecturer and student clients, callback
notifications with leases, request-id based at-most-once `submitMark`, client retry, and failure logging.

Requirements: JDK 25+ and Maven 3.6.3+.

## Build
```bash
./build.sh            # package the application
./build.sh test       # run tests
```

## Run the web app
Start the RMI registry and grade server in separate terminals, then add a mark for lookup:
```bash
./run.sh registry
./run.sh server
./run.sh lecturer submit KYU001 SPC2401 78
```
In another terminal, start the web app:
```bash
mvn spring-boot:run
```
Open `http://localhost:8080/grades` and look up `KYU001` / `SPC2401`.

The web app binds to `127.0.0.1` and has no student sign-in yet. This is only for local testing; do not
expose it to a network or deploy it publicly until authentication and authorization are added.

## Use MySQL for grade storage
The default storage is in-memory. To persist grades in the MySQL schema created by
[`database/mysql-schema.sql`](./database/mysql-schema.sql), set these variables in the PowerShell
window used to start the grade server (never commit or share the password):
```powershell
$env:KYU_STORAGE = "mysql"
$env:KYU_DB_USER = "your-local-mysql-user"
$secure = Read-Host "MySQL password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:KYU_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    mvn "-Dexec.mainClass=ke.ac.kyu.grade.server.ServerMain" exec:java
} finally {
    Remove-Item Env:KYU_DB_PASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
}
```
The connection URL defaults to `jdbc:mysql://127.0.0.1:3306/kyu_campus_grade`; override it with
`KYU_DB_URL` if your local MySQL uses a different address or port. The RMI registry must be running
first. Database credentials are required only by the grade server; the web app continues to call it
through RMI.

## Import a CSV into the MySQL staging table
Workbench's `LOAD DATA LOCAL INFILE` may be blocked by its client security settings. Instead, use the
project importer, which reads the CSV in Java and inserts validated rows into the empty `grade_import`
table without enabling `LOCAL INFILE`:
```powershell
$env:KYU_DB_USER = "your-local-mysql-user"
$secure = Read-Host "MySQL password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:KYU_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    mvn "-Dexec.mainClass=ke.ac.kyu.grade.server.CsvGradeImporter" `
        "-Dexec.args=C:/path/to/fictional_student_grades.csv" exec:java
} finally {
    Remove-Item Env:KYU_DB_PASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
}
```
Do not commit credentials or CSV records. The importer refuses a non-empty staging table, validates
the four expected headers, marks in the 0..100 range, and duplicate student/unit pairs. After import,
review the staged rows before copying them into `students` and `grades`.

## Run the RMI clients (four terminals, from the project root)
Host, ports and timeouts come from `config.properties` or `-D` flags: nothing is hard-coded.
```bash
./run.sh registry                          # 1. RMI registry (port registry.port, default 1099)
./run.sh server                            # 2. exports and binds GradeService (run on the registry host)
./run.sh student listen KYU001 60000       # 3. student 1: subscribe (60 s lease, auto-renewed), prints notifications
./run.sh student listen KYU002 60000       #    student 2 (another terminal)
./run.sh lecturer submit KYU001 SPC2401 78 # 4. lecturer: submit, then publish
./run.sh lecturer submit KYU002 SPC2401 64
./run.sh lecturer publish SPC2401          #    both students print NOTIFICATION
./run.sh student get KYU001 SPC2401        #    read a mark
./run.sh lecturer demo                     #    calls submitMark, getMark, publishMarks
./run.sh student demo KYU003 SPC2401       #    calls subscribe, getMark, unsubscribe
```
Exit codes: 0 ok, 2 application error (e.g. mark 150), 3 network failure after all retries.

Several machines: on the server set `server.hostname=<server IP>`; on the clients set `registry.host=<server IP>`
and (students, for callbacks) `server.hostname=<student IP>`. Open the registry port and let the callback ports through.

## Tests and evidence
```bash
./build.sh test              # run JUnit and Spring MVC tests
./run.sh benchmark 4         # pinned to 1 core -> evidence/benchmark-*.csv (graph: see docs/test-plan.md)
```
`evidence/` holds the test output, per-scenario logs, demo run, benchmark CSVs and graph.
Optional network delay with real `tc`: `sudo tc qdisc add dev lo root netem delay 200ms`, run a client, then
`sudo tc qdisc del dev lo root`.

## Layout
`src/` code and templates, `tests/` JUnit + Spring MVC tests + benchmark, `docs/` report material,
`evidence/` logs and screenshots, `TEAM.md`.

## Design decisions
* **Concurrency (fix for 4.1/4.2):** `ConcurrentHashMap` + `AtomicInteger`; no `synchronized` method; `publishMarks` snapshots subscribers and sends callbacks from a 20-thread pool, so no lock is held during a callback.
* **At-most-once submitMark:** the client creates one UUID per logical call and reuses it on retries; the server keeps a bounded cache of seen ids. `getMark`/`publishMarks`/`unsubscribe` are safe to repeat.
* **Leases:** `subscribe(..., leaseMs)` returns the granted lease; the student client renews at half-life; expired or unreachable subscribers are removed.
* **Assumptions:** marks are 0 to 100; a student is notified only if subscribed and holding a mark in the published unit; `getMark` is not gated on publication (add a `published` set in `GradeServiceImpl` if your lecturer wants that).
