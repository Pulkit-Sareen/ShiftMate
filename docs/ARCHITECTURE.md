# ShiftMate: Architecture and Design

GitHub and VS Code (with a Mermaid extension) render the diagrams below. You can also paste them into https://mermaid.live to export images for your report.

## 1. System architecture

```mermaid
flowchart LR
  subgraph Phone["Student / business phone or laptop"]
    PWA["React PWA<br/>(installed from Chrome)"]
    SW["Service worker<br/>offline cache + push"]
  end
  subgraph Server["Spring Boot server"]
    API["REST controllers<br/>/api/**"]
    WS["WebSocket (STOMP)<br/>/ws"]
    SEC["Spring Security<br/>JWT filter + roles"]
    SVC["Services<br/>matching · applications · replacement<br/>check-in · payments · notifications"]
    CORE["core/ (pure Java)<br/>matching · reliability · QR tokens<br/>Web Push crypto · Razorpay signature"]
    JOBS["Scheduler (every minute)<br/>offers · reminders · no-shows"]
    REPO["Spring Data JPA"]
  end
  DB[("MySQL")]
  PUSH["Browser push services<br/>(Google FCM, Apple, Mozilla)"]
  RZP["Razorpay API"]
  SMTP["SMTP (email)"]
  OSM["OpenStreetMap tiles"]

  PWA -- "HTTPS JSON + JWT" --> SEC --> API --> SVC
  PWA <-- "live notifications" --> WS
  SVC --> CORE
  SVC --> REPO --> DB
  JOBS --> SVC
  SVC -- "encrypted Web Push" --> PUSH --> SW
  SVC --> RZP
  SVC --> SMTP
  PWA --> OSM
```

**Layers:** `web` (controllers) → `service` (business rules, transactions) → `repository` (database), with `domain` (entities) shared. The most important algorithms are in `core`, which is plain Java with no Spring. That makes them easy to unit test and explain.

## 2. Database design (ER diagram)

```mermaid
erDiagram
  USERS ||--o| STUDENTS : "is a"
  USERS ||--o| BUSINESSES : "is a"
  USERS ||--o| ADMINS : "is a"
  STUDENTS ||--o{ STUDENT_PREFERRED_ROLES : likes
  STUDENTS ||--o{ AVAILABILITY_WINDOWS : "is free during"
  BUSINESSES ||--o{ SHIFTS : posts
  SHIFTS ||--o{ APPLICATIONS : receives
  STUDENTS ||--o{ APPLICATIONS : makes
  APPLICATIONS ||--o| PAYMENTS : "is paid by"
  APPLICATIONS ||--o{ RATINGS : "is rated in"
  USERS ||--o{ RATINGS : "gives / receives"
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ PUSH_SUBSCRIPTIONS : "has devices"
  STUDENTS ||--o{ SOS_ALERTS : raises

  USERS {
    bigint id PK
    string name
    string email UK
    string password_hash
    string phone
    enum role
    bool active
    datetime created_at
  }
  STUDENTS {
    bigint id PK,FK
    string college
    double home_lat
    double home_lng
    double max_travel_km
    int reliability_score
    int completed_shifts
    int no_shows
    int late_cancellations
    int late_check_ins
    double rating_avg
    int rating_count
    string emergency_contact_name
    string emergency_contact_phone
  }
  BUSINESSES {
    bigint id PK,FK
    string business_name
    enum business_type
    string address
    double lat
    double lng
    bool verified
    double rating_avg
    int rating_count
  }
  SHIFTS {
    bigint id PK
    bigint business_id FK
    string title
    enum job_role
    datetime start_at
    datetime end_at
    decimal pay
    int slots
    int filled_count
    enum status
    bool instant_book
    bool auto_replace
    int min_reliability
    double lat
    double lng
  }
  APPLICATIONS {
    bigint id PK
    bigint shift_id FK
    bigint student_id FK
    enum status
    int match_score
    datetime offer_expires_at
    datetime check_in_at
    datetime check_out_at
    bool late_check_in
  }
  PAYMENTS {
    bigint id PK
    bigint application_id FK,UK
    decimal amount
    enum status
    string gateway_order_id
    string gateway_payment_id
  }
  RATINGS {
    bigint id PK
    bigint application_id FK
    bigint from_user_id FK
    bigint to_user_id FK
    int stars
    string comment
  }
```

