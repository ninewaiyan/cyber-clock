# CyberClock

**A portable, drop-in Security Operations Center (SOC) world clock and server observability console — one WAR for JBoss EAP, WebLogic, Tomcat, Jetty, GlassFish, Payara and other Jakarta EE 9.1+ servers.**

CyberClock gives SRE and platform teams a realistic, stateless workload for build, deployment, health probing, memory/host observation, version tracking, undeployment and redeployment testing. It requires **no database, no JDBC, no datasource, no JNDI, no queue, no vendor descriptor and no external services** — copy the WAR into a Jakarta EE 9.1+ server and open it.

| | |
|---|---|
| **Application** | CyberClock — `CYBERCLOCK v1.0.0` |
| **Build** | Maven WAR, build number `#1` |
| **Artifacts** | `target/sample.war` and `target/cyberclock.war` (identical content) |
| **Portability baseline** | Jakarta EE 9.1+ / Jakarta Servlet 5.0+ (runs unchanged on Servlet 5.0 and 6.0 containers) |
| **Bytecode / runtime** | Java 17 (target server must run on Java 17 or newer) |
| **Verified containers** | JBoss EAP 8.1, Apache Tomcat 10.0.27, Apache Tomcat 10.1.34, Eclipse Jetty 11.0.26 |
| **Expected additional containers** | Oracle WebLogic 14c+ (Servlet 5.0+), WildFly 27+, GlassFish 6.1+/7, Payara 6+, Open Liberty (Jakarta EE 9/10 features), Undertow |
| **Runtime dependencies** | Zero third-party libraries; Servlet API is `provided` |
| **Local run** | `./scripts/run-local.sh` — downloads lightweight embedded Jetty 11 once and runs the WAR |
| **Frontend** | HTML5, CSS3, vanilla JavaScript, self-hosted fonts; no CDN |
| **Data stores** | None |

---

## Screenshots

| Overview — live clock wall, server + host resources | Overview — 12-hour clock format |
|---|---|
| ![CyberClock overview](docs/screenshots/overview.jpg) | ![CyberClock overview in 12-hour format](docs/screenshots/overview-12h.jpg) |

| World Clock — local zone highlighted, 24H/12H toggle | Server Status — JVM, physical memory, CPU and disk space |
|---|---|
| ![CyberClock world clock wall](docs/screenshots/world-clock.jpg) | ![CyberClock server status](docs/screenshots/server-status.jpg) |

| System Information — full platform and host record | Setup — configuration, zones, API map |
|---|---|
| ![CyberClock system information](docs/screenshots/system-info.jpg) | ![CyberClock setup](docs/screenshots/setup.jpg) |

---

## 1. Highlights

### Portable by design

- **One WAR, any Jakarta EE 9.1+ server.** Compiled against Servlet 5.0 (`jakarta.servlet`), packaged with a Servlet 5.0 descriptor. Servlet 5.0 and 6.0 containers accept it unchanged.
- **No vendor descriptors:** no `jboss-web.xml`, no `jboss-deployment-structure.xml`, no `weblogic.xml`, no `glassfish-web.xml`, no Tomcat context XML.
- **No external configuration:** no datasource, JNDI entry, JMS queue, properties file or JVM flag is required. Context root is simply the WAR filename (`sample.war → /sample`, `cyberclock.war → /cyberclock`).
- **Vendor-neutral backend:** only `jakarta.servlet-api` is referenced (`provided`). There is no `WEB-INF/lib` in the WAR and no JBoss-only import.
- **Config is optional:** `CYBERCLOCK_ENV` / `-Dcyberclock.environment` only customises the environment label. The app runs with defaults.

### World Clock wall

- Eight clocks tick together every second: **Yangon, Singapore, Bangkok, Tokyo, Dubai, London, New York, Sydney**, plus a **UTC reference clock**.
- Each clock shows hours, minutes, seconds, full date, UTC offset, timezone abbreviation and IANA zone.
- **24-hour / 12-hour toggle** on every clock wall:
  - `24H` shows `15:04:10`.
  - `12H` shows `3:04:10 PM` (AM/PM indicator added; UTC spotlight automatically resizes to fit).
  - Both clock walls and the Setup timezone table stay in sync; the preference is remembered per browser via `localStorage` (`cyberclock.clockFormat`).
- **Local timezone detection** with `Intl.DateTimeFormat().resolvedOptions().timeZone`. The matching clock gets a neon-green border, glowing left rail and `LOCAL TIMEZONE` badge.
- **Local spotlight** at the top always shows the visitor's own detected zone. If it is not one of the eight hubs, only the spotlight is highlighted — no hub is falsely marked.
- **Automatic DST:** offsets come from browser IANA tzdata through `Intl`; abbreviations switch automatically (`EST ↔ EDT`, `GMT ↔ BST`, `AEST ↔ AEDT`).
- Handles common IANA aliases such as `Asia/Rangoon → Asia/Yangon` and `Asia/Calcutta → Asia/Kolkata`.

### Server Status — JVM + host + disk

All values are real and sampled on each refresh:

