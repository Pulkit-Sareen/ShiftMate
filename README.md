# ShiftMate: Short-Term Staffing Platform

ShiftMate connects **hotels, restaurants, bars and event organisers** with **college students** who want one- or two-night work.

- **Businesses** post shifts with the role, timing and pay.
- **Students** browse, apply and get matched on availability, distance and a **reliability score**.
- **Built in:** two-way ratings, QR check-in with a GPS check, automatic replacement when someone cancels, secure (escrow-style) payment tracking, live and push notifications, and an SOS button.

It is a **Progressive Web App (PWA)**: open it in Chrome and tap **Install app / Add to Home screen**. It then gets its own icon, opens full screen and receives notifications even when it's closed.

---

## Contents
1. [Features](#features)
2. [Tech stack](#tech-stack)
3. [Run it on your laptop](#run-it-on-your-laptop)
4. [Demo accounts](#demo-accounts)
5. [10-minute demo script](#10-minute-demo-script)
6. [Use it on your phone and install it](#use-it-on-your-phone-and-install-it)
7. [Configuration](#configuration)
8. [Tests](#tests)
9. [Project structure](#project-structure)
10. [API overview](#api-overview)
11. [Troubleshooting](#troubleshooting)

More detail is in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), which has diagrams, the database design and the algorithms. Likely viva questions with answers are in [`docs/VIVA_NOTES.md`](docs/VIVA_NOTES.md).

---

## Features

| Who | What they can do |
|---|---|
| **Student** | Sign up, set home location, travel distance, preferred roles and free time. See shifts ranked by **match %** with an explanation. Apply, or get **instantly booked** if they are a strong match. Accept or decline **replacement offers** that have a countdown. Check in and out by **scanning the venue's live QR** (or typing the 6-digit code). Get an **SOS** button during shifts. Track earnings and rate venues. |
| **Business** | Register, which needs **admin verification**. Post shifts (bars must confirm **no alcohol service** by students). See applicants ranked by match and reliability, accept or decline, or **auto-fill** in one tap. Show a **rotating QR code** at the door. Pay bookings (held until check-out). Rate students. |
| **Admin** | Dashboard with stats and charts (fill rate, no-show rate, payouts). Verify businesses, deactivate users, and handle SOS alerts with one-tap call and map links. |
| **Platform** | Reliability score (Bayesian), weighted matching (Strategy pattern), atomic slot booking (no double booking), auto-replacement chain with 15-minute offers, reminders 2 hours before a shift, automatic no-show detection, live WebSocket notifications, Web Push, email, Razorpay (test mode) or demo payments, and an offline-capable PWA. |

## Tech stack

| Layer | Technology |
|---|---|
| Backend | **Java 17+, Spring Boot 3.5** (Web, Data JPA, Security, Validation, WebSocket/STOMP, Mail, Scheduling) |
| Database | **MySQL 8** (H2 in-memory for quick runs and tests) |
| Auth | JWT (jjwt), BCrypt passwords, role-based access (STUDENT / BUSINESS / ADMIN) |
| QR codes | Google **ZXing** (server-side PNG), HMAC-signed tokens that rotate every 15 seconds |
| Push | Standard **Web Push** (RFC 8291 encryption + VAPID), written with the JDK only |
| Payments | **Razorpay** Orders API + signature check (test mode), or a built-in demo mode |
| Frontend | **React 19 + Vite**, React Router, Leaflet maps (OpenStreetMap), Recharts, html5-qrcode, STOMP.js |
| PWA | Web App Manifest + Workbox service worker (offline app shell, cached map tiles, push handler) |

---

## Run it on your laptop

The React app is **already built and copied into the backend** (`backend/src/main/resources/static`). That means you only need Java to run the whole thing; **Node.js is not needed** unless you want to change the frontend.

### Option A: Quick start, no MySQL (in-memory database)

**Using IntelliJ IDEA (Community edition is fine):**
1. Install **JDK 21** (or 17+). IntelliJ can download one under *File → Project Structure → SDK*.
2. *File → Open…*, then select the **`backend`** folder. Wait for the Maven import to finish. The first time, it downloads the libraries, which takes a few minutes and needs internet.
3. Open `src/main/java/com/shiftmate/ShiftMateApplication.java` and click the green ▶ next to `main`. It will fail the first time because MySQL isn't set up yet. That's expected.
4. Open *Run → Edit Configurations… → ShiftMateApplication*. Choose *Modify options → Add VM options*, enter `-Dspring.profiles.active=h2` and click OK.
5. Run it again and open **http://localhost:8080**.

**Using a terminal (Maven installed):**
```bash
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

With the `h2` profile, the data lives in memory and resets every time you restart, with fresh demo data each time.

### Option B: With MySQL (the real setup)
1. Install **MySQL 8**. On Windows, use *MySQL Installer → Server only*. Note the **root password** you choose.
2. Tell ShiftMate the password through an environment variable:
   - IntelliJ: *Edit Configurations → Environment variables* → `DB_PASSWORD=yourpassword`, and remove the `h2` VM option.
   - PowerShell: `$env:DB_PASSWORD="yourpassword"; mvn spring-boot:run`
3. Start the app. The `shiftmate` database and all tables are created automatically, and demo data is added the first time.

The defaults are user `root`, password `root`, at `localhost:3306`. Change them with `DB_USERNAME`, `DB_PASSWORD` and `DB_URL`.

### Option C: Docker (MySQL + app in one command)
```bash
docker compose up --build
```
Then open http://localhost:8080.

### Working on the frontend (optional)
```bash
cd frontend
npm install
npm run dev          # http://localhost:5173 (API calls go to Spring Boot on :8080)
npm run build:backend  # when done: rebuilds the app into backend/src/main/resources/static
```

---

## Demo accounts

Every account uses the password **`password123`**. The login page has one-tap buttons for the first three.

| Role | Email | Notes |
|---|---|---|
| Student | `student@shiftmate.app` | Aman Sharma. Booked on a shift that starts about 30 minutes after first launch (for the QR demo) |
| Business | `events@shiftmate.app` | Grand Celebrations Events. Wedding shift with 3 applicants waiting |
| Admin | `admin@shiftmate.app` | |
| Business | `restaurant@shiftmate.app` | Spice Route Kitchen. Owns the check-in demo shift |
| Business | `bar@shiftmate.app` | Skyline Lounge (bar) |
| Business | `hotel@shiftmate.app` | The Royal Residency |
| Business | `cafe@shiftmate.app` | New Moon Cafe. **Not verified yet**, so the admin can verify it |
| Students | `priya@`, `rohit@`, `simran@`, `karan@`, `neha@shiftmate.app` | Rohit has a low reliability score (no-shows) to show the contrast |

All demo venues are around Patiala. Times are relative to when the database was first filled.

---

## 10-minute demo script

1. **Landing page:** show the *Install app* button (Chrome), then log in as the **student**.
2. **Matching:** *Home* shows the reliability ring and recommended shifts. Open *Wedding reception* to see the **match breakdown** (availability, distance, reliability, role fit) and click **Apply**. Open *Night reception desk* to see an **ineligible** shift and the reason.
3. **Business side:** log in as `events@…` and open *Wedding reception*. Applicants are ranked with match and reliability rings. Rohit shows his no-shows. Click **Auto-fill best matches** and the strongest students are booked atomically.
4. **Auto-replacement:** log in as `priya@…`, go to *My shifts* and **cancel** "Friday night host". Log in as `bar@…` and open that shift. Under *Replacement offers sent* you can see who got the 15-minute offer. Log in as that student and **accept** it from *Home*.
5. **QR check-in:** log in as `restaurant@…`, open *Dinner rush (check-in demo)* and click **Show check-in QR**. The code changes every 15 s. On a phone (see below), log in as the student, go to *Check in* and scan it. Scan again to **check out**, which **releases the payment**.
   *Not at the venue?* Start the backend with `ENFORCE_LOCATION=false`, or post a new shift with *Somewhere else → Use my current location*.
6. **Payments:** as a business, open *Payments* and click **Pay** (demo mode). The student's pay shows as *Secured*, and becomes *Paid out* after check-out.
7. **Ratings:** student *My shifts → Past → Rate*. The business rates students on the shift page.
8. **Admin:** log in as `admin@…`. Show the stats and charts, **verify New Moon Cafe**, and show the SOS panel (press **SOS** as a checked-in student to create an alert).
9. **PWA:** install the app on the phone, then *Profile → Push notifications → Turn on → Send test*.

---

## Use it on your phone and install it

Camera, GPS and push notifications only work on **HTTPS** (or `localhost`). The easiest way to get HTTPS for a demo is a free **Cloudflare quick tunnel**:

```bash
# Windows: winget install Cloudflare.cloudflared      macOS: brew install cloudflared
cloudflared tunnel --url http://localhost:8080
```
It prints a link like `https://something.trycloudflare.com`. Open it on your phone, then:
- **Android (Chrome):** menu ⋮ → **Install app** (or *Add to Home screen*). The app's own *Install* button also works.
- **iPhone (Safari):** Share → **Add to Home Screen**. Push notifications on iPhone need iOS 16.4+ and the app opened from the home screen.

Then, in the app, go to *Profile → Push notifications → Turn on*.

To host it permanently, run the Docker image on any server with a MySQL database (for example Railway, or a VPS with `docker compose`) and put it behind HTTPS.

---

## Configuration

All settings are in `backend/src/main/resources/application.yml`. Any of them can be overridden with environment variables:

| Variable | Default | What it does |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | local MySQL, `root` / `root` | Database connection |
| `SPRING_PROFILES_ACTIVE` | (none) | `h2` = in-memory database |
| `PORT` | `8080` | Web server port |
| `SEED_DEMO_DATA` | `true` | Fill an empty database with demo data |
| `JWT_SECRET` | dev value | Secret for login tokens (**change in production**, 32+ characters) |
| `QR_SECRET` | dev value | Secret for signing QR codes (**change in production**) |
| `ENFORCE_LOCATION` | `true` | GPS check at check-in. Set `false` for classroom demos |
| `CHECKIN_RADIUS_METERS` | `300` | How close to the venue students must be |
| `PAYMENT_MODE` | `demo` | `demo` or `razorpay` |
| `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` | empty | Razorpay **test** keys (Dashboard → Test mode → API Keys) |
| `MAIL_HOST` / `MAIL_USERNAME` / `MAIL_PASSWORD` | empty | SMTP for emails. Empty means emails are only printed in the log. For Gmail, use `smtp.gmail.com` and an *App Password* |
| `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` | auto-generated | Push notification keys. They are generated once and stored in the database |
| `CORS_ORIGINS` | `*` | Allowed browser origins for the API |

**Razorpay test mode:** set `PAYMENT_MODE=razorpay` plus your test keys. The *Pay* button then opens the real Razorpay checkout, and you can pay with Razorpay's test cards or UPI (`success@razorpay`). The server verifies the payment signature (HMAC-SHA256) before marking the money as held.

---

## Tests

```bash
cd backend
mvn test
```
- `CoreLogicTest`: distance, availability coverage, reliability score, matching rules, rotating QR tokens (expiry and forgery), and the Razorpay signature against a reference value.
- `WebPushTest`: push encryption checked against the official **RFC 8291 test vector**, key handling, and the VAPID JWT signature.
- `ShiftFlowIntegrationTest`: the real REST API with an in-memory database. It covers the full lifecycle (register → verify → post → apply → accept → pay → QR check-in/out → ratings → earnings), that **the last slot can't be booked twice**, and that **a cancellation sends an offer to the next student**.

`mvn spring-boot:run` doesn't run tests. Use `mvn package -DskipTests` to build the jar quickly.

---

## Project structure

```
shiftmate/
├── backend/                         Spring Boot application
│   ├── pom.xml
│   └── src/main/java/com/shiftmate/
│       ├── core/                    Pure Java logic (no Spring), unit tested
│       │   ├── WeightedMatchingStrategy.java   matching algorithm (Strategy pattern)
│       │   ├── ReliabilityCalculator.java      Bayesian reliability score
│       │   ├── QrTokenCodec.java               rotating HMAC QR tokens + 6-digit codes
│       │   ├── RazorpaySignature.java          payment signature check
│       │   ├── Geo.java, TimeRange.java        distance + time-window maths
│       │   └── webpush/                        RFC 8291 encryption + VAPID (JDK crypto)
│       ├── domain/                  JPA entities + state machines (User ← Student/Business/Admin, Shift, Application, ...)
│       ├── repository/              Spring Data repositories (incl. the atomic claimSlot query)
│       ├── service/                 Business logic (applications, replacement, check-in, payments, notifications, ...)
│       ├── web/                     REST controllers
│       ├── config/                  Security/JWT, WebSocket, SPA serving, demo data
│       ├── dto/                     Request/response records
│       └── exception/               Error handling → JSON messages
│   └── src/main/resources/
│       ├── application.yml          configuration
│       ├── application-h2.yml       in-memory profile
│       └── static/                  the built React PWA
├── frontend/                        React + Vite PWA source
│   ├── src/pages/student|business|admin
│   ├── src/components/              ShiftCard, maps, QR scanner/display, ...
│   ├── src/sw.js                    service worker (offline + push)
│   └── vite.config.js               PWA manifest + dev proxy
├── docs/ARCHITECTURE.md             diagrams, database design, algorithms
├── docs/VIVA_NOTES.md               likely questions and answers
├── Dockerfile, docker-compose.yml
└── README.md
```

---

## API overview

All endpoints return JSON. Errors look like `{"message": "..."}`. Send the token as `Authorization: Bearer <token>`.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/login`, `POST /api/auth/register/student`, `POST /api/auth/register/business`, `GET /api/me` |
| Student | `GET/PUT /api/student/profile`, `GET/POST /api/student/availability`, `DELETE /api/student/availability/{id}`, `GET /api/student/recommended`, `GET /api/student/shifts?role=&minPay=&date=&maxKm=`, `GET /api/student/shifts/{id}`, `POST /api/student/shifts/{id}/apply`, `GET /api/student/applications`, `POST /api/student/applications/{id}/withdraw\|cancel\|offer`, `POST /api/student/checkin`, `GET /api/student/earnings`, `POST /api/student/sos` |
| Business | `GET/PUT /api/business/profile`, `GET/POST /api/business/shifts`, `GET /api/business/shifts/{id}`, `POST /api/business/shifts/{id}/cancel\|autofill`, `GET /api/business/shifts/{id}/qr`, `POST /api/business/applications/{id}/accept\|reject`, `GET /api/business/payments`, `POST /api/business/payments/{id}/order\|verify` |
| Common | `POST /api/ratings`, `GET /api/ratings/received`, `GET /api/notifications`, `GET /api/notifications/unread-count`, `POST /api/notifications/read-all`, `GET /api/push/public-key`, `POST /api/push/subscribe\|unsubscribe\|test` |
| Admin | `GET /api/admin/stats`, `GET /api/admin/businesses`, `POST /api/admin/businesses/{id}/verify`, `GET /api/admin/users`, `POST /api/admin/users/{id}/active`, `GET /api/admin/sos`, `POST /api/admin/sos/{id}/resolve` |
| Live | WebSocket STOMP endpoint `/ws`. Subscribe to `/user/queue/notifications` |

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `Communications link failure` / `Access denied for user 'root'` | MySQL isn't running or the password is wrong. Set `DB_PASSWORD`, or use the `h2` profile. |
| `release version 17 not supported` | Install JDK 17 or newer and select it in IntelliJ (*Project Structure → SDK*). |
| Port 8080 already in use | Set `PORT=8081`, or stop the other program. |
| Maven can't download dependencies | Check your internet connection or proxy, then use IntelliJ's *Maven → Reload project*. |
| "Check-in only works within 300 m" | You're not at the venue. Use `ENFORCE_LOCATION=false` for demos. |
| "The check-in QR opens 60 minutes before" | The QR only appears close to the start time. The seeded demo shift starts about 30 minutes after the first launch. To re-seed, drop the `shiftmate` database (or restart with `h2`). |
| Camera / install / push don't work on the phone | They need HTTPS. Use the Cloudflare tunnel above. Also allow camera, location and notifications for the site. |
| I changed the React code but nothing changed | Run `npm run build:backend` in `frontend/`, then restart Spring Boot. Or use `npm run dev` on port 5173. |
