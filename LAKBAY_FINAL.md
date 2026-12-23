# Lakbay Medals: final developer spec

Android-first native tourism app. People visit a landmark, scan its QR, and collect that landmark's medal.
"Lakbay Medals" is a working name.

This file is everything needed to build it, apart from the medal images (`Cavite_medals_final_artwork.zip`).

## 1. What to build

Two separate Android apps and one server.

| | Lakbay Medals | Lakbay Station |
|---|---|---|
| Users | Visitors, plus admins | Landmark staff |
| Runs on | Phone | Tablet at the landmark |
| Job | Scan QR, collect medals | Show a QR that changes every 15 seconds |
| Sign-in | Personal account | One-time pairing code |

The apps are separate because Station holds the secret that makes valid QR codes. That secret must never be in the visitor app.

Version 1 features:

- Sign-up, sign-in, sign-out, password reset, account deletion
- Landmark map
- Medal catalogue, and flat medals that flip front to back on tap
- QR scanner with a scan animation
- Admin switches for a region or a single landmark
- Station app with a changing QR, plus printed QR signs for places without power

Later: Play Integrity check, NFC tags, offline scanning, more provinces, iOS.

## 2. Recommended stack

- Kotlin, Jetpack Compose, Material 3. `minSdk` 26, `targetSdk` 36, Java 17
- Camera: CameraX with ML Kit barcode scanning
- Location: Google Play services fused location
- Map: MapLibre with OpenFreeMap tiles (no API key)
- Server: Supabase (Auth and Postgres functions)
- QR drawing: ZXing

Suggested modules: `core` (shared rules, plain Kotlin), `platform` (encrypted storage, Supabase client),
`app` (`ph.lakbay.medals`), `station` (`ph.lakbay.station`), and `backend` (SQL).

## 3. Landmarks (Cavite)

Coordinates and radii are starting points. **Check each one on site before launch.**
The `id` is also the medal's file name in the app.

| # | `id` | Name | Town | Lat, lng | Radius (m) |
|---|---|---|---|---|---|
| 1 | `aguinaldo-shrine` | Aguinaldo Shrine | Kawit | 14.4451, 120.9070 | 150 |
| 2 | `tagaytay-picnic-grove` | Tagaytay Ridge & Picnic Grove | Tagaytay City | 14.1247, 120.9978 | 500 |
| 3 | `corregidor` | Corregidor Island | Cavite City | 14.3882, 120.5906 | 3500 |
| 4 | `sky-ranch` | Sky Ranch Tagaytay | Tagaytay City | 14.0953, 120.9377 | 300 |
| 5 | `peoples-park` | People's Park in the Sky | Tagaytay City | 14.1417, 121.0219 | 300 |
| 6 | `kaybiang-tunnel` | Kaybiang Tunnel | Ternate and Maragondon | 14.2342, 120.6341 | 400 |
| 7 | `pico-de-loro` | Mt. Pico de Loro | Maragondon and Ternate | 14.2139, 120.6462 | 400 |
| 8 | `katungkulan-beach` | Boracay de Cavite | Ternate | 14.2670, 120.6290 | 400 |
| 9 | `bonifacio-trial-house` | Bonifacio Trial House | Maragondon | 14.2743, 120.7370 | 120 |
| 10 | `balite-falls` | Balite Falls | Amadeo | 14.2110, 120.9224 | 250 |

### Descriptions shown in the app

