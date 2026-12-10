# perf-demo

A local Spring Boot, PostgreSQL, Nginx, Prometheus, and Grafana performance demo.
The application demonstrates how **Tomcat request threads** and **Hikari
connection pool** usage affect throughput and latency.

The `/pay?id=1` endpoint:

1. Gets a payment row from PostgreSQL.
2. Borrows a Hikari connection.
3. Holds the Tomcat request thread for a 150 ms simulated processing delay.
4. Returns the payment record as JSON.

## What runs

| Service | Container | URL or port |
| --- | --- | --- |
| Application through Nginx | `app` + `nginx` | http://localhost/pay?id=1 |
| Application directly | `app` | http://localhost:8080/pay?id=1 |
| Health check through Nginx | `nginx` | http://localhost/health |
| Health check directly | `app` | http://localhost:8080/actuator/health |
| Prometheus metrics | `app` | http://localhost:8080/actuator/prometheus |
| Prometheus UI | `prometheus` | http://localhost:9090 |
| Grafana | `grafana` | http://localhost:3000 |
| PostgreSQL | `db` | `localhost:5432` |

PostgreSQL credentials are local demo credentials:

- Database: `perfdb`
- Username: `demo`
- Password: `demo`

Grafana is provisioned with Prometheus and the `perf-demo` dashboard. The first
Grafana login is `admin` / `admin`.

## Windows setup

### Prerequisites

- Docker Desktop for Windows
- WSL 2 enabled for Docker Desktop
- PowerShell
- JMeter only if you want to run the performance test
- JDK 17 and Maven only for running or building the Java app outside Docker

Docker Desktop can be installed with Windows Package Manager:

```powershell
winget install -e --id Docker.DockerDesktop
```

After installation:

1. Restart Windows if the installer requests it.
2. Start **Docker Desktop**.
3. Open **Settings > General** and use the WSL 2 backend if available.
4. Wait until Docker Desktop reports that Docker is running.
5. Open a **new** PowerShell window and verify the command-line tools:

```powershell
docker --version
docker compose version
docker info
```

JMeter can be installed on Windows with:

```powershell
winget install -e --id Apache.JMeter
```

Open a new PowerShell window after installing JMeter and verify:

```powershell
jmeter.bat -v
```

## Start the project

Open PowerShell in the repository root, the folder containing
`docker-compose.yml`, and run:

```powershell
docker compose up --build
```

Keep this terminal open while the demo is running. The first build downloads
dependencies and container images, so it may take several minutes.

For detached/background mode:

```powershell
docker compose up --build -d
docker compose ps
```

To start only the services needed for a subsequent test:

```powershell
docker compose up -d
```

Verify the stack from another PowerShell window:

```powershell
curl.exe http://localhost/health
curl.exe "http://localhost/pay?id=1"
curl.exe http://localhost:8080/actuator/prometheus
```

## Shortcuts and common commands

Run these commands from the repository root.

| Purpose | Command |
| --- | --- |
| Start and build, with logs | `docker compose up --build` |
| Start and build in the background | `docker compose up --build -d` |
| Start existing containers | `docker compose up -d` |
| Show container status | `docker compose ps` |
| Follow all service logs | `docker compose logs -f` |
| Follow app logs only | `docker compose logs -f app` |
| Follow database logs only | `docker compose logs -f db` |
| Rebuild and restart the app only | `docker compose up -d --build app` |
| Restart the app only | `docker compose restart app` |
| Scale the app to 3 instances | `docker compose up -d --build --scale app=3` |
| Stop containers and keep data | `docker compose down` |
| Stop containers and remove demo data | `docker compose down -v` |
| Stop containers and remove images | `docker compose down --rmi local` |
| Remove only stopped containers | `docker compose rm -f` |

Press `Ctrl+C` to stop a foreground `docker compose up --build` run.
Use `docker compose down` for a clean stop after a detached run.

### Scale to multiple app instances

```powershell
docker compose up -d --build --scale app=3
docker compose ps
```

Nginx uses the `app` Docker Compose service as an upstream and load-balances
across its running instances. Restore one application instance with:

```powershell
docker compose up -d --scale app=1
```

## JMeter performance test

The test plan is [jmeter/perf-demo.jmx](./jmeter/perf-demo.jmx). It sends
`GET /pay?id=1` through Nginx and checks for an HTTP 200 response and the
payment response.

Start the application before opening or running JMeter:

```powershell
docker compose up -d --build
docker compose ps
curl.exe "http://localhost/pay?id=1"
```

Create result folders and run the plan from the repository root:

```powershell
New-Item -ItemType Directory -Force results
jmeter.bat -n -t jmeter\perf-demo.jmx -l results\baseline.jtl -e -o results\baseline-report
```

The plan currently contains these default values:

- 100 virtual users
- 1-second ramp time
- 1 loop
- 2-second scheduler duration
- Target: `http://localhost/pay?id=1`

The result report directory must not already exist. For repeated runs, use a
new report name or remove the old report directory only:

```powershell
Remove-Item -Recurse -Force results\baseline-report
```

JMeter can also be opened in GUI mode:

```powershell
jmeter.bat
```

Then open `jmeter\perf-demo.jmx`, change the thread group and HTTP request values
if needed, and run **Start**. Use non-GUI mode for controlled load testing.

For repeatable JMeter comparisons, edit and save the same JMX values for each
run, or update the JMX to use JMeter properties such as `-Jthreads`; the current
JMX file uses literal thread, ramp, duration, and URL values and does not define
those `-J` properties.

Keep JMeter on a separate machine when possible. Record these values for every
comparison:

- Virtual users
- Ramp time
- Duration
- App instance count
- Tomcat thread limit
- Hikari pool size
- Processing delay
- Docker CPU and memory limits

## Tuning the demo

Edit [app/src/main/resources/application.yml](./app/src/main/resources/application.yml),
then rebuild the app:

```powershell
docker compose up -d --build app
```

The defaults are:

```yaml
server:
  tomcat:
    max-threads: 50

spring:
  datasource:
    hikari:
      maximum-pool-size: 5
      minimum-idle: 5
```

To simulate a longer blocking operation, edit `Thread.sleep(150)` in
[app/src/main/java/com/example/demo/PaymentController.java](./app/src/main/java/com/example/demo/PaymentController.java).

### Demo scenarios

1. **Baseline**
   - Tomcat threads: `50`
   - Hikari connections: `5`
   - Run a controlled JMeter test and observe request rate and latency.

2. **Starve database connections**
   - Set `hikari.maximum-pool-size` to `5`.
   - Increase JMeter concurrency.
   - Expected: Hikari acquisition waits grow and latency increases.

3. **Starve Tomcat threads**
   - Set `server.tomcat.max-threads` to `10`.
   - Set `hikari.maximum-pool-size` to `50`.
   - Expected: Tomcat queues or rejects excess work while the DB pool is mostly idle.

4. **Balance the pools**
   - Set both Tomcat threads and Hikari connections to approximately `20`.
   - Compare throughput and latency against the previous scenarios.

Grafana charts HTTP request rate, 95th-percentile latency, Hikari usage,
Tomcat busy threads, and JVM heap usage. Prometheus scrapes the app every 5
seconds, so allow at least one minute for stable percentile data.

## Inspect PostgreSQL

Open a PostgreSQL shell:

```powershell
docker compose exec db psql -U demo -d perfdb
```

Useful SQL:

```sql
SELECT * FROM payments;
SELECT count(*) FROM pg_stat_activity;
SELECT count(*) AS active_connections
FROM pg_stat_activity
WHERE datname = 'perfdb' AND state = 'active';
\q
```

The database data directory is initialized only from
[db/init.sql](./db/init.sql) on the first PostgreSQL volume creation. Use
`docker compose down -v` only when you intentionally want to reset demo data.

## Troubleshooting

### `docker` is not recognized

Docker Desktop or Docker's command-line tools are not on `PATH`. Install Docker
Desktop, restart PowerShell, and run:

```powershell
docker --version
docker compose version
```

### Docker Desktop is running but Compose cannot connect

Start or restart Docker Desktop, then verify:

```powershell
docker info
docker compose ps
```

If the Docker engine is using WSL 2, open Docker Desktop settings and verify that
the WSL 2 engine is enabled. Restart Docker Desktop if the error persists.

### App container is unhealthy or unavailable

Check status and logs:

```powershell
docker compose ps
docker compose logs db
docker compose logs app
docker compose logs nginx
```

Wait for PostgreSQL's health check to pass. Compose configures the app to start
after PostgreSQL is healthy.

### Port already in use

Check whether another process is using one of the demo ports:

```powershell
netstat -ano | findstr ":80 "
netstat -ano | findstr ":3000 "
netstat -ano | findstr ":5432 "
netstat -ano | findstr ":8080 "
netstat -ano | findstr ":9090 "
```

Stop the conflicting process or change the host port in `docker-compose.yml`.
Keep the container-side ports unchanged unless other application configuration
is also updated.

### Grafana dashboard is empty

1. Confirm the app metrics URL: http://localhost:8080/actuator/prometheus
2. Confirm Prometheus targets: http://localhost:9090/targets
3. Generate traffic:

```powershell
1..20 | ForEach-Object { curl.exe "http://localhost/pay?id=1" }
```

4. Wait at least one minute for latency histogram data.

### Reset everything

To stop containers and delete the local database volume and project containers:

```powershell
docker compose down -v
docker compose up --build -d
```

Docker images and the Grafana volume are unaffected unless explicitly removed.
