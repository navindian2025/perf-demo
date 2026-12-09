# perf-demo

Demo to show Tomcat thread pool vs Hikari (DB) connection pool behavior.

## Setup

1. From repo root:
   ```bash
   docker compose up --build
   ```

2. Visit:
   - App proxied via Nginx: http://localhost/pay?id=1
   - App direct (if needed): http://localhost:8080/pay?id=1
   - Health (via Nginx): http://localhost/health
   - Grafana dashboard: http://localhost:3000 (first login: `admin` / `admin`)
   - Prometheus: http://localhost:9090

Grafana is provisioned with a Prometheus data source and a performance dashboard.
The dashboard charts request rate, 95th-percentile latency, Hikari connection
pool usage, busy Tomcat threads, and JVM heap usage. Prometheus scrapes the app's
`/actuator/prometheus` endpoint every 5 seconds. The Grafana and Prometheus ports
are bound to localhost; keep the demo stack local.

To confirm metrics are available, visit http://localhost:8080/actuator/prometheus.
Generate requests with `http://localhost/pay?id=1` or run the JMeter test below
to populate the charts. Allow at least a minute for the latency histogram to
produce a stable percentile.

## JMeter performance test

The JMeter plan at [jmeter/perf-demo.jmx](./jmeter/perf-demo.jmx) repeatedly calls
`GET /pay?id=1` through Nginx (default `http://localhost:80`). It checks for HTTP
200 and a payment response containing `id: 1`. Start the application first, then
open this `.jmx` file in JMeter or run it in non-GUI mode.

The default run uses 20 virtual users, ramps them up over 30 seconds, and runs
for 120 seconds. From the repository root, create a results directory and run:

```powershell
New-Item -ItemType Directory -Force results
jmeter.bat -n -t jmeter\perf-demo.jmx -l results\baseline.jtl -e -o results\baseline-report
```

For repeatable comparisons, override the user count, ramp-up, and duration:

```powershell
jmeter.bat -n -t jmeter\perf-demo.jmx -Jthreads=50 -Jramp=60 -Jduration=300 -l results\load.jtl -e -o results\load-report
jmeter.bat -n -t jmeter\perf-demo.jmx -Jthreads=100 -Jramp=60 -Jduration=300 -l results\stress.jtl -e -o results\stress-report
```

Each report output directory must not already exist. For repeated runs, use new
result/report names or remove only the previous report directory. Adjust `-Jhost`,
`-Jport`, and `-Jprotocol` if JMeter should target a different address; for example,
use `-Jport=8080` to bypass Nginx and call the app directly.

Run JMeter in non-GUI mode for load testing. Keep the JMeter client off the app
host where possible, and treat these runs as controlled tests: the Compose app is
limited to 1 CPU and 512 MB. Record the thread count, ramp-up, duration, pool
settings, and app scale with each result so runs can be compared.

Before a load run, verify the app is reachable:

```powershell
curl.exe http://localhost/health
curl.exe "http://localhost/pay?id=1"
```

### Scale app instances
To demonstrate multiple app instances with nginx balancing:
```bash
docker compose up --build --scale app=3
```
(nginx upstream is configured for service name `app` and will round-robin)

## Demo scenarios 

1. **Baseline**
   - `tomcat.max-threads: 50`
   - `hikari.maximum-pool-size: 5` (the current value in `application.yml`)
   

2. **Starve DB connections**
   - Set `hikari.maximum-pool-size: 5` and rebuild.
   - Run a higher-concurrency JMeter test.
   - Expected: threads will wait for DB connections → latency increases; Hikari wait metrics would show waiting threads.

3. **Starve threads**
   - Set `server.tomcat.max-threads: 10` and `hikari.maximum-pool-size: 50`.
   - Expected: connection pool might be unused; Tomcat reaches thread limit → queued requests.

4. **Match pools**
   - Set both to ~20 and notice improved balance.

## Tips
- Change `Thread.sleep(150)` in `PaymentController` to simulate longer DB/processing wait.
- Use the Grafana dashboard to observe how changing the Tomcat and Hikari pool sizes affects throughput, latency, and queued requests.
- Monitor DB connections: `SELECT count(*) FROM pg_stat_activity;` inside DB to show active connections.