- **Inheritance:** `User` is an abstract JPA entity with **JOINED** inheritance. Common columns are stored in `users`, and `students` / `businesses` / `admins` share the same id.
- **Unique constraints:** `(shift_id, student_id)` on `applications` means one application per student per shift. `(application_id, from_user_id)` on `ratings` means each side rates once.
- **Tables are created automatically** from the entities (`ddl-auto: update`).

## 3. State machines

Both lifecycles are enforced in code (`ApplicationStatus.canMoveTo`, `ShiftStatus.canMoveTo`). An illegal change throws `InvalidTransitionException`, which becomes HTTP 409.

```mermaid
stateDiagram-v2
  [*] --> APPLIED: student applies
  APPLIED --> ACCEPTED: business accepts / instant book / auto-fill
  APPLIED --> REJECTED: business declines
  APPLIED --> WITHDRAWN: student withdraws
  APPLIED --> OFFERED: picked for a replacement offer
  OFFERED --> ACCEPTED: student accepts in time
  OFFERED --> OFFER_DECLINED
  OFFERED --> OFFER_EXPIRED: 15 min passed
  ACCEPTED --> CHECKED_IN: first QR scan
  ACCEPTED --> CANCELLED: student or business cancels
  ACCEPTED --> NO_SHOW: never checked in
  CHECKED_IN --> COMPLETED: second QR scan (or auto after 2h)
  WITHDRAWN --> APPLIED: re-applies
```

```mermaid
stateDiagram-v2
  [*] --> OPEN
  OPEN --> IN_PROGRESS: start time
  OPEN --> CANCELLED: business cancels
  IN_PROGRESS --> COMPLETED: end time + 2h
```
"Full" is not a status. A shift is full when `filled_count == slots`, so the counter and the status can never disagree.

## 4. Matching algorithm (`core/WeightedMatchingStrategy.java`)

Each factor is between 0 and 1:

| Factor | Weight | How it's calculated |
|---|---|---|
| Availability | 35% | Share of the shift covered by the student's free-time windows. Overlapping windows are merged first, and night shifts can cross midnight. Unknown = 0.5. When the student **applies**, it counts as 1.0. |
| Distance | 25% | `1 − 0.7 × (distance / travel limit)`, using the Haversine distance between home and venue. Unknown = 0.5 |
| Reliability | 30% | reliability score ÷ 100 |
| Role fit | 10% | 1.0 if it's a preferred role, 0.4 if not, 0.7 if the student has no preferences |

`score = round(100 × (0.35·A + 0.25·D + 0.30·R + 0.10·F))`

**Hard rules** (the student is ineligible whatever the score): already booked for an overlapping shift, reliability below the shift's minimum, venue beyond the travel limit, or availability given but none of it covers the shift.

This uses the **Strategy pattern**: services depend on the `MatchingStrategy` interface, so a different strategy (for example, one that weights distance more for night shifts) can be plugged in with one line.

## 5. Reliability score (`core/ReliabilityCalculator.java`)

```
attendance  = (completed + 3×0.8) / (completed + noShows + 0.5×lateCancels + 3)
punctuality = (completed − lateCheckIns + 3×0.8) / (completed + 3)
rating      = (avg × count + 3×4.0) / (count + 3)          → normalised (rating − 1) / 4
score       = 100 × (0.5·attendance + 0.2·punctuality + 0.3·rating)
```
This is a **Bayesian average**. Every student starts with three imaginary "average" shifts, so a new student scores 79 instead of 0 or 100, and one bad night doesn't ruin a good record. No-shows hurt most, late cancellations (under 24 h) count as half a no-show, and late check-ins (over 15 min) lower punctuality.

## 6. QR check-in

```mermaid
sequenceDiagram
  participant B as Business screen
  participant S as Server
  participant P as Student phone
  loop every 15 s
    B->>S: GET /api/business/shifts/{id}/qr
    S-->>B: token = SM1.shiftId.window.HMAC(secret, shiftId:window) + 6-digit code + PNG
  end
  P->>P: scan QR + read GPS
  P->>S: POST /api/student/checkin {token, lat, lng}
  S->>S: verify HMAC + window (≤ 30 s old)
  S->>S: student booked for this shift?
  S->>S: Haversine distance ≤ 300 m?
  S->>S: within check-in window? late?
  S-->>P: CHECKED_IN (first scan) / COMPLETED + pay released (second scan)
  S-)B: live notification "Aman checked in"
```
- **Why it's hard to cheat:** the code changes every 15 seconds and the server only accepts the current or the previous two windows, so a screenshot sent on WhatsApp stops working almost straight away. The signature uses a server secret, so codes can't be generated by anyone else. The GPS check adds a second factor; a determined user can still fake GPS, so it's treated as a deterrent, not proof.
- **No database writes for tokens:** the server recomputes the HMAC to verify a token. This is the same idea as Google Authenticator's TOTP; the 6-digit fallback code uses RFC 4226 dynamic truncation.