- **Application availability** from `/api/health`.
- **Application server product, version and vendor** detected from the container (see [Platform detection](#4-platform-detection--server-tracing)).
- Application server uptime, JVM start time and application uptime.
- Java version, vendor, runtime name, JVM name/version/vendor, Servlet specification.
- Operating system name/version, architecture, available processors, system load average.
- **JVM heap** usage gauge (used/committed/max/percent) and **non-heap** usage.
- **Host physical memory** (used/free/total/percent) and **swap space**.
- **System CPU load**, **JVM process CPU load**, **JVM process CPU time** and **host uptime**.
- **Disk space** for mounted filesystems, one row per mount (mount point, filesystem type, storage badge — physical disk / virtual disk / NAS-network / host share — backing device or remote export, used/available/total, usage bar, percent).
- **Server date and time** in UTC plus the equivalent local time.
- Auto-refresh every 15 seconds (pauses in hidden tabs) and manual refresh controls.

### System Information page

- Application name, `CYBERCLOCK v1.0.0`, semantic version, build number, build timestamp (UTC and local), description, environment, server mode, artifact, group ID, context path, packaging, Java bytecode target, Jakarta EE baseline.
- Server product, server version, server vendor, raw container info, Servlet spec, Java/JVM details.
- OS details, **host resources** (physical memory, swap, CPU, host uptime, filesystem count) and **mounted disk space**.
- Heap/non-heap memory, server uptime, application uptime and both start timestamps.
- Collapsible raw `/api/info` JSON viewer and **Copy JSON** button.

### Setup page

- Application configuration, timezone settings (including 24H/12H), detected local zone.
- **Supported timezones table** with live browser-computed time, abbreviation, UTC offset and local-zone highlight, kept in sync with the 24H/12H toggle.
- Environment information: server version/vendor/mode, Java/JVM, OS, physical memory, swap, root disk, CPU load, host uptime.
- Backend endpoint map with direct links.
- Generic deployment quickstart (build → copy WAR → verify health) and a note about lightweight local Jetty.

### About CyberClock

- Product purpose, feature overview, request-path architecture, compatibility stack and design notes.

---

## 2. Compatibility matrix

The application is compiled for **Java 17** and the **Jakarta EE 9.1 / Servlet 5.0** namespace. Servlet 5.0 containers and Servlet 6.0 containers accept the same WAR.

| Server | Servlet / namespace | Status |
|---|---|---|
| **JBoss EAP 8.1** | Servlet 6.0 / `jakarta.servlet` | **Verified** — deployed via `standalone/deployments/`, UI + API + host/disk telemetry checked |
| **Apache Tomcat 10.0.27** | Servlet 5.0 / `jakarta.servlet` | **Verified** — dropped `sample.war` into `webapps/`, served at `/sample` |
| **Apache Tomcat 10.1.34** | Servlet 6.0 / `jakarta.servlet` | **Verified** — dropped `sample.war` into `webapps/`, served at `/sample` |
| **Eclipse Jetty 11.0.26** | Servlet 5.0 / `jakarta.servlet` | **Verified** — via `scripts/run-local.sh` (embedded Jetty Runner) |
| **Oracle WebLogic Server 14c / 14.1.1+** | Servlet 5.0+ / `jakarta.servlet` | **Expected** — WAR follows Jakarta EE 9.1 baseline; WebLogic detection unit-tested (`Oracle WebLogic Server <version>`, vendor `Oracle`) |
| WildFly 27+ | Servlet 5.0/6.0 / `jakarta.servlet` | Expected — same Jakarta baseline as EAP |
| GlassFish 6.1+/7, Payara 6+ | Servlet 5.0/6.0 / `jakarta.servlet` | Expected — detection unit-tested |
| Open Liberty (Jakarta EE 9/10 features) | Servlet 5.0/6.0 / `jakarta.servlet` | Expected |
| Undertow standalone | Servlet 5.0+ / `jakarta.servlet` | Detection unit-tested |
| **Oracle WebLogic 12.2.1.x** | Servlet 4.0 / `javax.servlet` | **Not compatible with this artifact** — requires a Java EE 8 `javax` build |
| Tomcat 9.x, JBoss EAP 7.x, WebSphere 9 (traditional) | Servlet 4.0 / `javax.servlet` | **Not compatible with this artifact** — requires a Java EE 8 `javax` build |

**Why one WAR cannot cover both groups:** Jakarta EE 9 renamed the package from `javax.servlet.*` to `jakarta.servlet.*`. JBoss EAP 8.1 and WebLogic 14c+ only provide `jakarta.servlet`; WebLogic 12c, Tomcat 9 and EAP 7 only provide `javax.servlet`. A single compiled WAR cannot target both namespaces. CyberClock therefore uses the **lowest common modern baseline** — Jakarta EE 9.1 / Servlet 5.0 — so the same artifact runs on Jakarta EE 9.1 and 10 containers without recompiling.

If you specifically need WebLogic 12c / Tomcat 9 / EAP 7 with JDK 8–11, a separate legacy `javax.servlet` build is required.

---

## 3. Build, artifacts and local run

### Prerequisites for building

- JDK 17 (`JAVA_HOME` set or auto-discovered)
- Maven 3.9+ (or `./scripts/build.sh` auto-discovery)
- `curl` for the optional lightweight local runner

### Build

```bash
mvn clean package
# or
./scripts/build.sh
```

Outputs:

| File | Deployment name → context root |
|---|---|
| `target/sample.war` | `sample.war` → `/sample/` |
| `target/cyberclock.war` | `cyberclock.war` → `/cyberclock/` |

Both files are identical. The WAR contains:

- `WEB-INF/classes/cyberclock.properties` — filtered build metadata
- `WEB-INF/classes/com/cyberclock/...` — models, services, controllers, utilities
- `WEB-INF/web.xml` — Servlet 5.0 descriptor (display name + welcome file)
- `index.html`, `assets/css`, `assets/js`, `assets/fonts`, `assets/img`
- **No `WEB-INF/lib`**

Useful build options:

```bash
mvn -DskipTests clean package          # skip tests
mvn clean package -Dbuild.number=2     # override build number for one build
mvn -Dwar.name=sample clean package    # build only target/sample.war
mvn -Dwar.name=custom clean package    # target/custom.war -> /custom
```

Version, build number and display name have one source of truth in `pom.xml`:

```xml
<version>1.0.0</version>
...
<build.number>1</build.number>
<cyberclock.displayName>CYBERCLOCK</cyberclock.displayName>
<maven.build.timestamp.format>yyyy-MM-dd'T'HH:mm:ss'Z'</maven.build.timestamp.format>
```

### Lightweight local run (no app-server install)

```bash
./scripts/run-local.sh
```

- Downloads **Jetty Runner 11.0.26** (17 MB, Jakarta EE 9 / Servlet 5.0) once into `.tools/` (gitignored) if missing, then runs the WAR exactly as a container would.
- First run needs network access to Maven Central; afterwards the JAR is cached locally.
- Defaults: `127.0.0.1:8080`, WAR `target/cyberclock.war`, context `/cyberclock`.
- If the WAR is missing, the script builds it first.

Examples:

```bash
./scripts/run-local.sh --port 8081
# UI      http://127.0.0.1:8081/cyberclock/
# Health  http://127.0.0.1:8081/cyberclock/api/health

./scripts/run-local.sh --port 8081 --war target/sample.war
# Context is derived from the WAR name:
# UI      http://127.0.0.1:8081/sample/

./scripts/run-local.sh --port 8081 --war target/sample.war --build   # rebuild first
./scripts/run-local.sh --help                                        # all options
```

Press `Ctrl+C` to stop, or from another terminal run `./scripts/stop.sh --local` (default `./scripts/stop.sh` stops both local Jetty and any setup-managed JBoss EAP). The local run reports the real container identity, e.g. `Eclipse Jetty 11.0.26`, servlet `5.0`, `serverMode: jetty`.

---

## 4. Platform detection & server tracing

`ServerPlatformDetector` resolves product, version and vendor from the container itself. No server name or version is hard-coded in the frontend; the UI displays what the backend reports.

| Server | How it is detected | Example `/api/info` result |
|---|---|---|
| JBoss EAP | `$JBOSS_HOME/version.txt` first, then `ServletContext.getServerInfo()` | `JBoss EAP 8.1` / version `8.1` / vendor `Red Hat` |
| WildFly | `WildFly/x.y` or `WildFly Server x.y` container info | `WildFly 27.0.1.Final` / `WildFly Community` |
| Oracle WebLogic | `WebLogic Server x.y...` container info | `Oracle WebLogic Server 14.1.1.0.0` / version `14.1.1.0.0` / vendor `Oracle` |
| Apache Tomcat | `Apache Tomcat/x.y` container info | `Apache Tomcat 10.1.34` / version `10.1.34` / vendor `Apache Software Foundation` |
| Eclipse Jetty | `jetty/x.y` container info | `Eclipse Jetty 11.0.26` / version `11.0.26` / vendor `Eclipse Foundation` |
| GlassFish | `GlassFish Server ... x.y` container info | `GlassFish 7.0.0` / `Eclipse Foundation` |
| Payara | `Payara Server x.y` container info | `Payara Server 6.2024.4` / `Payara Services` |
| Open Liberty / WebSphere | `Open Liberty/x.y` or `WebSphere ...` info | `Open Liberty 24.0.0.11` / `IBM WebSphere Application Server ...` |
| Undertow | `Undertow/x.y` info | `Undertow 2.3.18.Final` / `Red Hat` |
| Unknown container | Raw `getServerInfo()` is preserved | product = raw string, version/vendor = `unknown` |

`deployment.serverMode` is resolved as:

- `managed-domain` or `standalone` on JBoss EAP / WildFly when the standard JBoss system properties are present.
- `weblogic`, `tomcat`, `jetty`, `glassfish`, `liberty`, `wildfly`, `undertow` or `servlet-container` for other Jakarta containers.

The frontend binds `runtime.serverProduct`, `runtime.serverVersion`, `runtime.serverVendor` and `runtime.serverInfo` on Overview, Server Status, System Information, Setup and About.

### What is exposed and what is not

Exposed: application/server/JVM/OS/host metrics, mount points and filesystem types, optional environment label.  
Not exposed: credentials, JNDI values, environment dumps, JVM input arguments, application install paths or hostnames.

### Host and disk collection details

- **Physical memory / swap:** optional `com.sun.management.OperatingSystemMXBean` methods, read via reflection so the WAR stays portable across JVMs. If a JVM or a security policy blocks them, values are `-1` and the UI shows `N/A` / `Unavailable` / `Not configured`.
- **CPU load / process CPU:** system load average from `OperatingSystemMXBean`; system CPU load, JVM process CPU load and process CPU time from the optional extended bean. `N/A` is shown when unavailable (for example JVM process CPU metrics may be blocked inside a hardened container).
- **Host uptime:** Linux `/proc/uptime`; `N/A` on other platforms.
- **Disk space:** Linux reads `/proc/mounts` and reports root, real block-device mounts, network shares (NFS, CIFS/SMB, SSHFS, Ceph, GlusterFS, rclone, …) and VM host shares (WSL 9p/Windows drives); pseudo filesystems (`proc`, `sysfs`, `tmpfs`, `cgroup*`, `devpts`) and WSL-internal helper mounts are skipped; root is listed first; up to 12 filesystems. Each entry includes the backing `source`, a `storageType` (`physical`, `virtual`, `network`, `host` or `local`) and the kernel-reported disk `model`. Other platforms fall back to `File.listRoots()`.
- Host, server and application values are refreshed together every 15 seconds.

---

## 5. REST API

| Method | Path | Purpose | Caching |
|---|---|---|---|
| `GET` | `/sample/api/health` (or `/cyberclock/api/health`) | Liveness/availability, version, build number, timestamp, uptime | `no-store` |
| `GET` | `/sample/api/info` | Application, deployment, server/Java/JVM, OS, host, disk, memory and uptime | `no-store` |
| `GET` | `/sample/api/zones` | Supported timezone catalog and timezone engine settings | `no-store` |
| `GET` | `/sample/health` | Alias of `/api/health` | `no-store` |
| `GET` | `/sample/` | Static SOC console (hash views) | `no-cache` |

All paths are relative to the context root chosen by the WAR filename. The UI derives every endpoint path from the current deployment, so the same WAR works at `/sample`, `/cyberclock`, a custom name or `/`.

### `GET /api/health` — sample

```json
{
  "status": "UP",
  "available": true,
  "service": "CyberClock",
  "version": "1.0.0",
  "buildNumber": "1",
  "timestamp": "2026-12-23T06:57:35Z",
  "uptimeSeconds": 14
}
```

### `GET /api/info` — sample (abbreviated)

```json
{
  "status": "UP",
  "available": true,
  "timestamp": "2026-12-23T06:57:35Z",
  "application": {
    "name": "CyberClock",
    "version": "1.0.0",
    "displayVersion": "CYBERCLOCK v1.0.0",
    "buildNumber": "1",
    "buildTimestamp": "2026-12-23T06:57:22Z",
    "description": "A Security Operations Center themed world clock and runtime observability console for Jakarta EE 9.1+ application servers. Stateless, database-free, and dependency-free.",
    "javaTarget": "17",
    "jakartaEe": "9.1+"
  },
  "deployment": {
    "environment": "standalone",
    "serverMode": "standalone",
    "contextPath": "/cyberclock",
    "artifact": "cyberclock.war",
    "groupId": "com.cyberclock",
    "packaging": "war"
  },
  "runtime": {
    "serverProduct": "JBoss EAP 8.1",
    "serverVersion": "8.1",
    "serverVendor": "Red Hat",
    "serverInfo": "JBoss EAP 8.1 (WildFly Core 27.1.0.Final-redhat-00010) - 2.3.18.SP1-redhat-00001",
    "javaVersion": "17.0.21.1",
    "javaVendor": "Eclipse Adoptium",
    "javaRuntimeName": "OpenJDK Runtime Environment",
    "jvmName": "OpenJDK 64-Bit Server VM",
    "jvmVersion": "17.0.21.1+2",
    "jvmVendor": "Eclipse Adoptium",
    "servletVersion": "6.0"
  },
  "operatingSystem": {
    "name": "Linux",
    "version": "6.18.58.1-microsoft-standard-WSL2",
    "architecture": "amd64",
    "availableProcessors": 4,
    "systemLoadAverage": 0.65
  },
  "host": {
    "physicalMemoryTotalBytes": 8330461184,
    "physicalMemoryFreeBytes": 4631576576,
    "physicalMemoryUsedBytes": 3573493760,
    "physicalMemoryUsagePercent": 42.9,
    "swapTotalBytes": -1,
    "swapFreeBytes": -1,
    "swapUsedBytes": -1,
    "swapUsagePercent": -1.0,
    "systemCpuLoadPercent": 7.1,
    "processCpuLoadPercent": -1.0,
    "processCpuTimeMillis": -1,
    "hostUptimeSeconds": 13182,
    "disks": [
      {
        "mountPoint": "/",
        "fileSystem": "ext4",
        "source": "/dev/sde",
        "storageType": "virtual",
        "model": "Virtual Disk",
        "totalBytes": 1081101176832,
        "freeBytes": 1072042778624,
        "usableBytes": 1017050423296,
        "usedBytes": 9058398208,
        "usagePercent": 0.8
      }
    ]
  },
  "memory": {
    "heapUsedBytes": 731906832,
    "heapCommittedBytes": 1367343104,
    "heapMaxBytes": 1367343104,
    "heapUsagePercent": 53.5,
    "nonHeapUsedBytes": 156600000,
    "nonHeapCommittedBytes": 160000000,
    "nonHeapMaxBytes": -1,
    "nonHeapUsagePercent": 97.8
  },
  "uptime": {
    "serverUptimeSeconds": 3600,
    "serverStartedAt": "2026-12-23T06:10:47Z",
    "applicationUptimeSeconds": 3200,
    "applicationStartedAt": "2026-12-23T06:16:24Z"
  }
}
```

Notes:

- `-1` / negative percentages mean the JVM or OS did not expose that metric; the UI shows `N/A`, `Unavailable` or `Not configured`.
- `nonHeapUsagePercent` uses `max` when the pool has a limit; otherwise it is measured against committed memory (so it commonly approaches 100%). Non-heap uses a neutral cyan bar, not a red warning.
- `environment` defaults to `standalone` / `managed-domain` on JBoss EAP/WildFly, or `local` elsewhere. It is only a label; override with `CYBERCLOCK_ENV=production` or `-Dcyberclock.environment=production` if desired.
- Disk detection on Tomcat and Jetty reported the same real `/` filesystem with 0.8% usage; on servlet 5.0 containers the runtime `servletVersion` was `5.0`, on Servlet 6.0 containers it was `6.0`.

### `GET /api/zones` — sample (abbreviated)

```json
{
  "reference": "UTC",
  "updateIntervalSeconds": 1,
  "localDetection": "Intl.DateTimeFormat().resolvedOptions().timeZone",
  "daylightSaving": "Automatic (IANA tzdata via Intl)",
  "count": 8,
  "zones": [
    {
      "zoneId": "Asia/Yangon",
      "city": "Yangon",
      "country": "Myanmar",
      "code": "YGN",
      "region": "Myanmar Time",
      "standardAbbreviation": "MMT",
      "daylightAbbreviation": "MMT"
    },
    {
      "zoneId": "Europe/London",
      "city": "London",
      "country": "United Kingdom",
      "code": "LON",
      "region": "United Kingdom Time",
      "standardAbbreviation": "GMT",
      "daylightAbbreviation": "BST"
    }
  ]
}
```

Zone order: `Asia/Yangon`, `Asia/Singapore`, `Asia/Bangkok`, `Asia/Tokyo`, `Asia/Dubai`, `Europe/London`, `America/New_York`, `Australia/Sydney`.

---

## 6. Zero-config drop-in deployment

Copy the WAR; no other configuration is required. The context root equals the WAR filename without `.war`:

| File in deployment directory | URL |
|---|---|
| `sample.war` | `http://host:port/sample/` |
| `cyberclock.war` | `http://host:port/cyberclock/` |
| `ROOT.war` | `http://host:port/` |
| `my-test.war` | `http://host:port/my-test/` |

### JBoss EAP 8.1 (standalone)

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export JBOSS_HOME=/opt/jboss/jboss-eap-8.1
"$JBOSS_HOME/bin/standalone.sh" -b 0.0.0.0       # or your systemd service

cp target/sample.war "$JBOSS_HOME/standalone/deployments/"
tail -f "$JBOSS_HOME/standalone/log/server.log"   # WFLYSRV0010: Deployed "sample.war"
```

Open `http://<host>:8080/sample/`. Alternatively use `jboss-cli.sh`:

```bash
"$JBOSS_HOME/bin/jboss-cli.sh" --connect --command="deploy --force target/sample.war"
```

Managed domain: `deploy --force --server-groups=<group> target/sample.war`.

### Apache Tomcat 10.0.x / 10.1.x

```bash
# JAVA_HOME must point to JDK 17
cp target/sample.war "$CATALINA_BASE/webapps/"
# Tomcat auto-deploys it: http://localhost:8080/sample/
```

Verified with Tomcat 10.0.27 (Servlet 5.0) and Tomcat 10.1.34 (Servlet 6.0): `sample.war` produced `/sample/`, `serverProduct` was detected as `Apache Tomcat 10.x.y`, and all APIs, host metrics, clocks and 24H/12H toggles worked without errors. Tomcat 9 is **not** compatible with this Jakarta artifact.

### Oracle WebLogic Server 14c / 14.1.1+ (Jakarta EE 9.1+)

No `weblogic.xml` or deployment plan is needed. With a Java 17 WebLogic domain:

- **Admin Console:** Deployments → Install → select `sample.war` → choose the target server/cluster → Next/Finish → Activate Changes.
- **WLST:**
  ```python
  connect('weblogic', '<password>', 't3://admin-host:7001')
  deploy(appName='cyberclock', path='/path/to/sample.war', targets='AdminServer')
  ```
- **weblogic.Deployer:**
  ```bash
  java -cp "$WL_HOME/server/lib/weblogic.jar" weblogic.Deployer \
    -adminurl t3://admin-host:7001 -username weblogic -password '<password>' \
    -deploy -name cyberclock -source /path/to/sample.war -targets AdminServer
  ```

Open `http://<host>:7001/sample/` (port depends on your managed server). WebLogic detection is implemented and unit-tested against the `WebLogic Server <version>` container string (`Oracle WebLogic Server <version>`, vendor `Oracle`); the live WebLogic run was not available in this workspace. **WebLogic 12.2.1.x uses `javax.servlet` and cannot run this Jakarta WAR.**

### Eclipse Jetty 11+ / Jetty Runner

```bash
java -jar jetty-runner-11.0.26.jar --port 8080 --path /sample target/sample.war
# or simply:
./scripts/run-local.sh --port 8081 --war target/sample.war
```

Open `http://localhost:8080/sample/`. Verified with Jetty 11.0.26 (Servlet 5.0). Jetty 12 with the EE9 or EE10 deployment module also satisfies the Servlet 5.0+ baseline.

### GlassFish / Payara

```bash
asadmin deploy --contextroot sample /path/to/sample.war
# http://localhost:8080/sample/
```

### Open Liberty / WildFly / other Jakarta EE 9.1+ servers

Copy/drop `sample.war` through the server's standard deployment mechanism (deployment directory, Admin Console or CLI). No extra configuration is needed.

### Local one-command helper (this workspace, JBoss EAP)

```bash
./scripts/setup.sh
# Builds, starts JBoss EAP if not already listening on 127.0.0.1:8080,
# deploys cyberclock.war, and verifies the deployment.
```

Optional: `WAR_NAME=sample.war ./scripts/setup.sh --skip-build` deploys the same WAR as `sample.war`, served at `/sample/`.

---

## 7. Clock format & timezone settings

| Setting | Behaviour |
|---|---|
| Default format | 24-hour (`HH:mm:ss`) |
| 12-hour option | `h:mm:ss AM/PM`; toggle with **24H / 12H** on the Overview or World Clock wall |
| Synchronisation | Toggling updates every clock wall, the UTC spotlight and the Setup timezone table instantly |
| Persistence | Stored in `localStorage` under `cyberclock.clockFormat`; restored on reload |
| Reference clock | UTC (`UTC+00:00`) |
| Hub clocks | Yangon, Singapore, Bangkok, Tokyo, Dubai, London, New York, Sydney |
| Tick interval | Every second, aligned to the browser second boundary |
| Local detection | `Intl.DateTimeFormat().resolvedOptions().timeZone` |
| Daylight saving | Automatic through browser IANA tzdata (`Intl`) |
| Abbreviations | Catalog standard/daylight abbreviation selected by offset comparison |
| Common aliases | `Asia/Rangoon → Asia/Yangon`, `Asia/Calcutta → Asia/Kolkata`, `Asia/Saigon → Asia/Ho_Chi_Minh`, `Europe/Kiev → Europe/Kyiv`, `Etc/UTC → UTC` |
| Unknown hash route | Falls back to `#/overview` |

---

## 8. Security headers

`SecurityHeadersFilter` adds these headers to every response, including error dispatches:

```
Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Referrer-Policy: no-referrer
Permissions-Policy: camera=(), microphone=(), geolocation=(), payment=(), usb=(), magnetometer=(), gyroscope=(), accelerometer=()
Cross-Origin-Opener-Policy: same-origin
Cross-Origin-Resource-Policy: same-origin
Cache-Control: no-store            (for /api/* and /health*)
Cache-Control: no-cache            (for the console and static assets)
Strict-Transport-Security: max-age=31536000; includeSubDomains   (only when the request is HTTPS)
```

The strict CSP is why the frontend uses external stylesheets/scripts only, has no inline event handlers or inline styles, and self-hosts its fonts. No third-party resource is loaded.

Authentication is intentionally not included. If you expose the console beyond a lab or trusted network, add TLS, authentication and network controls at your reverse proxy or server.

---

## 9. Scripts reference

| Script | Purpose |
|---|---|
| `scripts/build.sh` | Resolve JDK 17/Maven, run tests, build `target/cyberclock.war` + `target/sample.war` |
| `scripts/run-local.sh` | Run the WAR on lightweight embedded Jetty 11 (auto-downloaded once) |
| `scripts/setup.sh` | Build + start JBoss EAP if needed + deploy + verify (JBoss EAP helper) |
| `scripts/deploy.sh` | Copy `target/cyberclock.war` to JBoss EAP `standalone/deployments/`, wait for `.deployed`, verify |
| `scripts/verify.sh` | Verify UI, static assets, `/api/health`, `/api/info` (including host/disk fields), `/api/zones`, and security headers |
| `scripts/undeploy.sh` | Remove only `cyberclock.war` from JBoss EAP; server keeps running |
| `scripts/stop.sh` | Stop local CyberClock servers started by this repo: embedded Jetty (`run-local.sh`) and/or JBoss EAP (`setup.sh`), with PID + command-line checks (`--local` / `--jboss` to target one) |

### Script environment variables

| Variable | Default | Used by / meaning |
|---|---|---|
| `JAVA_HOME` | Auto-detected JDK 17 | Build, scripts and local runner |
| `MVN` | Auto-detected `mvn` | Build |
| `JBOSS_HOME` | Auto-detected EAP 8.1 | JBoss helper scripts |
| `JBOSS_HOST` / `JBOSS_HTTP_PORT` | `127.0.0.1` / `8080` | Verification URLs |
| `JBOSS_BIND` | `127.0.0.1` | Bind address passed to `standalone.sh` by `setup.sh` |
| `WAR_NAME` | `cyberclock.war` | Deployed filename / context root; `ROOT.war` deploys at `/` |
| `PORT` / `HOST` | `8080` / `127.0.0.1` | `run-local.sh` |
| `JETTY_RUNNER_VERSION` | `11.0.26` | `run-local.sh` |
| `JBOSS_START_TIMEOUT` / `DEPLOY_TIMEOUT` | `120` / `90` | JBoss helper timeouts |
| `CYBERCLOCK_ENV` or `-Dcyberclock.environment` | auto (`standalone`/`local`) | Optional display label in `deployment.environment` |

---

## 10. Verify the deployment

### Automated verification (JBoss helper)

```bash
./scripts/verify.sh
```

Expected:

```
[OK]  UI             200  http://127.0.0.1:8080/cyberclock/
[OK]  Static assets  200  css, js and favicon reachable
[OK]  GET /api/health 200  status UP / version 1.0.0
[OK]  GET /api/info   200  JBoss EAP 8.1 / Java 17.0.21.1
[OK]  GET /api/zones  200  8 timezones + UTC reference
[OK]  Security        7/7 headers present; CSP frame-ancestors + no-store cache verified
Verification passed
```

### Manual verification (any container)

```bash
BASE=http://localhost:8080/sample

curl -fsS "$BASE/api/health"
curl -fsS "$BASE/health"
curl -fsS "$BASE/api/info" > /tmp/info.json
curl -fsS "$BASE/api/zones"
curl -sSI "$BASE/" | sed -n '1,25p'

# Server identity + host/disk fields
grep -E '"serverProduct"|"serverVersion"|"serverVendor"|"servletVersion"|"physicalMemory|"swapTotalBytes"|"mountPoint"|"usagePercent"' /tmp/info.json
```

PowerShell equivalent:

```powershell
Invoke-RestMethod http://localhost:8080/sample/api/health
Invoke-RestMethod http://localhost:8080/sample/api/info
```

### In the browser

1. **Overview** shows `CYBERCLOCK v1.0.0`, availability `UP`, the detected server product, JVM heap, application uptime, the clock matrix, runtime snapshot, API map and a **Host Resources** panel (physical memory, root disk, CPU/load).
2. **World Clock:** eight clocks tick every second; local zone is highlighted; UTC reference is cyan; the **24H / 12H** toggle changes all clocks and persists.
3. **Server Status:** banner `APPLICATION AVAILABLE`; JVM memory gauge; server date/time; **Host Memory** (physical RAM, swap); **CPU & Host Load**; **Disk Space** list; platform details with server version and vendor.
4. **System Information:** `CYBERCLOCK v1.0.0`, build, detected server version/vendor, Java/JVM, OS, host resources, disk list; Copy JSON and raw response details work.
5. **Setup:** app config, timezone settings, environment info, endpoints, 8-row live timezone table, generic quickstart.
6. Resize to mobile: sidebar becomes a drawer; all pages remain free of horizontal overflow; 12H mode fits.

### Server log markers (JBoss EAP)

```bash
grep -E 'WFLYSRV0010|WFLYUT0021|CyberClock|cyberclock|sample.war' "$JBOSS_HOME/standalone/log/server.log" | tail -20
```

Look for `Registered web context`, `Deployed "sample.war"` (or `cyberclock.war`) and the `CYBERCLOCK v1.0.0 (build #1) initialized` log line from `ApplicationLifecycleListener`.

---

## 11. Oracle Linux 9.9 + JBoss EAP 8.1 runbook

### Host preparation

```bash
sudo dnf install -y java-17-openjdk-devel maven unzip curl

sudo mkdir -p /opt/jboss
sudo unzip /path/to/jboss-eap-8.1.0.zip -d /opt/jboss
sudo chown -R jboss:jboss /opt/jboss/jboss-eap-8.1

export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export JBOSS_HOME=/opt/jboss/jboss-eap-8.1
export PATH="$JAVA_HOME/bin:$PATH"

java -version           # expect 17.x
mvn -version            # expect Maven 3.9.x
cat "$JBOSS_HOME/version.txt"
# Red Hat JBoss Enterprise Application Platform - Version 8.1
```

### Build, deploy, verify

```bash
mvn clean package
# -> target/sample.war and target/cyberclock.war

# Start EAP as the jboss service user (or via your systemd unit)
sudo -iu jboss "$JBOSS_HOME/bin/standalone.sh" -b 0.0.0.0

# Deploy (pick any filename)
cp target/sample.war "$JBOSS_HOME/standalone/deployments/"
tail -f "$JBOSS_HOME/standalone/log/server.log"
```

Or use the helper scripts:

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export JBOSS_HOME=/opt/jboss/jboss-eap-8.1
./scripts/setup.sh
```

Open the firewall if remote access is needed:

```bash
sudo firewall-cmd --permanent --add-port=8080/tcp
sudo firewall-cmd --reload
```

> `setup.sh` defaults to binding JBoss EAP to `127.0.0.1`. To expose it directly, set `JBOSS_BIND=0.0.0.0` (or use your standard standalone/systemd configuration).

### Verify, redeploy, rollback, undeploy, stop

```bash
./scripts/verify.sh
curl -fsS http://localhost:8080/sample/api/health

# Redeploy (manual or helper)
cp target/sample.war "$JBOSS_HOME/standalone/deployments/"
# or: ./scripts/deploy.sh
# or: "$JBOSS_HOME/bin/jboss-cli.sh" --connect --command="deploy --force target/sample.war"

# Rollback: the app is stateless, so deploy the previous known-good WAR
cp target/sample.war /opt/releases/sample-1.0.0-build1.war
./scripts/deploy.sh --war /opt/releases/sample-1.0.0-build1.war

# Undeploy only this WAR (EAP keeps running)
./scripts/undeploy.sh
# or: rm -f "$JBOSS_HOME/standalone/deployments/sample.war"

# Stop the server
./scripts/stop.sh                                   # if started by setup.sh
# or: "$JBOSS_HOME/bin/jboss-cli.sh" --connect --command=:shutdown
```

---

## 12. Troubleshooting

| Symptom | Check / fix |
|---|---|
| `404` after copying the WAR | Wait for the server to finish deploying and check its log. The URL matches the WAR filename: `sample.war → /sample/`, `cyberclock.war → /cyberclock/`, `ROOT.war → /`. Include the trailing slash. |
| `UnsupportedClassVersionError` (class file version 61) | The server is running Java older than 17. CyberClock is compiled for Java 17; point the server at JDK 17. |
| `ClassNotFoundException: jakarta.servlet.*` or `NoClassDefFoundError` on WebLogic 12c / Tomcat 9 / EAP 7 | Those are Java EE 8 (`javax.servlet`) servers. This artifact targets Jakarta EE 9.1+; use WebLogic 14c+, Tomcat 10+, JBoss EAP 8+, or build a separate legacy `javax` variant. |
| WebLogic deployment rejected with schema/namespace errors | Confirm the domain is a Jakarta EE 9.1+ (14c or later) domain with Servlet 5.0+ and JDK 17; do not deploy to a 12.2.1 domain. |
| `scripts/setup.sh` cannot find JDK / Maven / JBoss | Set `JAVA_HOME`, `MVN`, `JBOSS_HOME` explicitly. `run-local.sh` only needs `JAVA_HOME` and `curl` first time. |
| `run-local.sh` cannot download Jetty Runner | First run needs network access to Maven Central. Download `jetty-runner-11.0.26.jar` manually into `.tools/` or deploy the WAR to your installed server. |
| `run-local.sh` port 8080 already in use | Another server (for example JBoss EAP started by `setup.sh`) is using 8080. Use `./scripts/run-local.sh --port 8081`. |
| Clock section says "Loading world clocks…" | `/api/zones` did not respond. Check the server log and `curl -fsS http://host:port/<context>/api/zones`. Click Retry. |
| Alert "Some backend endpoints did not respond" | One of `/api/health`, `/api/info`, `/api/zones` failed; direct requests/proxy rules/logs will show which. The UI keeps the latest telemetry and shows `SYSTEM DEGRADED`. |
| Local zone not highlighted | Confirm the browser timezone: `Intl.DateTimeFormat().resolvedOptions().timeZone`. If it is not one of the eight hubs, the green highlight is on the local spotlight card, not a hub card. |
| 12H didn't stick after reload | `localStorage` may be blocked in private windows; the toggle still works for the current page session. |
| Physical memory / swap / process CPU shows `N/A` or `Unavailable` | The JVM or a security policy did not expose that optional platform MXBean metric. Physical memory/swap come from `com.sun.management.OperatingSystemMXBean`; some hardened environments block JVM process CPU time. System CPU load and JVM heap remain available. |
| Disk Space says unavailable or shows only `/` | Detection uses `/proc/mounts` on Linux and `File.listRoots()` elsewhere. Pseudo filesystems are intentionally skipped. If no mounts are readable, only the fallback root or an empty message is shown. |
| Non-heap memory is near 100% | With no configured non-heap maximum, usage is calculated against committed memory and naturally runs high. It is shown with a neutral cyan bar, not a warning. |
| Non-JBoss server shows `serverMode: local` / `servlet-container` and `environment: local` | Expected. The environment label defaults to `local` outside JBoss EAP/WildFly; set `CYBERCLOCK_ENV=production` or `-Dcyberclock.environment=production` if you want a different label. |
| Server name appears raw (product = container info, version/vendor = `unknown`) | The container's `getServerInfo()` did not match the built-in vendor patterns; the raw value is still displayed truthfully. Add a detection pattern in `ServerPlatformDetector` if needed. |
| Copy buttons do nothing | Clipboard requires `localhost` or HTTPS and browser permission; a legacy `execCommand` fallback is included. Select the text manually if both are blocked. |
| Copied command `<your-server-deploy-dir>` fails | That placeholder is intentional. Substitute the deployment path for your server (JBoss EAP `standalone/deployments`, Tomcat `webapps`, WebLogic deployment mechanism, etc.). |
| EAP helper times out | Inspect `.run/jboss-standalone.log`; increase `JBOSS_START_TIMEOUT=240`; verify `$JBOSS_HOME/bin/standalone.sh` starts manually with the same `JAVA_HOME`. |
| Old JBoss version values cached after upgrade | Ensure the previous deployment is replaced; force with `jboss-cli.sh --connect --command="deploy --force target/sample.war"` and hard-refresh the browser. |

Useful diagnostics:

```bash
# JBoss EAP
"$JBOSS_HOME/bin/jboss-cli.sh" --connect --command="deployment-info"
tail -n 100 "$JBOSS_HOME/standalone/log/server.log"

# Any container
curl -fsS http://localhost:8080/sample/api/health
curl -fsS http://localhost:8080/sample/api/info | python3 -m json.tool | head -80
ss -ltnp | grep -E '8080|8081|9990'
```

---

## 13. Architecture and project layout

```
Browser — SOC console (HTML5 / CSS3 / vanilla JS)
 ├─ World clock engine: Intl timezones, DST, local detection, 24H/12H
 ├─ API polling every 15 s: /api/health, /api/info, /api/zones
 └─ Hash router: #/overview #/world-clock #/server-status #/system-info #/setup #/about
                      │ same-origin JSON + static assets
Jakarta EE 9.1+ container (JBoss EAP 8.1, WebLogic 14c+, Tomcat 10+, Jetty 11+, …)
 ├─ controller/  HealthController, InfoController, ZoneController,
 │               SecurityHeadersFilter, ApplicationLifecycleListener, JsonResponse
 ├─ service/     SystemInfoService, HostInfoService, ServerPlatformDetector,
 │               TimeZoneCatalogService
 ├─ model/       immutable Java records (application, deployment, runtime, OS, host, disk, memory, uptime, zones)
 ├─ config/      AppMetadata (Maven-filtered build metadata)
 └─ util/        Json (dependency-free serializer for maps, iterables and records)
```

```
sample-app/
├── pom.xml
├── README.md
├── docs/screenshots/
├── scripts/
│   ├── build.sh          mvn clean package -> cyberclock.war + sample.war
│   ├── run-local.sh      lightweight embedded Jetty 11 local runner
│   ├── setup.sh          JBoss EAP build/start/deploy/verify helper
│   ├── deploy.sh         JBoss EAP deployment helper
│   ├── verify.sh         API, UI and header verification
│   ├── undeploy.sh       remove only cyberclock.war
│   ├── stop.sh           stop setup-managed JBoss EAP JVM
│   └── lib/common.sh
└── src/
    ├── main/
    │   ├── java/com/cyberclock/
    │   │   ├── config/AppMetadata.java
    │   │   ├── controller/{ApplicationLifecycleListener,HealthController,InfoController,JsonResponse,SecurityHeadersFilter,ZoneController}.java
    │   │   ├── model/{ApplicationInfo,DeploymentInfo,DiskSpaceInfo,HealthStatus,HostInfo,MemoryInfo,OperatingSystemInfo,RuntimeInfo,SystemInfo,UptimeInfo,ZoneCatalog,ZoneDefinition}.java
    │   │   ├── service/{HostInfoService,ServerPlatformDetector,SystemInfoService,TimeZoneCatalogService}.java
    │   │   └── util/Json.java
    │   ├── resources/cyberclock.properties
    │   └── webapp/
    │       ├── index.html
    │       ├── assets/{css/app.css,js/app.js,img/favicon.svg,fonts/*}
    │       └── WEB-INF/web.xml         Servlet 5.0 descriptor
    └── test/java/com/cyberclock/
        ├── config/AppMetadataTest.java
        ├── service/{HostInfoServiceTest,ServerPlatformDetectorTest,TimeZoneCatalogServiceTest}.java
        └── util/JsonTest.java
```

Build metadata lives in `pom.xml`, is filtered into `WEB-INF/classes/cyberclock.properties`, and is read once by `AppMetadata`. All APIs and pages share it, so changing `<version>` or `<build.number>` updates every view automatically.

---

## 14. Verification performed for this build

Performed in the development workspace (Linux/WSL2, Temurin JDK 17.0.21.1, Maven 3.9.11):

- **Maven build:** `mvn clean package` — **17 tests passed**, produced `target/cyberclock.war` and `target/sample.war` (about 200 KB each, no `WEB-INF/lib`, Servlet API `provided`, Servlet 5.0 `web.xml`).
- **JBoss EAP 8.1 (Servlet 6.0):** `./scripts/setup.sh` built, started EAP, deployed, and passed `./scripts/verify.sh`. `/api/info` reported `JBoss EAP 8.1`, version `8.1`, vendor `Red Hat`, servlet `6.0`, physical memory, root disk, JVM memory and uptime.
- **Apache Tomcat 10.0.27 (Servlet 5.0):** copied `target/sample.war` directly into `webapps/` (no other config); `/sample/` served the UI and APIs; reported `Apache Tomcat 10.0.27`, vendor `Apache Software Foundation`, servlet `5.0`, `serverMode: tomcat`, `environment: local`, context `/sample`, physical memory and `/` disk.
- **Apache Tomcat 10.1.34 (Servlet 6.0):** same drop-in `sample.war` test; reported `Apache Tomcat 10.1.34`, servlet `6.0`.
- **Eclipse Jetty 11.0.26 (Servlet 5.0):** `./scripts/run-local.sh --port 8085 --war target/sample.war` auto-downloaded Jetty Runner 11.0.26 and served `/sample/`; reported `Eclipse Jetty 11.0.26`, vendor `Eclipse Foundation`, servlet `5.0`, `serverMode: jetty`.
- **Playwright / headless Chromium checks (JBoss + Tomcat 10.0 + Tomcat 10.1 + Jetty 11):**
  - All six views render, route correctly, survive back/forward and direct hash reload, and unknown hash routes fall back to `#/overview`.
  - Eight clocks tick every second; local highlight verified for Yangon (`Asia/Yangon`), Singapore, UTC and an unlisted zone (`Asia/Kolkata`); DST checked with mocked July/December dates (`BST/EDT/AEST` vs `GMT/EST/AEDT`).
  - **24H/12H toggle** syncs both clock walls and the Setup timezone table, shows/hides AM/PM, persists across reload via `localStorage`, and fits mobile width in 12H mode.
  - Host panels show physical memory, root disk, CPU load, host uptime; server detection shows the correct product/version/vendor on each container.
  - Copy JSON and copy-command buttons work; raw `/api/info` JSON parses and includes `runtime.serverVersion`, `runtime.serverVendor`, `host` and `disks`.
  - Mobile (390 px) and tablet (820 px) layouts have no horizontal overflow; off-canvas navigation opens/closes and updates `inert`/`aria-expanded`.
  - No browser console errors, CSP violations or failed network requests on any tested container.
- **Not verified live here:** WebLogic 14c (no WebLogic distribution in this environment) and legacy `javax` containers (intentionally out of scope for this artifact). The Oracle Linux 9.9 runbook uses standard Linux/JBoss commands; the verification above ran on WSL2.

---

## 15. License and fonts

Application source is provided as an internal sample project. Bundled fonts are redistributed under the SIL Open Font License; license texts are in `src/main/webapp/assets/fonts/` (`OFL-ChakraPetch.txt`, `OFL-Inter.txt`, `OFL-JetBrainsMono.txt`).