1. **Aguinaldo Shrine:** The ancestral mansion of General Emilio Aguinaldo, where Philippine independence was declared on June 12, 1898. It is now a museum of revolutionary artifacts and antique furniture, and holds Aguinaldo's tomb.
2. **Tagaytay Ridge & Picnic Grove:** Cavite's best-known highland getaway, with cool air and wide views of Taal Lake and Taal Volcano. Stay for bulalo and tawilis.
3. **Corregidor Island:** The island fortress at the mouth of Manila Bay that defended the harbor in World War II. Visit the Malinta Tunnel, the Mile-Long Barracks and the Pacific War Memorial.
4. **Sky Ranch Tagaytay:** A family amusement park on the Tagaytay ridge. The Sky Eye Ferris wheel looks out over Taal Lake.
5. **People's Park in the Sky:** A hilltop park on Mount Sungay, built on the unfinished ruins of a Marcos-era presidential mansion, with views across Cavite, Batangas and Laguna.
6. **Kaybiang Tunnel:** A 300-meter road tunnel through Mount Palay-Palay National Park that links Cavite to Nasugbu, Batangas. A favorite stop on road trips and motorcycle rides.
7. **Mt. Pico de Loro:** A well-loved hike near Metro Manila, known for its rock monolith and views of Manila Bay and the West Philippine Sea.
8. **Boracay de Cavite:** Katungkulan Beach Resort, a quiet cove of fine gray sand inside the Gregorio Lim Marine Base, with a stone cliff wall and views of Corregidor Island.
9. **Bonifacio Trial House:** The preserved ancestral house where Katipunan founder Andres Bonifacio and his brother Procopio were tried by a military tribunal in 1897.
10. **Balite Falls:** A waterfall and swimming spot in the greenery of Amadeo, the town known as the Coffee Capital of the Philippines.

### On/off rules

- A landmark is open only when both it and its region are on.
- Collectors see open landmarks, plus any whose medal they already hold.
- Admins see everything.
- Scanning at a closed landmark returns `closed`.
- Only admins can change switches. The server enforces this.

## 4. Medals

The full design set, with colours and scene descriptions, is in the appendix.

### Artwork in the app

- Source: the 1600 px PNGs in the artwork zip, named like `01-aguinaldo-shrine-front.png` and `01-aguinaldo-shrine-back.png`.
- Match by number: `01` to `10` in the zip are rows 1 to 10 in the table below. Some file names differ from the `id`.
- Export to 1024 px square WebP with the transparent background kept.
- Name them by landmark `id`: `sky-ranch.webp` for the front and `sky-ranch-back.webp` for the back.
- Place them in `app/src/main/assets/medals`.

### Look

- Every edge, picture ring and reverse is satin bone white `#F8F3E8`. **No silver or gold.**
- Medals are flat images, not 3D models.
- Tapping a collected medal in the medal case flips it in half a second to show the other side.
- Locked medals are grey and faint, and don't flip.
- The field colour also drives the scan animation (section 5).

| # | `id` | Shape | Field colour | Reverse |
|---|---|---|---|---|
| 1 | `aguinaldo-shrine` | Hexagon | Oxblood `#5E1220` | Open double window |
| 2 | `tagaytay-picnic-grove` | Round | Lake blue `#12547A` | Bowl of bulalo |
| 3 | `corregidor` | Hexagon | Midnight navy `#13233F` | Malinta Tunnel arches |
| 4 | `sky-ranch` | Round | Carnival violet `#5A2EA6` | Wheel hub, eight cabins |
| 5 | `peoples-park` | Round | High indigo `#203A68` | Tower in a compass ring |
| 6 | `kaybiang-tunnel` | Hexagon | Carbon `#1C1F24` | Tunnel cross-section |
| 7 | `pico-de-loro` | Hexagon | Volcanic plum `#3B2347` | Monolith on the ridge line |
| 8 | `katungkulan-beach` | Round | Cove teal `#0C6170` | Cliff and two waves |
| 9 | `bonifacio-trial-house` | Hexagon | Mourning brown `#2F1B19` | Two empty chairs |
| 10 | `balite-falls` | Round | Coffee-leaf green `#143F2B` | Coffee branch over water |

### Philippine flag on the Aguinaldo medal

The final front shows the flag. The design notes warn that Republic Act 8491 bars printing the flag on merchandise,
and say to ask the National Historical Commission before striking or selling it. Ask them about the app too.
The flag-free version is `01-aguinaldo-shrine-front-no-flag.png` in the artwork zip.

## 5. Screens