## 7. Booking without double-booking (concurrency)

When two students try to take the last slot at the same moment, both requests might read `filled_count = 1` of 2 and both write 2. ShiftMate avoids this with **one atomic SQL statement**:

```sql
UPDATE shifts SET filled_count = filled_count + 1
WHERE id = ? AND filled_count < slots AND status = 'OPEN'
```
The database locks the row while it checks and increments, so only one of the two updates matches the `WHERE` (it returns 1 row updated), and the other gets 0 and is told the shift is full. `Shift` also uses `@DynamicUpdate`, so other updates (such as changing the status) never overwrite `filled_count` with an old value.

## 8. Auto-replacement

```mermaid
sequenceDiagram
  participant A as Booked student
  participant S as Server
  participant N as Next best student
  A->>S: cancel booking
  S->>S: release slot (atomic), refund/cancel payment, late cancel? → reliability
  S->>S: rank candidates: applicants first, then all eligible students (score ≥ 50)
  S->>N: OFFER (push + email + live), expires in 15 min
  alt accepts in time
    N->>S: accept → claim slot atomically → ACCEPTED, payment created
  else declines / expires (scheduler checks every minute)
    S->>S: offer the slot to the next candidate
  end
```
Only the freed slot is offered. Each shift has a limit of 20 offers, and nothing is offered within 10 minutes of the start.

## 9. Payments (escrow style)

`PENDING` (booked) → `FUNDED` (business paid, money held) → `RELEASED` (student checked out).
Cancelled or no-show bookings go to `REFUNDED` (if paid) or `CANCELLED`.

In `razorpay` mode the server creates an **Order** through the Razorpay API, the browser opens Razorpay Checkout, and the server **verifies** `HMAC_SHA256(order_id|payment_id, key_secret)` before marking the payment as funded, so the browser can't fake a payment. Real payouts to students would use RazorpayX; here the release is recorded in the database.

## 10. Notifications

`NotificationService.notify(...)`:
1. saves a row (the bell icon and the Notifications page)
2. sends it over **WebSocket** (`/user/queue/notifications`) if the app is open
3. sends a **Web Push** if the user enabled notifications on any device, so it works even when the app is closed
4. optionally **emails** it

Steps 2–4 run **after the database transaction commits** and in background threads (`@Async`), so a request never waits for an email or push, and nobody is told about something that was rolled back.

Web Push is implemented from the standards, using the JDK only:
- **RFC 8291:** ECDH P-256 + HKDF + AES-128-GCM payload encryption
- **RFC 8292:** VAPID JWT signed with ES256

It is verified against the official RFC 8291 test vector in `WebPushTest`.

## 11. Security

- Passwords are hashed with **BCrypt**. Login returns a signed **JWT** (72 h).
- `/api/student/**`, `/api/business/**` and `/api/admin/**` are restricted by role in `SecurityConfig`. Each service also checks **ownership**, for example that a business can only manage its own shifts.
- Validation on every request body (`@NotBlank`, `@Email`, `@Min`, …). Errors go back as readable JSON messages.
- Safety rules: businesses must be **verified by an admin** before posting, **bars must confirm no alcohol service**, a student's phone number is only shown to a business **after it books them**, and there is an SOS button with live location for admins and the venue.

## 12. Design patterns used

| Pattern | Where |
|---|---|
| Strategy | `MatchingStrategy` / `WeightedMatchingStrategy` |
| State machine | `ApplicationStatus`, `ShiftStatus` with `canMoveTo` / `moveTo` |
| Repository | Spring Data JPA repositories |
| DTO | `dto/Requests`, `dto/Responses` (entities are never sent as JSON) |
| Observer / publish-subscribe | WebSocket topics, push subscriptions, after-commit notification hooks |
| Template / inheritance | Abstract `User` → `Student`, `Business`, `Admin` (JPA JOINED) |
| Dependency injection | Constructor injection everywhere |
