# Viva notes: likely questions and short answers

**1. What problem does ShiftMate solve?**
Hotels, restaurants, bars and event organisers often need extra staff for one or two busy nights (weddings, weekends, festivals). Finding reliable people at short notice is hard. Students want flexible, short-term income. ShiftMate matches the two sides and makes the booking trustworthy, with ratings, verified check-in, automatic replacement and tracked payments.

**2. Why a PWA and not an Android app?**
One codebase works on Android, iPhone and laptops. There's no Play Store review, and updates go live instantly. It can still be installed on the home screen, open full screen, work offline for the main screens and receive push notifications. The browser also provides everything we need: camera (QR), GPS and push.

**3. How does matching work?**
It's a weighted score: 35% availability, 25% distance, 30% reliability and 10% role preference. On top of that, hard rules make a student ineligible: a clashing booking, reliability below the business's minimum, a venue too far away, or no availability at that time. The weights live in one class that implements the `MatchingStrategy` interface (the Strategy pattern), so they can be changed or swapped without touching the rest of the code.

**4. How is the reliability score calculated, and why that way?**
It combines turning up (50%), punctuality (20%) and ratings (30%). It uses a Bayesian average with a prior of three "average" shifts. Without the prior, a new student with one 5-star shift would score 100, and one with a single no-show would score 0. With it, new students start at 79 and the score moves sensibly as history builds up.

**5. How do you stop someone checking in for a friend?**
The QR code is signed with a server secret (HMAC-SHA256) and changes every 15 seconds. The server only accepts the current code or one up to ~30 seconds old, so a photo shared on WhatsApp expires almost immediately. The app also sends the phone's GPS position, and the server checks it is within 300 m of the venue (Haversine formula). GPS can be spoofed by a determined user, so we describe it as a deterrent; combined with the rotating code and ratings, it makes proxy check-ins impractical.

**6. What happens if two students accept the last slot at the same time?**
The slot is taken with a single atomic SQL update: `UPDATE shifts SET filled_count = filled_count + 1 WHERE id = ? AND filled_count < slots`. The database runs the check and the increment as one step under a row lock. Only one update succeeds (1 row updated), and the other gets 0 rows and is told the shift is full. `@DynamicUpdate` stops other updates overwriting the counter with a stale value.

**7. How does auto-replacement work?**
When a booked student cancels, the slot is released and the best candidate gets a 15-minute offer by push notification, email and live notification. Candidates are students who applied but weren't picked, then all other eligible students ranked by match score. If the offer is declined or expires (a scheduled job checks every minute), the next student is asked. Only the freed slot is offered, there's a cap of 20 offers per shift, and nothing is offered within 10 minutes of the start.

**8. How are payments handled? Is it real money?**
Payments are escrow-style: *pending → funded (business paid, money held) → released (after check-out)*, or *refunded* if the student cancels or doesn't show. With `PAYMENT_MODE=razorpay`, the real Razorpay checkout is used in test mode, and the server verifies Razorpay's HMAC signature so a browser can't fake a payment. Real payouts to students would need RazorpayX; in the project the release is recorded in the database. Demo mode simulates the gateway for offline demos.

**9. How do push notifications work when the app is closed?**
The browser gives us a push subscription: an endpoint at Google, Apple or Mozilla plus encryption keys. The server encrypts the message (RFC 8291: ECDH + HKDF + AES-GCM), signs a VAPID token (ES256) and posts it to that endpoint. The push service wakes our service worker, which shows the notification. We implemented the encryption with Java's built-in crypto and verified it against the official RFC test vector.

**10. Why JWT instead of sessions?**
The server stays stateless, so it's easy to scale and works the same for the browser, the installed PWA and the WebSocket connection (the token is sent in the STOMP CONNECT frame). The token is signed, so it can't be modified. Every request also checks that the account is still active.

**11. How is the database designed?**
`users` holds the common account data. `students`, `businesses` and `admins` extend it using JPA JOINED inheritance. A `shift` belongs to a business. An `application` links a student to a shift and records the whole lifecycle (applied → accepted → checked in → completed), with a unique constraint so a student can't apply twice. `payments`, `ratings`, `notifications`, `availability_windows`, `push_subscriptions` and `sos_alerts` complete it. See the ER diagram in ARCHITECTURE.md.

**12. What about safety, especially at bars at night?**
Businesses must be verified by an admin before posting shifts. Bars must confirm students won't serve alcohol, and the roles are limited to hosting, serving food, kitchen, cleaning and similar work. The student's phone number is shared only after booking. Two-way ratings expose bad venues. There's an SOS button during shifts that alerts admins and the venue with the student's live location and emergency contact, plus a one-tap call to 112.

**13. How did you test it?**
Unit tests cover the core algorithms (distance, availability coverage, reliability, matching rules, QR token expiry and forgery, Razorpay signature, and the RFC 8291 push vector). Integration tests run the real REST API with an in-memory H2 database: the full lifecycle, double booking being prevented, and cancellation triggering a replacement offer.

**14. Limitations and future work**
- Real payouts (RazorpayX) and GST invoices.
- Stronger identity checks: college ID verification, selfie at check-in (face match).
- SMS / WhatsApp alerts for students without data.
- Smarter matching that learns weights from past acceptances.
- Message chat between business and booked students.
- Multi-language UI (Hindi / Punjabi).
- Scaling: replace the in-memory WebSocket broker with RabbitMQ/Redis when running several servers.