1. **Auth:** sign in, create account, enter email code, forgot password, new password. Passwords need 8 or more characters.
2. **Map:** each pin is the medal itself, in colour once collected. Tapping one opens the details, with directions and Scan QR.
3. **Medals:** progress, then two tabs: Collection (grid) and Medal case (one large medal, tap to flip).
4. **Scan:** see below.
5. **Profile:** sign out, delete account, and Manage landmarks for admins.
6. **Manage landmarks:** region switch, landmark switches, Set up QR.

### Scanner

- At rest it shows only a clear square in the centre, with everything outside it greyed out, and a close button at the top left. No text. Back also closes it.
- Only a QR whose centre is inside the square counts. A QR from another app is refused as not a Lakbay code, without asking the server.
- Camera and precise location are both required.

Animation:

1. **Found:** the square snaps onto the QR.
2. **Checking:** it curls into a blank bone-white medal that spins while the server checks.
3. **Accepted:** the scanner says the QR was scanned successfully and offers **Receive medal**. That button plays the medal reveal in `LAKBAY_DESIGN.md` section 7: a box opens, then the landmark's medal drops in and turns, with confetti, its name and the collection count. With animations off, only the last frame shows.
4. **Refused:** the blank medal shakes, "Failed to scan QR" and a reason appear. It stays until the visitor taps a button, then the square returns.

## 6. QR format

```
Changing (tablet):  LKB1.<station uuid>.<window>.<signature>
Printed (sign):     LKP1.<station uuid>.<signature>
```

- `window` = `floor(unix_seconds / 15)`
- `signature` = first 16 bytes of `HMAC-SHA256(secret, everything before the last dot)`, as base64url without padding (22 characters)
- `secret` = 32 random bytes per station. It is stored only on the server and that tablet, and never ships in the collector app.
- Accepted age: `current window - window` from -1 to 2, so a code stops working within a minute

Test vector:

```
secret (hex)  00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff
station       11111111-2222-3333-4444-555555555555
time (ms)     1790000000000

LKB1.11111111-2222-3333-4444-555555555555.119333333.NdegPtWFrXfE1TyLsmSQpQ
LKP1.11111111-2222-3333-4444-555555555555.oEbw0oFVUmjUJThPlT3UOQ
```

## 7. Claim rules

The server decides, in this order. The first match wins.

| Check | Status returned |
|---|---|
| 12 tries already logged in the last minute | `rate_limited` |
| Bad format, bad signature, or revoked station | `invalid` |
| Account already has this medal | `already_earned` |
| Landmark or region is off | `closed` |
| Changing code outside the accepted age | `expired` |
| No position sent | `no_location` |
| Phone reports a mock location | `mock_location` |
| Accuracy worse than 150 m | `weak_location` |
| Distance over `radius + min(accuracy, 75)` metres | `too_far` |
| Everything passes | `awarded` |

Every try except `rate_limited` is logged with its status and distance, never the position.

## 8. Station app

1. An admin opens Manage landmarks, Set up QR, Pair a tablet. The code works once, within 24 hours.
2. Staff type it into the tablet, which receives its secret and stores it encrypted.
3. The tablet shows a new QR every 15 seconds. It then needs internet only to keep its clock right.
4. Long-press the landmark name for staff controls: lock the screen, or disconnect the tablet.

Screenshots and screen recording are blocked, and the screen stays on at full brightness.

Lost tablet, or a printed sign being shared:

```sql
update public.stations set revoked_at = now() where landmark_id = 'sky-ranch';
```

### Known limits

- Someone on site can livestream the QR to a friend who also fakes GPS on a modified phone. Plan Play Integrity for this.
- Printed signs rely on GPS alone. Plan for places without power or staff: NTAG 424 DNA tags, which give a different code per tap.

## 9. Server

