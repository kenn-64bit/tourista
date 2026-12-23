# Lakbay Medals

Lakbay Medals is a tourism app for Cavite, Philippines. People visit a landmark, scan the QR code
displayed there, and collect that landmark's medal. "Lakbay Medals" is a working name.

## Purpose

To give people a reason to visit Cavite's landmarks in person, and a keepsake for each one they reach.

## Goal

Each medal should stand for a real visit. A visitor can earn each landmark's medal once, and the full
set has ten. More provinces are planned for later.

## How it works

1. The visitor finds a landmark on the map and travels there.
2. They scan the QR code shown at the site.
3. The system checks that the code is valid and that the visitor is at the landmark.
4. The visitor receives the medal, and it joins their collection.

## Components

| Component | Who uses it | What it does |
|---|---|---|
| Visitor app | Visitors and admins | Shows the map, scans codes and holds the medal collection |
| Station app | Landmark staff | Shows a QR code on a tablet at the landmark; the code changes every 15 seconds |
| Printed signs | Landmarks without power | Show a fixed QR code in place of a tablet |
| Central service | Works in the background | Keeps accounts and landmarks, and decides whether each scan earns a medal |

## Main features

- **Landmark map:** each pin is the landmark's medal, in colour once collected.
- **Scanner:** reads the code at the site and says why if a scan is refused.
- **Medal collection:** shows progress, and collected medals flip to show both sides.
- **Accounts:** sign up, sign in, reset a password or delete the account.
- **Landmark management:** admins open or close a landmark or the whole region, and set up its QR code.

## Landmarks

1. Aguinaldo Shrine, Kawit
2. Tagaytay Ridge & Picnic Grove, Tagaytay City
3. Corregidor Island, Cavite City
4. Sky Ranch Tagaytay, Tagaytay City
5. People's Park in the Sky, Tagaytay City
6. Kaybiang Tunnel, Ternate and Maragondon
7. Mt. Pico de Loro, Maragondon and Ternate
8. Boracay de Cavite, Ternate
9. Bonifacio Trial House, Maragondon
10. Balite Falls, Amadeo

## Fairness and privacy

- Changing codes expire within a minute, so an old photo of one does not work.
- The visitor must be at the landmark, so scanning needs their location.
- Scan records keep the result and the distance from the landmark, never the visitor's position.
- Deleting an account erases its medals.
