# Product

<!-- impeccable:product-schema 1 -->

> Written for Impeccable's design context at the start of Phase 3. The developer asked the agent to decide rather than be interviewed, so facts marked *(inferred)* come from the assessment brief, `SPEC.md` and `docs/decisions.md`, not from an interview.

## Platform

web

## Stack

React 19 + TypeScript + Vite + Tailwind CSS in `frontend/`, against the Spring Boot API in `backend/` (decisions D-20). Mandated by the assessment brief: HTML5, CSS3, Tailwind and React.

## Users

- **Ticket buyers** *(inferred)*: people in India browsing upcoming concerts, conferences, sports and theatre on a phone or laptop. Their job is to find an event, see whether seats are left, book a few tickets and later cancel if plans change.
- **Admins** *(inferred)*: event organisers' staff who create, edit and delete events and add seats, usually at a desk.
- **Assessment reviewers**: Incubyte engineers who run the app locally and judge correctness, clarity and craft.

## Product Purpose

An event ticket booking system: register, log in, browse and search upcoming events, book tickets, see and cancel your bookings; admins manage the catalogue. Success means a booking never oversells and every rule in `SPEC.md` is visible and understandable in the UI.

## Positioning

*(inferred)* Honest seat counts and clear rules: the UI shows exactly why an action is unavailable (sold out, already started, not yours) using the server's own error messages and codes.

## Operating Context

- Every page except register and login needs a logged-in user (the brief lists events under "Protected").
- Prices are in Indian rupees; times are shown in the browser's local time zone and sent to the API in UTC.
- The API returns RFC 9457 problem details with a stable `code` and per-field `errors` (SPEC §5).

## Capabilities and Constraints

- Screens: register, login, events dashboard with paging, search and filters, a booking flow with a ticket quantity picker and total, My Bookings with cancel, and admin create, edit, delete and add seats.
- Book is disabled, with a visible reason, when an event is sold out or has started. Cancel appears only on confirmed bookings whose event has not started.
- Admins cannot be created from the UI; one admin is configured on the server.
- No payments, refunds, seat maps or notifications (SPEC §12).

## Brand Commitments

None beyond the working name "Event Ticket Booking System" *(inferred)*. No logo or existing visual assets.

## Evidence on Hand

No real events, testimonials, imagery or press. All event data on screen is made up by users and admins; do not fabricate claims, venues or social proof.

## Product Principles

1. Say why, not just no: every disabled action and every error names its reason.
2. The server decides; the UI mirrors its rules and never pretends.
3. Fast on a phone: the main journey works one-handed at 360 px.
4. Money and time are exact: rupees without rounding errors, times with explicit offsets.

## Accessibility & Inclusion

WCAG 2.2 AA: labelled inputs, visible keyboard focus, 4.5:1 text contrast, no colour-only meaning, `prefers-reduced-motion` respected, usable from 360 px wide.