| Table | Holds |
|---|---|
| `profiles` | User id, display name, `is_admin` (default false) |
| `regions` | `id`, name, `enabled` |
| `landmarks` | `id`, region, name, town, description, lat, lng, `radius_m`, `enabled`, sort order |
| `stations` | uuid, landmark, `printed`, secret, hashed pairing code and its expiry, `paired_at`, `revoked_at` |
| `claims` | User, landmark, station, distance, time. Primary key is user plus landmark, so one medal each |
| `claim_attempts` | User, station, status, distance, time |

Turn row security on with no policies, so apps can only call these functions:

| Function | Who |
|---|---|
| `my_profile()`, `catalogue()`, `delete_my_account()` | Signed in |
| `claim_medal(payload, lat, lng, accuracy, mocked)` | Signed in |
| `set_region_enabled(region_id, is_on)` | Admin |
| `set_landmark_enabled(landmark_id, is_on)` | Admin |
| `create_station(landmark_id, is_printed)` | Admin |
| `revoke_stations(landmark_id)` | Admin |
| `server_time()`, `pair_station(code)` | Anyone |

### Setup

1. Create a Supabase project, then add the tables, functions and the landmarks from section 3.
   Create the profile row when a user signs up, and never let sign-up data set `is_admin`.
2. Put `{{ .Token }}` in the "Confirm signup" and "Reset password" email templates. The app asks for a code, not a link.
3. Set up a custom SMTP sender before launch.
4. Put only the project URL and publishable key in the apps. **Never the secret or `service_role` key.**
5. Sign up in the app, then make yourself admin:

```sql
update public.profiles set is_admin = true
where id = (select id from auth.users where email = 'you@example.com');
```

## 10. Tests that must pass

- [ ] Android and the server both reproduce the test vector in section 6
- [ ] Photo of a code, scanned a minute later: `expired`
- [ ] Fresh code scanned from Manila: `too_far`
- [ ] Mock location app on: `mock_location`
- [ ] Edited or made-up code: `invalid`
- [ ] Second scan of the same landmark: `already_earned`
- [ ] Landmark or region switched off: `closed`, and hidden from collectors who don't have the medal
- [ ] Pairing code used twice: refused
- [ ] Non-admin calling an admin function: refused
- [ ] Deleting an account erases its medals

## 11. Before launch

- [ ] Tested on real phones and a real tablet
- [ ] Scan animation and medal flip checked on a low-end phone
- [ ] Decision on the flag in the Aguinaldo medal (section 4)
- [ ] Coordinates and radii checked at all 10 landmarks
- [ ] Permission from each landmark to place a tablet or sign
- [ ] Tablet or printed sign chosen for each landmark
- [ ] Opening days and access rules confirmed, especially Pico de Loro and Katungkulan Beach (inside a marine base)
- [ ] Final name, icon and application IDs
- [ ] Privacy policy covering email, camera and location

## Appendix: Cavite landmark medals, final set

The size, construction, relief and mounting notes are for making physical medals. The app needs only the artwork.

Ten landmarks, five round and five hexagonal, sharing one frame: a solid white edge, one deep colour, the name in an arch and a centred round picture.

### Making standard for all ten

Size

Every medal is 70 mm high and 4 mm thick with a smooth edge. Hexagons are 63 mm wide. The picture is a centred circle, about 48 mm across on round medals and 46 mm on hexagons.

Construction

Die-struck brass from two shared frame patterns, one round and one hexagonal. Solid enamel for the colour field; translucent or printed enamel where sky, water or distance fades.

Finish

Satin white #F8F3E8 on every edge, picture ring and reverse. No silver, gold, ticks, dots or dashes.

Line rule

Far and middle layers are drawn in white line. Near layers are drawn in dark line. Lines get thinner with distance.

Relief

Background recessed 1.5 mm, midground 1.0 mm, landmark raised 0.6 mm above the field, rim raised 1.0 mm.

Lettering

Jost SemiBold capitals in white. Each front carries its title only, at 3 mm high or more. Reverse lettering is about 1.5 mm or more.

Mounting

Standalone medallions: no ribbon, bar or hanging ring.

### The ten medals

#### 1. Aguinaldo Shrine

Kawit, Cavite

The flag flies over the house, and the lit bay marks where independence was proclaimed on June 12, 1898.

- Oxblood `#5E1220`
- Morning sky `#A9CBDC`
- Roof red `#B5222C`
- House white `#FBF6E6`
- Flag blue `#0038A8`
- Flag red `#CE1126`
- Sun yellow `#FCD116`
- Window shade `#43505E`
- Tree green `#3F6A3C`
- Lawn `#86A553`
- Plaza stone `#D3CBBB`
- Monument black `#26282D`

Field colour

Oxblood #5E1220

Shape and size

Hexagon, 70 mm high and 63 mm wide

Finish

Satin bone white #F8F3E8

Background

Clear morning sky, left open around the flag.

Midground

Garden trees at both ends, lawn, and the pale stone plaza opening toward the viewer.

Foreground

The shrine front from the site photo: long family wing at left, stepped lookout tower with its spired red crown in the middle, steep-roofed main house at right with the proclamation bay lit in yellow. The Philippine flag flies above and the equestrian monument stands in front.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**AGUINALDO SHRINE**

Reverse

Open double window with shutters, the setting of the June 12, 1898 proclamation. Lettered CAVITE · PHILIPPINES above, 1 OF 10 below.

#### 2. Tagaytay Ridge & Picnic Grove

Tagaytay City, Cavite

From a table on the ridge, the grove steps downhill and Taal Volcano lies far below.

- Lake blue `#12547A`
- Highland sky `#7FC0EA`
- Cloud white `#FBF8F0`
- Taal water `#2F86B8`
- Far mountain `#A3C2D6`
- Hazy volcano `#6F9FAE`
- Shingle slate `#4A4650`
- Shingle shade `#33303A`
- Timber brown `#7A5238`
- Rail wood `#B98F64`
- Stone post `#A19E97`
- Shore haze `#A9CFB4`
- Lower spur `#78B07C`
- Middle slope `#4F9456`
- Deep grove `#2B6440`
- Path clay `#DCC6A2`
- Meadow `#93B95C`

Field colour

Lake blue #12547A

Shape and size

Round, 70 mm

Finish

Satin bone white #F8F3E8

Background

Highland sky paling to a high horizon, with Taal Lake spread out far below.

Midground

Taal Volcano island and the far mountains, drawn small, pale and in thin lines. Below them the shoreline and two green spurs fall away toward the viewer, each darker and nearer.

Foreground

The picnic grove stepping down the ridge: a large shingled hut with table and benches near the viewer, then two smaller huts along a path winding downhill, with a rail on the edge and treetops below it. No people.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**TAGAYTAY RIDGE & PICNIC GROVE**

Reverse

Steaming bowl of bulalo in five strokes. Lettered CAVITE · PHILIPPINES above, 2 OF 10 below.

#### 3. Corregidor Island

Cavite City, Cavite

The barracks stand hollow and open to the sky, sheltered by one great tree.

- Midnight navy `#13233F`
- Bay blue `#7FB3CF`
- Pale sky `#E3EEF0`
- Ruin concrete `#D3CCBD`
- Ruin shade `#8E897E`
- Hill grass `#86A950`
- Tree shadow `#4C7440`
- Canopy green `#2F5F38`
- Leaf light `#5B8F45`
- Bark `#6B4C38`
- Bark light `#94705A`

Field colour

Midnight navy #13233F

Shape and size

Hexagon, 70 mm high and 63 mm wide

Finish

Satin bone white #F8F3E8

Background

Bay-blue sky paling to the horizon, seen past the ruin and through its empty windows.

Midground

Dark trees low behind the hill at right.

Foreground

The barracks ruin from the site photo: hollow concrete frames, an arched pediment as the tallest point, and broken walls shrinking into the distance. Grass hill and fallen blocks in front; the great tree stands whole at right, trunk, roots and branches in view, and its canopy frames the top.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**CORREGIDOR ISLAND**

Reverse

Malinta Tunnel as three nested arches. Lettered CAVITE · PHILIPPINES above, 3 OF 10 below.

#### 4. Sky Ranch Tagaytay

Tagaytay City, Cavite

The Sky Eye lights up at dusk, high on the ridge above Taal Lake.

- Carnival violet `#5A2EA6`
- Night blue `#12308F`
- Dusk blue `#4F86DC`
- Neon pink `#FF5FA8`
- Neon violet `#B98AFF`
- Steel white `#F8F3E8`
- Cabin glass `#26304F`
- Bulb yellow `#FFD84A`
- Dusk glow `#F3A3B4`
- Lake violet `#8D86C4`
- Upper slope `#4A6F9C`
- Lower slope `#2F5F78`
- Park edge `#1F5A3A`

Field colour

Carnival violet #5A2EA6

Shape and size

Round, 70 mm

Finish

Satin bone white #F8F3E8

Background

Night-blue sky warming to a pink dusk glow at the horizon, left clear.

Midground

The ridge-top view: far mountains, Taal Lake with its small volcano island, and two blue slopes dropping away behind the dark edge of the park.

Foreground

Sky Eye wheel at dusk with fourteen white cabins, pink and violet lit spokes and a second rim behind for depth. It stands alone in the centre, on white A-frame legs.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**SKY RANCH TAGAYTAY**

Reverse

Wheel hub with eight cabins, line only. Lettered CAVITE · PHILIPPINES above, 4 OF 10 below.

#### 5. People’s Park in the Sky

Tagaytay City, Cavite

The domed tower and terraces crown Mount Sungay, high above the lowlands, just as visitors see them from the road.

- High indigo `#203A68`
- Zenith blue `#5AA6DC`
- Cloud white `#F8F3E8`
- Far lowland `#8FB6C4`
- Hill green `#5C9A4E`
- Tree green `#2F6B3F`
- Roof brown `#7A4A38`
- Old concrete `#C9C2B4`
- Shadow `#2C3440`
- Road grey `#8B9097`
- Stone wall `#5D5A57`

Field colour

High indigo #203A68

Shape and size

Round, 70 mm

Finish

Satin bone white #F8F3E8

Background

Zenith-blue sky fading to pale haze.

Midground

A far horizon seen from the summit: faint mountains, a strip of water, misted lowlands and two receding green belts. One cloud, a slim communications mast, the park road and the green hillside.

Foreground

The hilltop complex from the site photos: domed tower, brown hipped-roof pavilion with white eaves, and the old concrete terraces. In front, the white hillside letters PEOPLE’S PARK IN THE SKY stand on their frame.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**PEOPLE’S PARK IN THE SKY**

Reverse

Domed tower and roof inside a compass ring. Lettered CAVITE · PHILIPPINES above, 5 OF 10 below.

#### 6. Kaybiang Tunnel

Ternate–Maragondon, Cavite

The white portal opens under rock and jungle, with a point of daylight waiting at the far end.

- Carbon `#1C1F24`
- Morning sky `#8ECBE8`
- Road grey `#8A9196`
- Portal white `#F5F3EE`
- Portal shade `#C9C8C2`
- Rock face `#A39D92`
- Rock shade `#777168`
- Deep jungle `#1F5130`
- Jungle green `#3B8146`
- Sunlit leaf `#7FB44F`
- Bore black `#121418`
- Lining grey `#6D7378`
- Lane orange `#F39A2B`
- Kerb yellow `#FFD23F`

Field colour

Carbon #1C1F24

Shape and size

Hexagon, 70 mm high and 63 mm wide

Finish

Satin bone white #F8F3E8

Background

Open grey road in front and a small patch of morning sky above the trees.

Midground

Jungle climbing Mount Palay-Palay in two greens, with the bare rock face just above the tunnel.

Foreground

The white portal from the site photos, with its name board reading KAYBIANG TUNNEL. Rings of lining, ceiling lamps and yellow kerbs step back to a small point of daylight at the far end. Double orange lines and white dashes rush toward the viewer; dense leaves frame both sides. No vehicles or people.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**KAYBIANG TUNNEL**

Reverse

Tunnel through the mountain in cross-section. Lettered CAVITE · PHILIPPINES above, 6 OF 10 below.

#### 7. Mt. Pico de Loro

Maragondon / Ternate, Cavite

The monolith towers over the summit grass, with the land fading away to a far horizon.

- Volcanic plum `#3B2347`
- High sky `#4FA3DC`
- Horizon haze `#E2F1F6`
- Far range `#A9C8D8`
- Lowland mist `#BCD8C4`
- Distant hills `#86B49A`
- Forest ridge `#4F9159`
- Deep forest `#2C6440`
- Pearl rock `#F3EFE8`
- Rock shade `#978A7E`
- Withered green `#A2A86C`
- Olive shade `#7D8850`
- Rock mid tone `#D6CCBF`
- Rock deep `#695D56`

Field colour

Volcanic plum #3B2347

Shape and size

Hexagon, 70 mm high and 63 mm wide

Finish

Satin bone white #F8F3E8

Background

High blue sky fading into pale haze at a raised horizon.

Midground

Six receding layers seen from above: a line of sea, low far range, misted lowland, distant hills, then forest ridges that grow darker and nearer. Clouds shrink toward the horizon.

Foreground

The flat-topped monolith from the site photo, now the full height of the field: a broad faceted tower in four stone tones, pearl on the lit side to deep brown-grey in shade, with a grassy crown above the horizon, boulders and trees at its foot. Withered-green summit grass in front. No people.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**MT. PICO DE LORO**

Reverse

Monolith outline standing on the ridge line. Lettered CAVITE · PHILIPPINES above, 7 OF 10 below.

#### 8. Boracay de Cavite

Katungkulan Beach Resort, Ternate, Cavite

The headland drops to a sheer cliff on the right, and the grey-sand beach curves all the way to its foot.

- Cove teal `#0C6170`
- Soft sky `#A9D3E6`
- Pale light `#F1F4EE`
- Far water `#7FBCCB`
- Near water `#2F9AA8`
- Headland green `#3F7A45`
- Lit foliage `#6DA455`
- Cliff stone `#B39A7C`
- Cliff shade `#7D6752`
- Fine grey sand `#DDD3C2`
- Wet sand `#B9AB97`
- Foam `#FFFFFF`
- Sandy brown `#C8A47A`

Field colour

Cove teal #0C6170

Shape and size

Round, 70 mm

Finish

Satin bone white #F8F3E8

Background

Soft overcast sky above water that deepens from pale at the horizon to teal near shore.

Midground

Corregidor as a faint, tiny profile on the left horizon, two clouds and light ripples.

Foreground

The green headland comes in from the right, stepping down to a sheer stone cliff at the sea, as in the site photo. The grey-sand beach sweeps in a long curve from the foreground to its foot, with white foam, wet sand and the low, sandy-brown beach house tucked against the trees. No people.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**BORACAY DE CAVITE**

Reverse

Cliff outline beside two wave lines. Lettered CAVITE · PHILIPPINES above, 8 OF 10 below.

#### 9. Bonifacio Trial House

Maragondon, Cavite

Two of the five windows are lit, for Andres and Procopio Bonifacio; the reverse holds two empty chairs.

- Mourning brown `#2F1B19`
- Overcast blue `#8FA9B8`
- Last light `#ECDCBC`
- House green `#3F9A74`
- Shaded green `#2B7257`
- Capiz lit `#FFDF94`
- Capiz unlit `#C9DCCB`
- Roof brown `#7A4E40`
- Roof shade `#573529`
- Lime wall `#D9CDB6`
- Wall shade `#AB9D86`
- Deep opening `#33302F`
- Tree green `#3D6B3B`
- Street grey `#8F9092`

Field colour

Mourning brown #2F1B19

Shape and size

Hexagon, 70 mm high and 63 mm wide

Finish

Satin bone white #F8F3E8

Background

Overcast blue paling to last light; no sun, birds or flag.

Midground

A coconut palm and trees behind, and the street running past at an angle.

Foreground

The house from its corner, as in the site photo: overhanging green timber upper floor, capiz windows with grille panels below, brown roof with deep eaves, and a pale lime-washed ground floor. The street fence runs in front: low stone wall, posts and iron grille, then a planter wall and the green double gate. Two windows are lit, for Andres and Procopio.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**BONIFACIO TRIAL HOUSE**

Reverse

Two empty chairs on one line. Lettered CAVITE · PHILIPPINES above, 9 OF 10 below.

#### 10. Balite Falls

Amadeo, Cavite

The falls drop in two tiers, from a rocky pool above to the wide teal pool below; coffee, Amadeo’s other pride, is on the reverse.

- Coffee-leaf green `#143F2B`
- Pool light `#3CB5A8`
- Pool deep `#0D6B6C`
- Forest dark `#1F4A30`
- Forest leaf `#4C8F43`
- Sunlit leaf `#8CC152`
- Wet rock `#3F4540`
- Rock face `#6F7568`
- Mossy rock `#5C7A3E`
- Falls white `#F7FDFF`
- Water shade `#BFE3E6`

Field colour

Coffee-leaf green #143F2B

Shape and size

Round, 70 mm

Finish

Satin bone white #F8F3E8

Background

Open teal pool, light near the falls and deep green-blue toward the viewer.

Midground

Dark forest wall with leafy crowns, sunlit leaves above the ledge, and quiet ripples.

Foreground

Two clear tiers. The upper falls sit back on paler rock and land in a small rocky pool; the water then spills over a nearer, darker ledge as a curtain, a wide veil and two streams into the main pool. A nearer mossy cliff with ferns and a small cascade frames the right side.

Border

Solid white edge and a white ring around the centred picture, the same on all ten.

Inscription

**BALITE FALLS**

Reverse

Coffee branch over a water line. Lettered CAVITE · PHILIPPINES above, 10 OF 10 below.

### Final check

Every medal passed for spelling, overlap, clipping and landmark features. Clear field is the share of the picture left as open background; the brief asks for at least 15–20%.

| Landmark | Shape | Field colour | Title height | Clear field |
| --- | --- | --- | --- | --- |
| **Aguinaldo Shrine** | Hexagon | Oxblood | 3.3 mm | 46% |
| **Tagaytay Ridge & Picnic Grove** | Round | Lake blue | 3.1 mm | 39% |
| **Corregidor Island** | Hexagon | Midnight navy | 3.3 mm | 21% |
| **Sky Ranch Tagaytay** | Round | Carnival violet | 3.5 mm | 43% |
| **People’s Park in the Sky** | Round | High indigo | 3.5 mm | 23% |
| **Kaybiang Tunnel** | Hexagon | Carbon | 3.3 mm | 28% |
| **Mt. Pico de Loro** | Hexagon | Volcanic plum | 3.3 mm | 25% |
| **Boracay de Cavite** | Round | Cove teal | 3.5 mm | 41% |
| **Bonifacio Trial House** | Hexagon | Mourning brown | 3.3 mm | 27% |
| **Balite Falls** | Round | Coffee-leaf green | 3.5 mm | 20% |

### Before striking

1. Have someone who knows each site approve the drawings. All ten now follow supplied site photographs, but they are simplified, and small features have been left out or moved for clarity.
2. Clear the Aguinaldo flag. Republic Act 8491 bars printing the Philippine flag on articles of merchandise. Ask the National Historical Commission before striking or selling this medal; a flag-free version is in the artwork files.
3. Have the maker match the hex colours to their enamel chart and confirm the depths above.
4. Test the bone-white coat for chips and yellowing.
5. Strike samples of Balite Falls (least open space), Sky Ranch (thin spokes), the Trial House (fence bars), Corregidor (many small windows), Kaybiang Tunnel (tiny name board), and Tagaytay Ridge (longest title).
