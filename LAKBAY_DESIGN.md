# Lakbay: design implementation spec for Claude Code

Build the Lakbay app UI so it matches this spec one to one. This file has every value: colors, type, positions, copy, states and motion. The folder `lakbay-design/` beside it has pictures and vector art to compare with and copy from.

---

## 0. Read this first

### 0.1 Medal images: use the project's own, never the design's

> **The medal images already live in this project, in their own folder. Use only those files.**

1. The folder is **`Cavite medals final artwork/`** at the project root. Report the file you matched to each landmark in section 9.1 before you write UI code.
2. Do **not** copy, trace, recolor, redraw or generate medal artwork from this design. That covers the pictures in `lakbay-design/`, the live canvas and any screenshot.
3. In `lakbay-design/` every medal is a flat shape marked **PROJECT MEDAL**. It shows position and size only. Put the project's image there, scaled to fit inside the box, with its aspect ratio kept.
4. Do not apply this design's palette to the medal images. Show them in their own colors.
5. **Not collected yet:** use the project's own locked version if it has one. If it doesn't, show the project's image in greyscale. Never use a different picture.
6. **If a medal image is missing, stop and ask.** Use the "picture missing" shape (section 5.8) in the meantime. Do not substitute one.

Everything *around* a medal does follow this design: size, position, rim, shine, flip, captions and the reveal animation.

### 0.2 Other rules

- Where this file and a picture disagree, this file wins. Where this file and existing app code disagree on looks, this file wins. Keep the app's existing data, navigation, networking and account logic.
- Copy every word exactly as written, including punctuation and curly quotes. Text marked *sample* comes from real data at run time.
- Do not add elements, shadows, gradients, icons or animations that are not listed here.
- Do not leave framework defaults showing. The old build had leftover Material purple in the navigation bar and progress bar.
- **Two backgrounds only.** Every screen, bottom sheet and navigation bar is bone white in light mode or jet black in dark mode. No tinted grey, no Material surface tint. The scanner is jet black in both modes.
- Turn off Android dynamic color, so the wallpaper can't change the palette.
- This file replaces every earlier Lakbay design file. If an older `LAKBAY_THEME.md` or `lakbay-theme/` folder is still in the project, ignore it.
- If something is unclear or impossible in this project, ask. Do not guess.

### 0.3 How to work

This file is long. Read sections 0 to 7 first, then one screen of section 8 at a time.

1. Inspect the project. Name its UI framework, theme files, navigation, map library, fonts and medal folder.
2. Write a short plan that maps each screen in section 8 to an existing file or a new one. Wait for approval.
3. Build in this order: tokens and fonts, shared components (section 5), screens (section 8), motion (section 7), accessibility (section 6).
4. For each screen, read its table in section 8 and open both pictures in `lakbay-design/screens/`: `Name.png` is light, `NameDark.png` is dark. Read one screen at a time.
5. Check each screen as section 10 describes before you start the next one.

### 0.4 What is in `lakbay-design/`

| Path | Use |
|---|---|
| `screens/*.png` | Every screen at 2x in light and dark. A name ending in `Dark` is the dark version |
| `html/*.html` | The same screens as HTML, for exact structure, colors and keyframes. Reference only, not code to ship |
| `svg/icons/` | 24 × 24 icons, 2 px round strokes. Recolor per use |
| `svg/mascot/` | The salakot pin character, plain and holding a map, for light and dark |
| `svg/map/` | Map pins, the same in both modes |
| `svg/toast/` | Toast icons for light and dark |
| `svg/reveal/light/`, `svg/reveal/dark/` | Layers of the medal reveal animation |
| `svg/medal-secret-alley.svg`, `svg/medal-failed-light.svg`, `svg/medal-failed-dark.svg` | Hidden scene, and the loading error picture |
| `reveal-confetti.json` | The 34 confetti pieces: shape, size, path, delay and colors |
| `map/` | Color references for the two map styles. Do not ship them |
| `medal-placeholders/` | The PROJECT MEDAL shapes used in the pictures. Do not ship them |
| `lakbay-tokens.json` | Section 2 as W3C design tokens |
| `reveal-light.mp4`, `reveal-dark.mp4` | The reveal at 720 × 1600, 60 fps, with a placeholder medal |

The launcher icon is in `lakbay-app-icon/`, see section 11.

If the folder is missing, ask for it. The mascot and the reveal box cannot be rebuilt from text alone.

---

## 1. Units, screen size and insets

- The design frame is **390 × 844**. 1 design px = **1 dp** (Android), 1 pt (iOS), 1 CSS px (web). Text px = **sp**, so it grows with the system text size.
- Coordinates in section 8 are `x, y` from the top left of the **physical screen**, edge to edge.
- **Top:** the design keeps 44 clear for the status bar. On a real device, use `status bar inset + (y - 44)`. Draw backgrounds behind the status bar. Status icons are dark in light mode, light in dark mode, and always light on the scanner.
- **Bottom:** the navigation bar is 84 high, which is 64 of content plus 20 for the system gesture area. Replace the 20 with the real inset.
- **Other widths:** keep side margins and heights fixed and let content stretch. Text wraps on its own. Never scale the whole layout.
- **Shorter screens or larger text:** the content scrolls. Never clip or shrink it.
- Screens taller than 844 in section 8 are scrolling pages drawn in full.

---

## 2. Design tokens

Define these once in the theme. Use token names in components, not raw hex values.

### 2.1 Color

**Palette**

| Name | Hex |
|---|---|
| `indigo` | `#3B3978` |
| `violet` | `#8378AD` |
| `mauve` | `#B1A1C9` |
| `lavender` | `#D3D6F6` |
| `pink` | `#F7BFE0` |
| `white` | `#FFFFFE` |
| `bone` | `#F9F6EE` |
| `jet` | `#030303` |

**Roles.** Use these names in the app. Use `values` and `values-night`, or light and dark color schemes in Compose, whichever the project already uses.

| Role | Light | Dark | Use |
|---|---|---|---|
| `background` | bone | jet | Screens, sheets, navigation bar |
| `text.primary` | jet | white | Headings, body |
| `text.secondary` | indigo | mauve | Supporting text, inactive tab and nav item, placeholder |
| `text.link` | indigo | lavender | Links, active nav item, label and 2 px border of outline buttons |
| `text.error` | jet | pink | Form errors, always with the icon |
| `surface.card` | lavender | indigo | Cards, map banners, photo slot |
| `text.onCard` | jet | white | |
| `text.onCardSecondary` | indigo | lavender | |
| `surface.field` | white | jet | Inputs, search bar, map controls, Google button |
| `border.control` | violet | violet | 1 px border of the fields above |
| `action.primary` | indigo | pink | Main button |
| `text.onPrimary` | white | jet | |
| `action.disabled` | lavender | indigo | Button until a form is ready |
| `text.onDisabled` | indigo | lavender | |
| `action.danger` | pink | pink | Delete button when ready. Label jet |
| `alert.background` | pink | pink | Sign-in error box. Text and icon jet |
| `accent` | pink | pink | Collected markers, avatar, medal rims |
| `tab.indicator` | indigo | pink | 3 px line under the active tab |
| `slot.empty` | lavender, violet line | jet, violet line | Empty medal case slot |
| `skeleton` | lavender | indigo | Loading shapes |
| `divider` | indigo at 24% | lavender at 26% | Lines between rows, top of the navigation bar |
| `scrim` | jet at 64% | jet at 64% | Behind a dialog |

- Dark bottom sheets have a 1 px violet line along the top edge, so they stand out from the dark map.
- Error icon: in light mode a jet line on a pink circle. In dark mode a pink line with no fill.

### 2.2 Type

Fonts: **Jost** 600 for headings and medals, **Roboto** 400, 500 and 700 for the rest, **Source Serif 4** 400 for article paragraphs only. All three are on Google Fonts. Bundle them in the app.

| Token | Font | Size / line height |
|---|---|---|
| `display` | Jost 600, letter spacing -0.02em | 118 / 130 |
| `heroLg`, `heroSm` | Jost 600, letter spacing -0.02em | 72 / 84, 58 / 66 |
| `titleXl` | Jost 600 | 34 / 40 (medal name), 34 / 39 (article title) |
| `titleLg` | Jost 600 | 32 / 37 |
| `titleMd` | Jost 600 | 24 / 29 |
| `titleSm` | Jost 600 | 20 / 26, 22 / 27 |
| `body` | Roboto 400 | 16 / 24 |
| `label` | Roboto 500 | 16 / 22 |
| `bodySm` | Roboto 400 | 15 / 22 |
| `caption` | Roboto 400 | 14 / 20 |
| `nav` | Roboto 500, active 700 | 13 / 18 |
| `article` | Source Serif 4 400 | 19 / 31 |

Letter spacing is 0 unless listed.

### 2.3 Space, corners, shadow

- Spacing: 4, 8, 12, 16, 20, 24, 32. Side margin is 24 on forms and text pages, 20 on grids and bottom sheets, 16 on map controls and toasts.
- Corners: inputs 10, buttons, banners and toasts 12, cards 16, bottom sheets 20 on the top corners only.
- Shadow: none, anywhere. Everything is flat.

### 2.4 Basic motion

| Token | Duration | Curve |
|---|---|---|
| `press` | 120 ms | ease-out |
| `toastIn` / `toastOut` | 240 / 160 ms | `cubic-bezier(.2,.8,.2,1)` / ease-in |
| `flip` | 700 ms | `cubic-bezier(.3,.8,.3,1)` |
| Skeleton pulse | 1600 ms, repeats | ease-in-out, opacity 1 to 0.45 to 1 |
| Spinner | 1000 ms, repeats | linear, one full turn |

### 2.5 Light and dark mode

- The Profile menu has an **Appearance** row that shows the current choice: Same as phone, Light or Dark.
- The Appearance screen has three radio choices: **Same as phone** (default), **Light**, **Dark**. A choice applies at once, is saved on the phone and survives a restart. Use `AppCompatDelegate.setDefaultNightMode` or the project's equivalent.
- Switching must not reset the map position, a half-filled form or the scroll position.
- The launch screen follows the mode, so the app never opens with a white flash in dark mode.

---

## 3. Navigation

| From | Action | To |
|---|---|---|
| Welcome | Sign up / Sign in | Sign up / Sign in |
| Sign up | Sign up (when ready) | Collection, new collector |
| Sign in | Sign in (when ready) | Signing in, then Map |
| Sign up, Sign in | Back arrow | Welcome |
| Map | Search field | Map, search landmarks |
| Map | Scan QR code | Scanner |
| Scanner | Valid code | Medal reveal |
| Scanner | Enter code by hand | Enter code |
| Enter code | Check code (when ready) | Medal reveal |
| Medal reveal | View medal case / Close | Medal case / Map |
| Medals, Medal case, Search | Tap a landmark | Its medal detail page. Every landmark uses the Aguinaldo Shrine layout with its own content |
| Profile | Rows | Edit profile, Change password, Offline map, Appearance |
| Profile | Medals row | Medal case |
| Profile | Delete account | Delete dialog |
| Profile | Sign out | Welcome |

**The bottom navigation bar shows on Map, search, Medals and Medal case only.** Hide it on Profile, every page under Profile, the scanner, the reveal, medal detail, and all sign-in screens.

---

## 4. Map

- Keep the project's map library and tiles. Make one map style per mode and switch it when the mode changes. Keep the camera position.

| Layer | Light | Dark |
|---|---|---|
| Land | bone | jet |
| Water | lavender | indigo |
| Roads | mauve | violet |
| Dotted borders | violet | violet |
| Place names | jet with a bone halo | white with a jet halo |

- Pins come from `svg/map/`. The pin shape matches the medal's shape: hexagon or circle. The tip of the pin is the exact location.

| Pin | Size | Look, the same in both modes |
|---|---|---|
| Open | 38 × 47 | White, 3 px indigo line, indigo dot radius 5 |
| Collected | 38 × 47 | Pink, 3 px jet line, jet check mark |
| Selected | Open pin × 1.35 | Indigo, 4 px white line, white dot radius 6 |
| Group | Circle, radius 21, 3 px white line | Indigo, number in Jost 600 18, white |
| Selected group | Circle, radius 25, 5 px pink line | Indigo, number in Jost 600 21, white |

- Group pins that would overlap. Tapping a group opens a sheet that lists its landmarks.
- My location: a dot of radius 9 with a 3 px line. Indigo with a white line in light mode, lavender with a jet line in dark mode. With weak GPS, add an accuracy circle of radius 74 in the same color: 16% fill and a 2 px line dashed 6 and 6.
- **Controls sit 16 above the bottom sheet and move with it.** Left: one box with zoom out, zoom in and map credits. Right: a separate box that centers the map on me. Each button is 48 × 48, the box is `surface.field` with a 1 px `border.control` border and corners of 12.
- "Map credits" must open the attribution that the map and tile providers require.
- The pictures use still images of the map. Do not ship them.

---

## 5. Components

### 5.1 Buttons

Minimum height **52**, corners 12, padding 12 × 18, `label` text, icon 22 with a gap of 10, centered.

| Kind | Background | Text | Border |
|---|---|---|---|
| Primary | `action.primary` | `text.onPrimary` | none |
| Secondary | none | `text.link` | 2 `text.link` |
| Secondary, strong (Share on the reveal, Enter code by hand when the camera is blocked) | none | `text.primary` | 2 `text.primary` |
| Google | `surface.field` | `text.primary` | 1 `border.control` |
| Not ready | `action.disabled` | `text.onDisabled` | none |
| Delete, when ready | `action.danger` | jet | none |
| Text | none | `text.link`, or `text.error` for Delete account | none, minimum height 48 |

- The icon inside a button has the same color as its text.
- The Google button says **Continue with Google**. Add Google's official logo, following their branding rules. There is no Apple button.
- Icon-only buttons are 48 × 48 with a 24 or 26 icon.

### 5.2 Text field

- Label above: Roboto 500 16 / 24, gap 6. Field: height 52, `surface.field`, 1 px `border.control`, corners 10, padding 14, 16 text.
- Error: border 2 px `text.error`. In light mode add a 4 px pink ring outside the border. Below the field, gap 6: the `error-circle` icon at 18, gap 6, message in 14 / 20 `text.error`.
- Placeholder text is `text.secondary`.
- Password fields have a 48 × 48 eye button inside on the right, which shows or hides the text.
- While submitting: background `background`, not editable.

### 5.3 Navigation bar

`background` with a 1 px `divider` along the top, 84 high, three equal items: **Map**, **Medals**, **Profile**. Icon 26, gap 3, `nav` text. Active: `text.link`, bold, filled icon with a `background` center. Inactive: `text.secondary`, outline icon. No pill or highlight behind the active item. Icons: `nav-map`, `nav-medals`, `nav-profile`.

### 5.4 Collection header

- **Title row:** "Medals" on the left and the count on the right, on one baseline.
- **Progress markers:** 10 shapes in one row, not a progress bar. The drawing is 342 × 32 and starts at x 20. Marker centers are at `16 + 34 × i` across and 16 down. Circles have radius 12. Hexagons span 22 × 26. Lines are 2 px.
  - Each marker has the shape of that landmark's medal, collected ones first.
  - Collected: pink fill. The line is indigo in light mode and pink in dark mode.
  - Not collected: no fill, `border.control` line.
- **Tabs:** Collection and Medal case, equal width, 48 high. Active: bold `text.primary` with a 3 px `tab.indicator` line below. Inactive: `text.secondary`.

### 5.5 Medal in the collection grid

- Two columns, side margins 20, column gap 14, rows 226 apart, first row at y 214.
- The medal box is 134 high. A circle medal is 134 × 134, a hexagon medal 121 × 135, centered. Then a gap of 8, the name in Roboto 700 16 / 21 centered on up to 2 lines, a gap of 2, and a 14 / 20 status line.
- Status: collected shows a 16 check and "Collected Dec 6" in `text.link`. Not collected shows "38 km away" in `text.secondary`.
- No card, border or background.

### 5.6 Medal case

- `background`. Slots in rows of 3, 2, 3, 2. Centers across: 79, 195, 311, then 137, 253. Rows start at y 222 and are 108 apart. A circle slot is 106, a hexagon slot 96 × 107.
- When the case is empty, slots are 84 (circle) or 76 × 84 (hexagon) and rows are 85 apart.
- Empty slot: `slot.empty` fill, 2 px violet line, the shape of that landmark's medal.
- Filled slot: the project's medal with a 3 px `accent` rim outside its edge.

### 5.7 Medal rim

Some medals have an `accent` rim that follows their outline: 3 in the case and on Profile, 4 on medal detail, 5 on the reveal. Medals in lists and in the collection grid have none. Draw it as the medal's own silhouette, slightly larger, behind the image. Take the silhouette from the project image's transparency.

### 5.8 Hexagon shape

For the avatar, empty slots and missing pictures. View box `0 0 100 111`:

```
M56 2.500 L93 24 Q99 27.500 99 34 L99 77 Q99 83.500 93 87 L56 108.500 Q50 111.500 44 108.500 L7 87 Q1 83.500 1 77 L1 34 Q1 27.500 7 24 L44 2.500 Q50 -.5 56 2.500 Z
```

- **Avatar:** `accent` hexagon, initials in Jost 600 jet, about 38% of the width. A user photo is cropped to the hexagon.
- **Picture missing:** `skeleton` hexagon or circle, `background` circle inside, simple picture icon in `text.secondary`.

### 5.9 Bottom sheet, dialog and banner

- **Sheet:** full width, `background`, top corners 20, padding 24 top and 20 sides, no handle and no shadow. It sits on the navigation bar.
- **Dialog:** the same sheet at the bottom of the screen over the `scrim`, with a 48 × 48 close button at the top right.
- **Map banner:** `surface.card`, text `text.onCard`, corners 12, margins 16, at y 114, padding 12 × 14, icon 24, gap 12.

### 5.10 List rows

- **Profile rows:** minimum height 64, icon 24 `text.link`, gap 16, 16 / 22 text, chevron 20 `text.secondary`. A 1 px `divider` between rows, none after the last.
- **Search rows:** minimum height 76, medal 56, gap 14, name Roboto 500 16 / 21, details 14 `text.secondary`, check 22 if collected. A 1 px `divider` under each row.

### 5.11 Toasts

| | Light | Dark |
|---|---|---|
| Background | indigo | lavender |
| Text and close icon | white | jet |
| Icon shape and action text | pink | indigo |

16 / 22 text, corners 12, minimum height 60, padding 8 / 8 / 8 / 16, gap 12, no shadow. Icon 28 from `svg/toast/`. The action is Roboto 700 16. The close button is 44 × 44.

| Type | Icon | Example | Action | Stays |
|---|---|---|---|---|
| Success | `success` | Profile saved | Undo | 6 s |
| Medal | Project medal, 36 | Sky Ranch Tagaytay added | View | 6 s |
| Info | `info` | Offline map updated | none | 4 s |
| Warning | `warning` | Weak GPS. Move to open sky | none | Until it clears |
| Waiting | `waiting` | Scan saved. It syncs when you’re online | none | 6 s |
| Error | `error` | Your photo didn’t upload | Try again | Until closed |

- 16 from the sides and 16 above the navigation bar or sheet.
- One at a time. A new toast replaces the old one. An error stays until it is closed, and newer toasts wait.
- Pause the timer while a finger or screen reader is on the toast.
- It enters by fading in and moving up 16, using `toastIn`.
- Form errors go under the field, never in a toast.

### 5.12 Loading

- **Skeleton:** `skeleton` shapes that match the content's real sizes, corners 6 on bars, pulsing.
- **Spinner:** a ring at 30% opacity and a quarter arc at full opacity, 3 px round line.

### 5.13 Mascot and hero art

The mascot is a map pin wearing a salakot. Use `svg/mascot/`: the `light` files on bone, the `dark` files on jet. In dark mode the arms and legs are lavender and the hat is violet, or they would disappear. Do not redraw it. The plain light version:

```svg
<svg xmlns="http://www.w3.org/2000/svg" width="96" height="126" viewBox="146 362 98 126"><g stroke="#030303" stroke-linecap="round" stroke-linejoin="round">
<path d="M186 462 L181 482 L172 484 M205 462 L214 478 L223 475" fill="none" stroke="#030303" stroke-width="6"></path>
<path d="M170 430 Q156 434 153 421 M221 428 Q234 420 236 406" fill="none" stroke="#030303" stroke-width="6"></path>
<path d="M195 468 C182 452 167 440 167 418 A28 28 0 0 1 223 418 C223 440 208 452 195 468 Z" fill="#FFFFFE" stroke-width="5"></path>
<path d="M153 403 Q174 372 195 366 Q216 372 237 403 Q195 413 153 403 Z" fill="#3B3978" stroke-width="5"></path>
<path d="M178 385 Q195 391 212 385" fill="none" stroke="#F7BFE0" stroke-width="3"></path>
<path d="M187 421v3 M204 421v3" fill="none" stroke-width="6"></path>
<path d="M188 434 Q196 442 204 433" fill="none" stroke-width="4"></path></g></svg>
```

**Sign-in hero** (`background`, height H, same as the page below it):

| | Large, H 336 (Sign in, Signing in) | Small, H 272 (Sign up), H 264 (Sign in error) |
|---|---|---|
| Title | `heroLg`, top 38, centered | `heroSm`, top 38, centered |
| Medals | circle 196, hexagon 178 wide, top H - 172 | circle 168, hexagon 152 wide, top H - 128 |
| Left medal | x -54, rotated -8° | same |
| Right medal | 14 lower, bleeds off the right by 54 (circle) or about 19 (hexagon), rotated 8° | same, about 20 for a hexagon |
| Mascot | centered on x 195, scale 1.3, feet 3 above the bottom edge | same, scale 1 |
| Speech bubble | x 226, top H - 208, height 38 | x 226, top H - 146, height 38 |

- The bubble is indigo in both modes, fully rounded, rotated -6°, with a small tail at the bottom left. Its text is Jost 600 21, white.
- Sign in: Aguinaldo Shrine on the left, Sky Ranch on the right, bubble "Kumusta!".
- Sign up: Corregidor on the left, Tagaytay Ridge on the right, mascot holding the map, bubble "Mabuhay!".
- The hero clips whatever goes past its edges.

**Welcome hero** (H 580): wordmark "Lakbay" in `display`, top 44, centered.

| Medal | Box | x, y | Rotation |
|---|---|---|---|
| Aguinaldo Shrine | 161 wide | -46, 196 | -8° |
| Tagaytay Ridge | 164 | 268, 206 | 9° |
| Sky Ranch | 206 | -62, 378 | -6° |
| Corregidor Island | 187 wide | 248, 384 | 7° |

A dotted route runs behind the medals: 4 px round `text.primary` line, dash 1, gap 11, frame 390 × 580:

```
M100 250 C160 200 235 205 232 252 C229 290 178 282 190 246 C205 205 262 215 300 262
M282 330 C240 350 150 330 130 350
M118 500 C150 540 200 515 218 490
M240 482 C262 470 270 460 290 456
```

The mascot stands in the middle, 98 wide, at 146, 362. Its bubble says "Tara na!" at 128, 302, with text in Jost 600 24.

---

## 6. Behavior

### 6.1 Forms

- **The main button is greyed out and does nothing until every field is valid.** There is no "Fix 3 fields" message.
- A field's error appears when the person leaves it, and disappears as soon as they edit it.

| Field | Valid when | Message |
|---|---|---|
| Name | not empty | Enter your name |
| Email, empty | | Enter your email |
| Email, nothing before the @, or no @ | | Add the name and @ sign, like name@email.com |
| Email, incomplete after the @ | matches `^[^@\s]+@[^@\s]+\.[^@\s]{2,}$` | Finish the address after the @, like name@email.com |
| Password, sign in | not empty | Enter your password |
| Current password | not empty | Enter your current password |

- **New passwords** show two rules under the field: "At least 8 characters" and "At least one number".
  - Not checked yet: empty circle, `text.secondary`. Met: filled `text.link` circle with a `background` check, `text.link` text.
  - Missing after leaving the field: filled `text.error` circle with a `background` cross. The text gains ", still missing".
- **Wrong password:** an `alert.background` box at the top with jet text and icon, "That email and password don’t match. Change the password to try again. You have 2 tries left." The number is *sample*. The button stays grey until something changes.
- **Edit profile and Change password:** the save button stays grey until something changed and everything is valid.
- Allow pasting and password managers in every field.

### 6.2 Profile photo

**Upload photo** opens the system picker. Accept JPG and PNG up to 5 MB. After picking: show the picture in the hexagon, change the button to **Change photo** and show **Remove**. The line below reads "JPG or PNG, up to 5 MB". Errors replace it, in `text.error`: "Choose a JPG or PNG picture" or "That picture is over 5 MB. Choose a smaller one".

### 6.3 Delete account

- A dialog. The label reads "Type 'username' to confirm", and the line below is "Your username is Demo Collector" (*sample* name).
- **Delete account** stays grey until the text equals the username, ignoring capitals and outer spaces. Otherwise, after leaving the field: "That doesn’t match your username".
- Only the X or the system back gesture closes it. There is no "Keep my account" button.

### 6.4 Marker code

- 8 separate boxes, 56 high, equal width, 6 apart, with 8 more between the 4th and 5th. Text is Roboto 700 24, centered.
- Typing moves to the next box. Backspace in an empty box clears the previous one and moves there. Pasting fills all the boxes.
- Letters become capitals, the letter O becomes zero, and anything else is dropped.
- Empty boxes have the error border from 5.2, filled ones the normal border. A counter reads "6 of 8".
- Messages: "Enter the last 2 characters. Codes use zero, never the letter O." When full: "All 8 characters entered. Ready to check." in `text.link`.

### 6.5 Search

- Matches landmark name or town, ignoring capitals, on every keystroke. Sorted by distance.
- The heading changes: "10 landmarks, closest first", "3 matches for “Tagaytay”", "1 match for “Kawit”", "No match for “Rizal Shrine”".
- An X clears the text. The list scrolls inside the sheet and the map stays visible above.

### 6.6 Scanning

- The scanner is jet in both modes, with white text. Corners are pink. The sheet at the bottom follows the mode.
- A scan made offline is saved and sent later. The medal then shows an `accent` badge with the `cloud-upload` icon and "Waiting to sync".
- Offline: the map shows its saved copy, scanning works, and Directions is greyed out with the reason below it.

### 6.7 Medal detail: flip, shine and secret

The medal is 216 × 240 at 87, 96 (hexagon). A circle medal is 240 × 240, centered. **The medal is the control. There is no flip button.**

**Flip.** Tapping turns it 180° around its vertical axis with `flip`, perspective 800. Tapping again turns it back.

**Back side.** The same in both modes: the medal's silhouette in indigo, a pink rim, and a thin pink line 9 inside the edge. Centered text, with baselines from the top of the medal:

| Baseline | Text | Style |
|---|---|---|
| 70 | June 12, 1898 | Jost 600 21, pink |
| 91, 108 | Independence declared / in this house | Roboto 14, lavender |
| 121 | short line, 40 wide, 1.5 thick | pink |
| 143 | Demo Collector *(sample)* | Roboto 700 14, lavender |
| 160 | Medal 1, Dec 6, 2026 *(sample)* | Roboto 14, lavender |
| 178 to 214 | tiny door, 26 × 36, touch area 48 × 48 | indigo fill, pink line |

**Shine.** A soft white diagonal gloss moves with the phone's tilt.

- Read the rotation or gravity sensor at about 60 Hz while the screen is visible. Stop when it isn't.
- The starting angle is however the person holds the phone when the page opens. Let it drift toward the current angle by 0.4% per reading.
- `x = clamp(-0.35 + roll / 22°, -1, 1)`, `y = clamp(pitch / 28°, -1, 1)`. Roll is left and right, pitch is forward and back, both measured from the starting angle.
- Each frame, move the shown values 12% of the way to the target. Then `s = x + 0.4y`.
- **Lean:** rotate `(x + 0.35) × 11°` around the vertical axis and `-y × 9°` around the horizontal axis.
- **Gloss:** a gradient at 112°, three times the medal's width, clipped to the medal. White opacity at each stop, multiplied by the strength below:

| Stop | 39% | 44% | 49% | 51% | 55% | 58% | 60% | 62% | 64% |
|---|---|---|---|---|---|---|---|---|---|
| Opacity | 0 | .25 | 1 | .9 | .25 | 0 | 0 | .4 | 0 |

| Layer | Strength | Position (CSS `background-position` across) |
|---|---|---|
| Whole front | 0.62 | `50 - 35s` % |
| Round picture area only, circle of radius 84 at 108, 119 | 0.55 | `50 + 32s` %, so it moves the other way |
| Back | 0.20 | `50 + 35s` % |

- The second layer fits a medal with a round picture inside a frame. Match the circle to the project's image. If the medal has no such area, leave the layer out.
- When the page opens, wait 500 ms, sweep the target to `x = 1`, then return to `-0.35` at 1300 ms. Do this once, as a hint that the medal responds.
- No sensor: follow a finger dragged over the header instead.

**Secret (Aguinaldo Shrine only).** Three taps on the tiny door:

| Tap | Medal | Line under the name |
|---|---|---|
| 1 | tilts -2°, short pink marks on its right | That sounded hollow |
| 2 | tilts 3°, marks on both sides | Something is moving behind it |
| 3 | swings open 108° around its left edge, using `flip` | You found the secret bowling alley! |

Behind it is `svg/medal-secret-alley.svg` at 216 × 240. Tapping that closes the door. Flipping the medal resets the count.

### 6.8 Accessibility: WCAG 2.2 AA

- Text contrast is at least 4.5:1, and 3:1 for large text and control outlines. The roles already meet this. Don't change pairs.
- Every touch target is at least 44 × 44, except the marker code boxes, which are 36 to 38 wide.
- Every icon button needs a spoken name. Section 8 gives it in round brackets.
- Headings are marked as headings, one main heading per screen. Map screens have a hidden "Map" heading.
- Announce errors at once. Announce search counts and non-error toasts politely. Focus stays where it is.
- A dialog traps focus and hides the page behind it.
- A visible focus ring for keyboards: 3 px `text.primary`, a 2 px gap in `background`, then 6 px pink.
- The progress markers are read as one item: "3 of 10 medals collected".
- Search is the accessible route to the landmarks for anyone who can't use map pins.
- At the largest text size the collection becomes one column, with the medal on the left (screen `LargeText`).
- **Reduced motion:** no flip spin, tilt, shine movement or pulse. The reveal opens on its last frame.

---

## 7. Medal reveal animation

Total **9.4 s**. The buttons work from 6.9 s, and only confetti is still falling after 7.4 s. Study `reveal-light.mp4` and `reveal-dark.mp4` first. The videos also show one flip at the end. The medal in every step is the **project's image** of the medal just earned.

### 7.1 Story

| Time | What happens | Class |
|---|---|---|
| 0 to 2.1 s | Box drops in, light beam, box shakes, box opens with a flash | `box`, `beam`, `flash` |
| 2.1 to 2.75 s | Medal rises out of the box | `item` |
| 2.65 to 3.15 s | Shine crosses the medal, small gleam top right | `ish`, `st1` |
| 3.1 to 3.36 s | Medal lifts 34 px, fills with star color and shrinks to a dot | `fil`, `mor` |
| 3.36 to 3.62 s | The dot opens into a four-point star while it makes a quarter turn. A ring spreads out | `mor`, `spn`, `puf` |
| 3.66 to 3.84 s | Star dips 16 px and flattens slightly, ready to jump | `item`, `spn` |
| 3.84 to 4.24 s | Star stretches and flies up off the top with a light trail | `item`, `spn`, `trl` |
| 4.05 to 4.75 s | View moves up, speed lines pass | `pan`, `rush` |
| 4.4 to 6.0 s | Medal falls from above the top edge, growing from 30% to 100% | `med` |
| 4.55 to 6.55 s | One slow full turn: front, back, front | `turn` |
| 6.0 to 9.1 s | Confetti, once | `conf`, `cox`, `cor`, `flu` |
| 6.2 to 7.1 s | Name, progress, card, buttons fade in | `ui0` to `ui3` |
| 6.4 to 7.0 s | Shine crosses the big medal, spikes and gleam | `msh`, `spike`, `st2`, `st3` |

### 7.2 Layers

The frame is 390 × 844. Anchor it to the top center and scale to cover the screen. Use the SVGs for the current mode. Order from back to front:

1. `background`, then `stage-1-panels`.
2. `stage-2-rays` (`burst`, pivot 195, 246) and `stage-3-floor-shadow` (`floor`, pivot 195, 408).
3. `stage-4-speed-lines` (`rush`). The percentages in its moves are of the screen height.
4. `stage-5-focus-spikes` (`spike`, pivot 195, 240).
5. **Main medal** (`med`): 250 × 250 at 70, 121, 5 px pink rim. Inside it, `turn` is the spin with perspective 900. Inside that is the tilt from section 6.7, then the flip. `msh` is the gleam, and `glo` fades in the resting shine.
   - Its back is an indigo shape with a thin pink line 13 inside the edge, the mascot (dark version) at 0.8, the person's name in Jost 600 22 pink, and "Medal 3" (*sample*) in Roboto 15 lavender.
6. Two `glint-star`s: `st2` at 286, 166, scale 1.15, and `st3` at 112, 330, scale 0.5.
7. **Confetti** from `reveal-confetti.json`. Every piece starts at 195, 246. `cox` moves it sideways, `conf` up and down, `cor` turns it and `flu` squashes it so it flutters. Start each piece's four animations late by its `delay`.
8. The text, card and buttons: `ui0` name and count, `ui1` markers, `ui2` card, `ui3` buttons.
9. **Box scene** (`pan`): `background`, with a 160-high fade above its top edge. Everything inside is in `cam`, pivot 195, 505, in this order:
   - `box-1-pile-back`, `box-2-light-beam` (`beam`, pivot 195, 0), `box-3-pile-middle`
   - from 2.1 s (`open`): `box-4-open-inside`, `box-5-flap-left` (`flapl`, pivot 140, 470), `box-6-flap-right` (`flapr`, pivot 250, 470), `box-7-rays` (`ray`, pivot 195, 480)
   - **the box's medal** (`item`): 84 × 84 at 153, 392, 2 px pink rim, with the gleam `ish`. See 7.3 for how it becomes a star
   - the box front (`box`, pivot 195, 548): `box-9-closed` until 2.1 s (`shut`), then `box-8-front-open`
   - `box-10-pile-front`, `box-11-spark-left` (`sp1`, pivot 132, 440), `box-12-spark-right` (`sp2`, pivot 262, 436), `box-13-embers` (`emb`, pivot 0, 0)
   - one `glint-star`, `st1`, at 224, 403, scale 0.6
10. `flash`: full screen white.
11. **Skip**, top right, until 6.85 s. Then **Close** top left, **Replay** top right, and the medal becomes a button.

The gleam is a white gradient at 112°, three times the medal's width. Opacity by stop: 41% 0, 45% .3, 48% .95, 51% .95, 54% .3, 57% 0, 59% 0, 60.5% .6, 62% 0. It moves from position 100% to 0%.

**Colors**

| Layer | Light | Dark |
|---|---|---|
| Background | bone | jet |
| Main box | pink with jet lines, white tape | same |
| Pile of boxes | lavender with indigo lines, fading to bone at the back | indigo with jet lines, fading to jet at the back |
| Light beam | white core, pink edge | white core, lavender edge |
| Flash and shine | white | white |
| Star, ring, trail | violet | white |
| Rays behind the medal | lavender | indigo |
| Confetti | pink, indigo, mauve, violet | pink, white, mauve, violet, lavender |

The softer shades in the box pile and the stripes behind the medal are mixes of the palette and the background. They appear only in this animation.

### 7.3 The medal becomes a star

Inside `item`, from back to front: `trl` (a trail 12 × 190 at 36, 46, star color fading to nothing at the bottom, pivot top center), `puf` (a ring 3 px thick, 6 outside the medal's box), then `spn`, which turns and squashes the medal and star together.

`mor` clips the medal and its fill `fil` to a path of 64 points. For each angle `a` from 0 to 360°, with the box as 100 × 100:

- **CIRCLE:** `50 + 54·cos a`, `50 + 54·sin a`
- **DOT:** `50 + 17·cos a`, `50 + 17·sin a`
- **STAR:** `50 + 74·sign(cos a)·|cos a|^3.3`, and the same with sin

Move every point in a straight line from one shape to the next. At 3.64 s swap to the finished `star.svg` (`str`), which looks the same and is cheaper to move. The star is white in dark mode and violet in light mode, because white would vanish on bone.

### 7.4 Keyframes

Times are in seconds. A curve listed on a keyframe runs from that keyframe to the next. No curve means linear. Medal and star pivots are their own centers unless listed above. `--x`, `--w`, `--u`, `--f` and `--r` are `x`, `swayX`, `up`, `fall` and `rotation` in `reveal-confetti.json`.

| Layer | Keyframes |
|---|---|
| `pan` | **0** none, visibility visible<br>**4.05** none, visibility visible · cubic-bezier(.45,0,.4,1)<br>**4.75** translateY(125%), visibility visible<br>**4.76** translateY(125%), visibility hidden |
| `cam` | **0** scale(1) · ease-in<br>**1** scale(1.05) · ease-in<br>**1.85** scale(1.3) · cubic-bezier(.7,0,.9,.4)<br>**2.05** scale(1.85) · cubic-bezier(.16,.9,.3,1)<br>**2.4** scale(1.7)<br>**3.8** scale(1.7) · cubic-bezier(.45,0,.4,1)<br>**4.5** scale(1.6) |
| `box` | **0** none<br>**0.3** none · cubic-bezier(.16,.9,.3,1)<br>**0.42** translateY(-20px) rotate(-4deg) · cubic-bezier(.7,0,.9,.4)<br>**0.54** scale(1.04,.94) · cubic-bezier(.16,.9,.3,1)<br>**0.68** none<br>**1** none<br>**1.08** translateX(-3px) rotate(-2deg)<br>**1.16** translateX(3px) rotate(2deg)<br>**1.24** none<br>**1.5** none<br>**1.58** translateX(-4px) rotate(-3deg)<br>**1.66** translateX(4px) rotate(3deg)<br>**1.74** translateX(-4px) rotate(-3deg)<br>**1.82** translateX(4px) rotate(3deg)<br>**1.92** scale(1.05,.93)<br>**2.1** none |
| `shut` | **0** opacity 1<br>**2.1** opacity 1<br>**2.11** opacity 0 |
| `open` | **0** opacity 0<br>**2.1** opacity 0<br>**2.11** opacity 1 |
| `flapl` | **0** rotate(70deg)<br>**2.1** rotate(70deg) · cubic-bezier(.16,.9,.3,1)<br>**2.45** none |
| `flapr` | **0** rotate(-70deg)<br>**2.1** rotate(-70deg) · cubic-bezier(.16,.9,.3,1)<br>**2.45** none |
| `beam` | **0** scaleX(0)<br>**0.6** scaleX(0)<br>**0.62** scaleX(.03)<br>**0.85** scaleX(.05) · cubic-bezier(.16,.9,.3,1)<br>**1.05** scaleX(1)<br>**1.5** scaleX(1.1)<br>**2.05** scaleX(1.5)<br>**2.12** scaleX(0) |
| `ray` | **0** scale(.1)<br>**2.1** scale(.1) · cubic-bezier(.16,.9,.3,1)<br>**2.5** scale(1) · ease-in-out<br>**2.9** scale(.88,.82) · ease-in-out<br>**3.3** scale(1,1.05) · cubic-bezier(.45,0,.4,1)<br>**3.8** scale(.6,.4) |
| `item` | **0** opacity 1, translateY(84px) scale(.7)<br>**2.1** opacity 1, translateY(84px) scale(.7) · cubic-bezier(.16,.9,.3,1)<br>**2.75** opacity 1, none<br>**3.1** opacity 1, none · cubic-bezier(.45,0,.4,1)<br>**3.6** opacity 1, translateY(-34px) · cubic-bezier(.3,0,.4,1)<br>**3.84** opacity 1, translateY(-18px) · cubic-bezier(.6,0,.85,.5)<br>**4.24** opacity 1, translateY(-340px)<br>**4.25** opacity 0, translateY(-340px) |
| `spn` | **0** none<br>**3.16** none · cubic-bezier(.45,0,.4,1)<br>**3.56** scale(.72) rotate(90deg) · cubic-bezier(.16,.9,.3,1)<br>**3.68** scale(1) rotate(90deg) · ease-in-out<br>**3.84** scale(.86,.7) rotate(90deg) · ease-in<br>**4.1** scale(.55,1.15) rotate(90deg) |
| `mrh` | **0** opacity 1<br>**3.66** opacity 1 · step-end<br>**3.67** opacity 0 |
| `mor` | **0** path CIRCLE<br>**3.14** path CIRCLE · cubic-bezier(.5,0,.7,.6)<br>**3.36** path DOT · cubic-bezier(.15,.7,.3,1)<br>**3.62** path STAR |
| `fil` | **0** opacity 0<br>**3.1** opacity 0 · ease-in-out<br>**3.26** opacity 1 |
| `str` | **0** opacity 0<br>**3.63** opacity 0 · step-end<br>**3.64** opacity 1 |
| `puf` | **0** opacity 0, scale(.4)<br>**3.52** opacity 0, scale(.4)<br>**3.53** opacity 1, scale(.4) · cubic-bezier(.16,.9,.3,1)<br>**3.95** opacity 0, scale(1.7) |
| `trl` | **0** opacity 0, scaleY(0)<br>**3.86** opacity 0, scaleY(0)<br>**3.92** opacity .9, scaleY(.2)<br>**4.2** opacity .9, scaleY(1)<br>**4.25** opacity 0, scaleY(1) |
| `ish` | **0** position 100%<br>**2.65** position 100% · ease-in-out<br>**3.15** position 0% |
| `st1` | **0** scale(0)<br>**2.88** scale(0) · cubic-bezier(.16,.9,.3,1)<br>**3.04** scale(1) rotate(12deg) · ease-in<br>**3.26** scale(0) rotate(45deg)<br>**9.4** scale(0) |
| `sp1` | **0** opacity 0<br>**0.48** opacity 0<br>**0.49** opacity 1, scale(.5)<br>**0.6** opacity 1, scale(1.15)<br>**0.78** opacity 1, scale(.3)<br>**0.79** opacity 0 |
| `sp2` | **0** opacity 0<br>**1.5** opacity 0<br>**1.51** opacity 1, scale(.5)<br>**1.64** opacity 1, scale(1.2)<br>**1.85** opacity 1, scale(.3)<br>**1.86** opacity 0 |
| `emb` | **0** opacity 0, translateY(60px) scale(.3)<br>**2.1** opacity 0, translateY(60px) scale(.3)<br>**2.11** opacity 1, translateY(60px) scale(.3) · cubic-bezier(.16,.9,.3,1)<br>**2.7** opacity 1, none<br>**4.05** opacity .4, translateY(-18px)<br>**9.4** opacity 0 |
| `flash` | **0** opacity 0<br>**2.07** opacity 0<br>**2.1** opacity .75<br>**2.28** opacity 0 |
| `rush` | **0** visibility hidden, opacity 0, translateY(-45%)<br>**4.05** visibility visible, opacity .85, translateY(-45%) · cubic-bezier(.45,0,.4,1)<br>**4.75** visibility visible, opacity .5, translateY(12%) · ease-out<br>**5.35** visibility visible, opacity 0, translateY(20%)<br>**9.4** visibility hidden, opacity 0 |
| `med` | **0** visibility hidden, translateY(-440px) scale(.3)<br>**4.4** visibility visible, translateY(-440px) scale(.3) · cubic-bezier(.25,.35,.2,1)<br>**6** visibility visible, none |
| `turn` | **0** rotateY(0deg)<br>**4.55** rotateY(0deg) · cubic-bezier(.4,.05,.35,1)<br>**6.55** rotateY(360deg) |
| `msh` | **0** position 100%<br>**6.4** position 100% · cubic-bezier(.5,0,.4,1)<br>**7** position 0% |
| `glo` | **0** opacity 0<br>**6.95** opacity 0<br>**7.4** opacity 1 |
| `st2` | **0** scale(0)<br>**6.61** scale(0) · cubic-bezier(.16,.9,.3,1)<br>**6.81** scale(1) rotate(12deg) · ease-in<br>**7.23** scale(0) rotate(45deg)<br>**9.4** scale(0) |
| `st3` | **0** scale(0)<br>**6.75** scale(0) · cubic-bezier(.16,.9,.3,1)<br>**6.91** scale(1) rotate(12deg) · ease-in<br>**7.2** scale(0) rotate(45deg)<br>**9.4** scale(0) |
| `burst` | **0** scale(0) rotate(-12deg)<br>**5.45** scale(0) rotate(-12deg) · cubic-bezier(.16,.9,.3,1)<br>**6.55** none |
| `floor` | **0** opacity 0, scaleX(.2)<br>**5.15** opacity 0, scaleX(.2) · cubic-bezier(.16,.9,.3,1)<br>**6.05** opacity 1, none |
| `spike` | **0** opacity 0, scale(.5)<br>**6.61** opacity 0, scale(.5)<br>**6.63** opacity .9, scale(.62) · cubic-bezier(.16,.9,.3,1)<br>**7.15** opacity 0, scale(1.2)<br>**9.4** opacity 0 |
| `cox` | **0** none<br>**5.98** none · cubic-bezier(.1,.7,.4,1)<br>**7.2** translateX(var(--x)) · ease-in-out<br>**8.1** translateX(var(--w)) · ease-in-out<br>**8.9** translateX(var(--x)) |
| `conf` | **0** visibility hidden, translateY(0) scale(.2)<br>**5.97** visibility hidden, translateY(0) scale(.2)<br>**5.98** visibility visible, translateY(0) scale(.2) · cubic-bezier(.1,.75,.35,1)<br>**6.55** visibility visible, translateY(var(--u)) scale(1) · cubic-bezier(.45,.05,.75,.6)<br>**8.9** visibility visible, translateY(var(--f)) scale(1)<br>**8.91** visibility hidden, translateY(var(--f)) |
| `cor` | **0** none<br>**5.98** none<br>**8.9** rotate(var(--r)) |
| `flu` | **0** none<br>**6.3** none · ease-in-out<br>**6.58** scaleY(-0.9) · ease-in-out<br>**6.86** scaleY(1) · ease-in-out<br>**7.14** scaleY(-0.9) · ease-in-out<br>**7.42** scaleY(1) · ease-in-out<br>**7.7** scaleY(-0.9) · ease-in-out<br>**7.98** scaleY(1) · ease-in-out<br>**8.26** scaleY(-0.9) · ease-in-out<br>**8.54** scaleY(1) · ease-in-out<br>**8.82** scaleY(-0.9) · ease-in-out<br>**9.4** none |
| `ui0` | **0** opacity 0, translateY(14px)<br>**6.2** opacity 0, translateY(14px) · cubic-bezier(.16,.9,.3,1)<br>**6.75** opacity 1, none |
| `ui1` | **0** opacity 0, translateY(14px)<br>**6.32** opacity 0, translateY(14px) · cubic-bezier(.16,.9,.3,1)<br>**6.87** opacity 1, none |
| `ui2` | **0** opacity 0, translateY(14px)<br>**6.44** opacity 0, translateY(14px) · cubic-bezier(.16,.9,.3,1)<br>**6.99** opacity 1, none |
| `ui3` | **0** opacity 0, translateY(14px)<br>**6.56** opacity 0, translateY(14px) · cubic-bezier(.16,.9,.3,1)<br>**7.11** opacity 1, none |
| `skip` | **0** visibility visible<br>**6.85** visibility visible<br>**6.86** visibility hidden |
| `after` | **0** visibility hidden<br>**6.86** visibility hidden<br>**6.87** visibility visible |

### 7.5 Rules

- **Confetti plays once** per reveal. It falls past the bottom edge and is removed. It never loops, never blocks taps, and passes behind the card and buttons.
- **The medal flips.** From 6.85 s it is a button. A tap turns it 180° with `flip`, and another tap turns it back. It has the same tilt and shine as section 6.7. Spoken names: "Sky Ranch Tagaytay medal, front. Flip to see the back" and "Medal back: Demo Collector, medal 3. Flip to the front".
- Skip jumps to the last frame. Replay turns the medal to its front and starts from 0.
- Load the medal image before starting, so it never pops in.
- Hold 60 fps. If the vector layers are slow, turn each one into a bitmap at screen density.
- Play it once per new medal. No sound is specified.
- Reduced motion: open on the last frame with no confetti. The medal still flips, but without the turn.

---

## 8. Screens

One entry per screen. Each row is `x, y`, `width × height`, what it is, its content, and its style. Measurements are from the finished design. Allow ±1.

How to read the tables:

- **Colors are written `light / dark`.** One name means it is the same in both modes. Names are from the palette in section 2.1. In code, use the matching role.
- Pictures: `screens/Name.png` is light, `screens/NameDark.png` is dark. Positions are the same in both.
- Text style is `size/line-height weight font color`. `w700` is bold. "center" is centered text.
- Text in (round brackets) is spoken by screen readers and not shown.
- **PROJECT MEDAL** means the image from the project's medal folder (section 0.1).
- The navigation bar and icons inside buttons are left out. See sections 5.1 and 5.3.
- A tilted medal is listed by its outer bounds after rotation. Its real box and angle are in section 5.13.
- A row that says “text 16/…” on a button or input describes the text inside it.
- Text heights can shift by a line on other devices. Keep the gaps, not the absolute position.

### 8.1 Welcome and sign in

#### Welcome, first launch

`screens/Welcome.png`, `screens/WelcomeDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 580 | box |  | bg bone / jet |
| 0, 44 | 390 × 130 | h1 | Lakbay | 118/130 w600 Jost jet / white center |
| 0, 0 | 390 × 580 | art | drawing |  |
| -57.7, 185.7 | 184.5 × 200.7 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 256.2, 194.2 | 187.6 × 187.6 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| -72.2, 367.8 | 226.4 × 226.4 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 236, 373.4 | 211.1 × 230.2 | image | PROJECT MEDAL Corregidor Island |  |
| 0, 0 | 390 × 580 | art | (A map pin in a salakot hat walking between landmark medals) |  |
| 24, 604 | 342 × 50 | text | Visit landmarks, scan their markers and bring home a medal from each one. | 17/25 w400 Roboto jet / white center |
| 24, 674 | 342 × 52 | button | Sign up | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 24, 736 | 342 × 52 | button | Sign in | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Sign up

`screens/SignUp.png`, `screens/SignUpDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 272 | box |  | bg bone / jet |
| 12, 48 | 48 × 48 | button | (Back to welcome) |  |
| 60, 38 | 270 × 66 | h1 | Sign up | 58/66 w600 Jost jet / white center |
| -65, 134.2 | 174 × 188.5 | image | PROJECT MEDAL Corregidor Island |  |
| 265.1, 147.1 | 189.7 × 189.7 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 0, 0 | 390 × 272 | art | (The Lakbay map pin says Mabuhay!) |  |
| 24, 290 | 342 × 24 | text | Name | 16/24 w500 Roboto jet / white |
| 24, 320 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 386 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 416 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 482 | 342 × 24 | text | Password | 16/24 w500 Roboto jet / white |
| 24, 512 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 316, 514 | 48 × 48 | button | (Show password) |  |
| 50, 574 | 128.2 × 20 | text | At least 8 characters | 14/20 w400 Roboto indigo / mauve |
| 24, 575 | 18 × 18 | icon | icon |  |
| 50, 598 | 125.2 × 20 | text | At least one number | 14/20 w400 Roboto indigo / mauve |
| 24, 599 | 18 × 18 | icon | icon |  |
| 24, 632 | 342 × 52 | button | Sign up | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 698 | 342 × 52 | button | Continue with Google | bg white / jet; border 1 violet; radius 12; text 16/auto w500 Roboto jet / white center |
| 24, 756 | 342 × 44 | text | Have an account? | 16/24 w400 Roboto indigo / mauve |
| 236.6, 756 | 49.4 × 44 | button | Sign in | text 16/24 w700 Roboto indigo / lavender |

#### Sign in

`screens/SignIn.png`, `screens/SignInDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 336 | box |  | bg bone / jet |
| 12, 48 | 48 × 48 | button | (Back to welcome) |  |
| 60, 38 | 270 × 84 | h1 | Sign in | 72/84 w600 Jost jet / white center |
| -66.9, 152.6 | 203.8 × 220.8 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 235.3, 165.3 | 221.4 × 221.4 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 0, 0 | 390 × 336 | art | (The Lakbay map pin says Kumusta!) |  |
| 24, 356 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 386 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 452 | 342 × 24 | text | Password | 16/24 w500 Roboto jet / white |
| 24, 482 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 316, 484 | 48 × 48 | button | (Show password) |  |
| 251.7, 538 | 114.3 × 44 | button | Reset password | text 16/24 w500 Roboto indigo / lavender |
| 24, 588 | 342 × 52 | button | Sign in | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 654 | 342 × 52 | button | Continue with Google | bg white / jet; border 1 violet; radius 12; text 16/auto w500 Roboto jet / white center |
| 24, 712 | 342 × 44 | text | New to Lakbay? | 16/24 w400 Roboto indigo / mauve |
| 227, 712 | 54.1 × 44 | button | Sign up | text 16/24 w700 Roboto indigo / lavender |

#### Sign in, submitting

`screens/LoadingSignIn.png`, `screens/LoadingSignInDark.png` · 390 × 844 · background bone / jet · no navigation bar

The sign-in page while submitting.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 336 | box |  | bg bone / jet |
| 12, 48 | 48 × 48 | button | (Back to welcome) |  |
| 60, 38 | 270 × 84 | h1 | Sign in | 72/84 w600 Jost jet / white center |
| -66.9, 152.6 | 203.8 × 220.8 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 235.3, 165.3 | 221.4 × 221.4 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 0, 0 | 390 × 336 | art | (The Lakbay map pin says Kumusta!) |  |
| 24, 356 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 386 | 342 × 52 | input | value "demo@lakbay.test" | bg bone / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 452 | 342 × 24 | text | Password | 16/24 w500 Roboto jet / white |
| 24, 482 | 342 × 52 | input | value "••••" | bg bone / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 548 | 342 × 52 | button | Signing in | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |

#### Sign up, live validation

`screens/FormCreate.png`, `screens/FormCreateDark.png` · 390 × 900 · background bone / jet · no navigation bar

The sign-up page with errors. It is the same screen as Sign up, so build it once.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 272 | box |  | bg bone / jet |
| 12, 48 | 48 × 48 | button | (Back to welcome) |  |
| 60, 38 | 270 × 66 | h1 | Sign up | 58/66 w600 Jost jet / white center |
| -65, 134.2 | 174 × 188.5 | image | PROJECT MEDAL Corregidor Island |  |
| 265.1, 147.1 | 189.7 × 189.7 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 0, 0 | 390 × 272 | art | (The Lakbay map pin says Mabuhay!) |  |
| 24, 290 | 342 × 24 | text | Name | 16/24 w500 Roboto jet / white |
| 24, 320 | 342 × 52 | input | empty | light: bg white; border 2 jet; radius 10; 4 px pink ring outside; text 16/auto w400 Roboto jet. dark: bg jet; border 2 pink; radius 10; text 16/auto w400 Roboto white |
| 24, 378 | 18 × 18 | icon | icon |  |
| 48, 378 | 101.4 × 20 | text | Enter your name | 14/20 w400 Roboto jet / pink |
| 24, 412 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 442 | 342 × 52 | input | value "demo@lakbay" | light: bg white; border 2 jet; radius 10; 4 px pink ring outside; text 16/auto w400 Roboto jet. dark: bg jet; border 2 pink; radius 10; text 16/auto w400 Roboto white |
| 24, 500 | 18 × 18 | icon | icon |  |
| 48, 500 | 318 × 40 | text | Finish the address after the @, like name@email.com | 14/20 w400 Roboto jet / pink |
| 24, 554 | 342 × 24 | text | Password | 16/24 w500 Roboto jet / white |
| 24, 584 | 342 × 52 | input | value "••••" | bg white / jet; border 2 jet / pink; radius 10; text 16/auto w400 Roboto jet / white |
| 316, 586 | 48 × 48 | button | (Show password) |  |
| 50, 646 | 128.2 × 20 | text | At least 8 characters | 14/20 w400 Roboto indigo / lavender |
| 24, 647 | 18 × 18 | icon | icon |  |
| 50, 670 | 205.2 × 20 | text | At least one number, still missing | 14/20 w400 Roboto jet / pink |
| 24, 671 | 18 × 18 | icon | icon |  |
| 24, 704 | 342 × 52 | button | Sign up | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 770 | 342 × 52 | button | Continue with Google | bg white / jet; border 1 violet; radius 12; text 16/auto w500 Roboto jet / white center |
| 24, 828 | 342 × 44 | text | Have an account? | 16/24 w400 Roboto indigo / mauve |
| 236.6, 828 | 49.4 × 44 | button | Sign in | text 16/24 w700 Roboto indigo / lavender |

#### Sign in, wrong password

`screens/FormSignIn.png`, `screens/FormSignInDark.png` · 390 × 844 · background bone / jet · no navigation bar

The sign-in page after a wrong password. The hero uses the small size.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 264 | box |  | bg bone / jet |
| 12, 48 | 48 × 48 | button | (Back to welcome) |  |
| 60, 38 | 270 × 66 | h1 | Sign in | 58/66 w600 Jost jet / white center |
| -65, 126.2 | 174 × 188.5 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 265.1, 139.1 | 189.7 × 189.7 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 0, 0 | 390 × 264 | art | (The Lakbay map pin says Kumusta!) |  |
| 24, 284 | 342 × 90 | box |  | bg pink; radius 10 |
| 38, 296 | 22 × 22 | icon | icon |  |
| 70, 296 | 282 × 66 | text | That email and password don’t match. Change the password to try again. You have 2 tries left. | 16/22 w400 Roboto jet |
| 24, 388 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 418 | 342 × 52 | input | value "demo@lakbay.test" | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 484 | 342 × 24 | text | Password | 16/24 w500 Roboto jet / white |
| 24, 514 | 342 × 52 | input | value "••••" | bg white / jet; border 2 jet / pink; radius 10; text 16/auto w400 Roboto jet / white |
| 316, 516 | 48 × 48 | button | (Show password) |  |
| 251.7, 570 | 114.3 × 44 | button | Reset password | text 16/24 w500 Roboto indigo / lavender |
| 24, 620 | 342 × 52 | button | Sign in | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 686 | 342 × 52 | button | Continue with Google | bg white / jet; border 1 violet; radius 12; text 16/auto w500 Roboto jet / white center |
| 24, 744 | 342 × 44 | text | New to Lakbay? | 16/24 w400 Roboto indigo / mauve |
| 227, 744 | 54.1 × 44 | button | Sign up | text 16/24 w700 Roboto indigo / lavender |

### 8.2 Map and search

#### Map

`screens/Main.png`, `screens/MainDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

The default map with one landmark selected. The sheet shows the selected landmark.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -138 | 450 × 846 | image | live map |  |
| 0, -138 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | button | Search landmarks | bg white / jet; border 1 violet; radius 12; text 16/24 w400 Roboto indigo / mauve |
| 0, 479 | 390 × 281 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 413 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 414 | 48 × 48 | button | (Zoom out) |  |
| 65, 414 | 48 × 48 | button | (Zoom in) |  |
| 113, 414 | 48 × 48 | button | (Map credits) |  |
| 324, 413 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 414 | 48 × 48 | button | (Center the map on me) |  |
| 20, 499 | 83 × 93 | image | PROJECT MEDAL Corregidor Island (locked) |  |
| 119, 519.5 | 176.1 × 27 | h2 | Corregidor Island | 22/27 w600 Jost jet / white |
| 119, 550.5 | 176.1 × 21 | text | Cavite City, 38 km away | 15/21 w400 Roboto indigo / mauve |
| 20, 608 | 350 × 66 | text | A fortress island at the mouth of Manila Bay. The medal shows its barracks, left in ruins by World War II. Scan the marker on the island to collect it. | 15/22 w400 Roboto jet / white |
| 20, 690 | 180 × 52 | button | Scan QR code | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 210, 690 | 160 × 52 | button | Directions | border 2 indigo / lavender; radius 12; text 16/auto w500 Roboto indigo / lavender center |

#### Map, search landmarks

`screens/MapSearch.png`, `screens/MapSearchDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

The list scrolls inside the sheet. The last four rows are placeholders, see section 9.1.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -250 | 450 × 846 | image | live map |  |
| 0, -250 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | box |  | bg white / jet; border 1 violet; radius 12 |
| 19, 54 | 48 × 48 | button | (Close search) |  |
| 79, 54 | 292 × 48 | input | empty, placeholder "Search by name or town" | text 16/auto w400 Roboto jet / white |
| 0, 348 | 390 × 412 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 282 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 283 | 48 × 48 | button | (Zoom out) |  |
| 65, 283 | 48 × 48 | button | (Zoom in) |  |
| 113, 283 | 48 × 48 | button | (Map credits) |  |
| 324, 282 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 283 | 48 × 48 | button | (Center the map on me) |  |
| 20, 366 | 350 × 26 | h2 | 10 landmarks, closest first | 20/26 w600 Jost jet / white |
| 20, 402 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 402 | 350 × 76 | button |  |  |
| 20, 412 | 56 × 56 | image |  | radius 50% |
| 90, 419 | 280 × 42 | text | People’s Park in the Sky | 16/21 w500 Roboto jet / white |
| 90, 442 | 139.4 × 16 | text | Tagaytay, 4.2 km away | 14/21 w400 Roboto indigo / mauve |
| 20, 479 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 479 | 350 × 76 | button |  |  |
| 20, 489 | 56 × 56 | image |  |  |
| 90, 496 | 244 × 42 | text | Sky Ranch Tagaytay | 16/21 w500 Roboto jet / white |
| 90, 519 | 164.8 × 16 | text | Tagaytay, collected Dec 13 | 14/21 w400 Roboto indigo / mauve |
| 20, 556 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 556 | 350 × 76 | button |  |  |
| 20, 566 | 56 × 56 | image |  |  |
| 90, 573 | 244 × 42 | text | Tagaytay Ridge & Picnic Grove | 16/21 w500 Roboto jet / white |
| 90, 596 | 164.8 × 16 | text | Tagaytay, collected Dec 13 | 14/21 w400 Roboto indigo / mauve |
| 20, 633 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 633 | 350 × 76 | button |  |  |
| 20, 643 | 56 × 56 | image |  |  |
| 90, 650 | 244 × 42 | text | Aguinaldo Shrine | 16/21 w500 Roboto jet / white |
| 90, 673 | 136.7 × 16 | text | Kawit, collected Dec 6 | 14/21 w400 Roboto indigo / mauve |
| 20, 710 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 710 | 350 × 76 | button |  |  |
| 20, 720 | 56 × 56 | image |  | radius 50% |
| 90, 727 | 280 × 42 | text | Kaybiang Tunnel | 16/21 w500 Roboto jet / white |
| 90, 750 | 127.8 × 16 | text | Ternate, 33 km away | 14/21 w400 Roboto indigo / mauve |
| 20, 787 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 787 | 350 × 76 | button |  |  |
| 20, 797 | 56 × 56 | image |  |  |
| 90, 804 | 280 × 42 | text | Corregidor Island | 16/21 w500 Roboto jet / white |
| 90, 827 | 145.8 × 16 | text | Cavite City, 38 km away | 14/21 w400 Roboto indigo / mauve |
| 20, 864 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 864 | 350 × 76 | button |  |  |
| 20, 874 | 56 × 56 | art | drawing |  |
| 90, 881 | 280 × 42 | text | [Landmark 7 name] | 16/21 w500 Roboto jet / white |
| 90, 904 | 109.5 × 16 | text | [Town], [Distance] | 14/21 w400 Roboto indigo / mauve |
| 20, 941 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 941 | 350 × 76 | button |  |  |
| 20, 951 | 56 × 56 | art | drawing |  |
| 90, 958 | 280 × 42 | text | [Landmark 8 name] | 16/21 w500 Roboto jet / white |
| 90, 981 | 109.5 × 16 | text | [Town], [Distance] | 14/21 w400 Roboto indigo / mauve |
| 20, 1018 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 1018 | 350 × 76 | button |  |  |
| 20, 1028 | 56 × 56 | art | drawing |  |
| 90, 1035 | 280 × 42 | text | [Landmark 9 name] | 16/21 w500 Roboto jet / white |
| 90, 1058 | 109.5 × 16 | text | [Town], [Distance] | 14/21 w400 Roboto indigo / mauve |
| 20, 1095 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 1095 | 350 × 76 | button |  |  |
| 20, 1105 | 56 × 56 | art | drawing |  |
| 90, 1112 | 280 × 42 | text | [Landmark 10 name] | 16/21 w500 Roboto jet / white |
| 90, 1135 | 109.5 × 16 | text | [Town], [Distance] | 14/21 w400 Roboto indigo / mauve |

#### Map, search results

`screens/MapResults.png`, `screens/MapResultsDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

The same screen with “Tagaytay” typed.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -250 | 450 × 846 | image | live map |  |
| 0, -250 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | box |  | bg white / jet; border 1 violet; radius 12 |
| 19, 54 | 48 × 48 | button | (Close search) |  |
| 79, 54 | 232 × 48 | input | value "Tagaytay" | text 16/auto w400 Roboto jet / white |
| 323, 54 | 48 × 48 | button | (Clear search) |  |
| 0, 348 | 390 × 412 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 282 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 283 | 48 × 48 | button | (Zoom out) |  |
| 65, 283 | 48 × 48 | button | (Zoom in) |  |
| 113, 283 | 48 × 48 | button | (Map credits) |  |
| 324, 282 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 283 | 48 × 48 | button | (Center the map on me) |  |
| 20, 366 | 350 × 26 | h2 | 3 matches for “Tagaytay” | 20/26 w600 Jost jet / white |
| 20, 402 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 402 | 350 × 76 | button |  |  |
| 20, 412 | 56 × 56 | image |  | radius 50% |
| 90, 419 | 280 × 42 | text | People’s Park in the Sky | 16/21 w500 Roboto jet / white |
| 90, 442 | 139.4 × 16 | text | Tagaytay, 4.2 km away | 14/21 w400 Roboto indigo / mauve |
| 20, 479 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 479 | 350 × 76 | button |  |  |
| 20, 489 | 56 × 56 | image |  |  |
| 90, 496 | 244 × 42 | text | Sky Ranch Tagaytay | 16/21 w500 Roboto jet / white |
| 90, 519 | 164.8 × 16 | text | Tagaytay, collected Dec 13 | 14/21 w400 Roboto indigo / mauve |
| 20, 556 | 350 × 77 | box |  | border-bottom 1 indigo 24% / lavender 26% |
| 20, 556 | 350 × 76 | button |  |  |
| 20, 566 | 56 × 56 | image |  |  |
| 90, 573 | 244 × 42 | text | Tagaytay Ridge & Picnic Grove | 16/21 w500 Roboto jet / white |
| 90, 596 | 164.8 × 16 | text | Tagaytay, collected Dec 13 | 14/21 w400 Roboto indigo / mauve |

#### Map search, no results

`screens/EmptySearch.png`, `screens/EmptySearchDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -104 | 450 × 846 | image | live map |  |
| 0, -104 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | box |  | bg white / jet; border 1 violet; radius 12 |
| 33, 67 | 22 × 22 | icon | icon |  |
| 67, 66 | 244 × 24 | text | Rizal Shrine | 16/24 w400 Roboto jet / white |
| 323, 54 | 48 × 48 | button | (Clear search) |  |
| 0, 499 | 390 × 261 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 433 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 434 | 48 × 48 | button | (Zoom out) |  |
| 65, 434 | 48 × 48 | button | (Zoom in) |  |
| 113, 434 | 48 × 48 | button | (Map credits) |  |
| 324, 433 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 434 | 48 × 48 | button | (Center the map on me) |  |
| 20, 523 | 350 × 29 | h2 | No match for “Rizal Shrine” | 24/29 w600 Jost jet / white |
| 20, 560 | 350 × 46 | text | Check the spelling, or look through the 10 landmarks that have medals. | 16/23 w400 Roboto indigo / mauve |
| 20, 622 | 350 × 52 | button | Show all 10 landmarks | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 20, 690 | 350 × 52 | button | Clear search | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Map, grouped pins and weak GPS

`screens/CrowdedMap.png`, `screens/CrowdedMapDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

A group of pins is open, and GPS is weak.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -80 | 450 × 846 | image | live map |  |
| 0, -80 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | button | Search landmarks | bg white / jet; border 1 violet; radius 12; text 16/24 w400 Roboto indigo / mauve |
| 16, 114 | 358 × 48 | box |  | bg lavender / indigo; radius 12 |
| 30, 126 | 24 × 24 | icon | icon |  |
| 66, 126 | 246.5 × 22 | text | You’re inside the circle. | 16/22 w400 Roboto jet / white |
| 66, 127 | 79.2 × 19 | text | Weak GPS. | 16/22 w700 Roboto jet / white |
| 0, 507 | 390 × 253 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 441 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 442 | 48 × 48 | button | (Zoom out) |  |
| 65, 442 | 48 × 48 | button | (Zoom in) |  |
| 113, 442 | 48 × 48 | button | (Map credits) |  |
| 324, 441 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 442 | 48 × 48 | button | (Center the map on me) |  |
| 20, 531 | 350 × 27 | h2 | 3 landmarks close together | 22/27 w600 Jost jet / white |
| 20, 564 | 350 × 58 | button |  |  |
| 20, 567 | 52 × 52 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 86, 572 | 250 × 42 | text | Sky Ranch Tagaytay | 16/21 w500 Roboto jet / white |
| 86, 595 | 105.2 × 16 | text | Collected Dec 13 | 14/21 w400 Roboto indigo / mauve |
| 20, 624 | 350 × 58 | button |  |  |
| 20, 627 | 52 × 52 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 86, 632 | 250 × 42 | text | Tagaytay Ridge & Picnic Grove | 16/21 w500 Roboto jet / white |
| 86, 655 | 105.2 × 16 | text | Collected Dec 13 | 14/21 w400 Roboto indigo / mauve |
| 20, 684 | 350 × 58 | button |  |  |
| 20, 687 | 52 × 52 | image | PROJECT MEDAL People’s Park in the Sky (locked) | radius 50% |
| 86, 692 | 250 × 42 | text | People’s Park in the Sky | 16/21 w500 Roboto jet / white |
| 86, 715 | 107.2 × 16 | text | About 4 km away | 14/21 w400 Roboto indigo / mauve |

#### Map, loading

`screens/LoadingMap.png`, `screens/LoadingMapDark.png` · 390 × 844 · background bone / jet · navigation bar, Map active

The map is at 35% opacity while landmarks load.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -64 | 450 × 846 | image | live map | opacity 0.35 |
| 16, 52 | 358 × 52 | button | Search landmarks | bg white / jet; border 1 violet; radius 12; text 16/24 w400 Roboto indigo / mauve |
| 144.9, 330 | 132.3 × 48 | text | Finding landmarks | bg indigo; radius 12; text 16/24 w500 Roboto white |
| 108.9, 342 | 24 × 24 | icon | icon |  |
| 0, 558 | 390 × 202 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 492 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 493 | 48 × 48 | button | (Zoom out) |  |
| 65, 493 | 48 × 48 | button | (Zoom in) |  |
| 113, 493 | 48 × 48 | button | (Map credits) |  |
| 324, 492 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 493 | 48 × 48 | button | (Center the map on me) |  |
| 20, 582 | 83 × 92 | art | drawing |  |
| 119, 603.5 | 215.9 × 22 | box |  | bg lavender / indigo; radius 6 |
| 119, 637.5 | 145.6 × 15 | box |  | bg lavender / indigo; radius 6 |
| 20, 690 | 170 × 52 | box |  | bg lavender / indigo; radius 6 |
| 200, 690 | 170 × 52 | box |  | bg lavender / indigo; radius 6 |

#### Map, offline

`screens/ErrorOffline.png`, `screens/ErrorOfflineDark.png` · 390 × 844 · background lavender / indigo · navigation bar, Map active

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| -20, -80 | 450 × 846 | image | live map |  |
| 0, -80 | 390 × 844 | art | (Ten landmarks: three collected, seven still to visit) |  |
| 16, 52 | 358 × 52 | button | Search landmarks | bg white / jet; border 1 violet; radius 12; text 16/24 w400 Roboto indigo / mauve |
| 16, 114 | 358 × 48 | box |  | bg lavender / indigo; radius 12 |
| 30, 126 | 24 × 24 | icon | icon |  |
| 66, 126 | 258.1 × 22 | text | Map saved today at 2:10 PM | 16/22 w400 Roboto jet / white |
| 66, 127 | 52.4 × 19 | text | Offline. | 16/22 w700 Roboto jet / white |
| 0, 519 | 390 × 241 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 16, 453 | 146 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 17, 454 | 48 × 48 | button | (Zoom out) |  |
| 65, 454 | 48 × 48 | button | (Zoom in) |  |
| 113, 454 | 48 × 48 | button | (Map credits) |  |
| 324, 453 | 50 × 50 | box |  | bg white / jet; border 1 violet; radius 12 |
| 325, 454 | 48 × 48 | button | (Center the map on me) |  |
| 20, 543 | 83 × 93 | image | PROJECT MEDAL Corregidor Island (locked) |  |
| 119, 563.5 | 176.1 × 27 | h2 | Corregidor Island | 22/27 w600 Jost jet / white |
| 119, 594.5 | 176.1 × 21 | text | Cavite City, 38 km away | 15/21 w400 Roboto indigo / mauve |
| 20, 652 | 170 × 52 | button | Scan QR code | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 200, 652 | 170 × 52 | button | Directions | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 20, 720 | 350 × 22 | text | Scanning still works. Directions need a connection. | 15/22 w400 Roboto indigo / mauve |

### 8.3 Scanning

#### Scan, checking the code

`screens/LoadingScan.png`, `screens/LoadingScanDark.png` · 390 × 844 · background jet · no navigation bar

A code was found and is being checked.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 844 | box |  | bg jet |
| 40, 180 | 310 × 664 | box |  | bg indigo |
| 75, 218 | 240 × 235 | button | (Code found, show the medal) | bg bone |
| 100, 243 | 190 × 190 | art | drawing |  |
| 50, 193 | 290 × 290 | art | drawing |  |
| 12, 48 | 48 × 48 | button | (Close scanner) |  |
| 124, 58 | 142 × 28 | h1 | Scan QR code | 22/28 w600 Jost white |
| 330, 48 | 48 × 48 | button | (Turn on flashlight) |  |
| 32, 116 | 326 × 24 | text | Code found | 16/24 w400 Roboto white center |
| 0, 633 | 390 × 211 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 20, 657 | 28 × 28 | icon | icon |  |
| 62, 657 | 308 × 29 | h2 | Checking your code | 24/29 w600 Jost jet / white |
| 62, 692 | 308 × 46 | text | This can take up to 10 seconds on a weak signal. Keep Lakbay open. | 16/23 w400 Roboto indigo / mauve |
| 20, 760 | 350 × 52 | button | Cancel | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Scan, not a Lakbay code

`screens/ErrorWrongCode.png`, `screens/ErrorWrongCodeDark.png` · 390 × 844 · background jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 844 | box |  | bg jet |
| 40, 180 | 310 × 664 | box |  | bg indigo |
| 75, 218 | 240 × 235 | box |  | bg bone |
| 100, 243 | 190 × 190 | art | drawing |  |
| 50, 193 | 290 × 290 | art | drawing |  |
| 12, 48 | 48 × 48 | button | (Close scanner) |  |
| 124, 58 | 142 × 28 | h1 | Scan QR code | 22/28 w600 Jost white |
| 330, 48 | 48 × 48 | button | (Turn on flashlight) |  |
| 32, 116 | 326 × 24 | text | Point the camera at the code on the marker | 16/24 w400 Roboto white center |
| 0, 571 | 390 × 273 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 20, 595 | 28 × 28 | icon | icon |  |
| 62, 595 | 308 × 29 | h2 | This isn’t a Lakbay code | 24/29 w600 Jost jet / white |
| 62, 630 | 308 × 46 | text | Look for the marker with the Lakbay name, usually near the entrance. | 16/23 w400 Roboto indigo / mauve |
| 20, 698 | 350 × 52 | button | Scan again | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 20, 760 | 350 × 52 | button | Enter code by hand | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Scan, too far away

`screens/ErrorTooFar.png`, `screens/ErrorTooFarDark.png` · 390 × 844 · background jet · no navigation bar

The scan worked, but the person is not at the landmark.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 844 | box |  | bg jet |
| 40, 180 | 310 × 664 | box |  | bg indigo |
| 75, 218 | 240 × 235 | box |  | bg bone |
| 100, 243 | 190 × 190 | art | drawing |  |
| 50, 193 | 290 × 290 | art | drawing |  |
| 12, 48 | 48 × 48 | button | (Close scanner) |  |
| 124, 58 | 142 × 28 | h1 | Scan QR code | 22/28 w600 Jost white |
| 330, 48 | 48 × 48 | button | (Turn on flashlight) |  |
| 32, 116 | 326 × 24 | text | People’s Park in the Sky | 16/24 w400 Roboto white center |
| 0, 519 | 390 × 325 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 20, 543 | 28 × 28 | icon | icon |  |
| 62, 543 | 308 × 58 | h2 | You’re 4.2 km from this landmark | 24/29 w600 Jost jet / white |
| 62, 607 | 308 × 69 | text | Medals can only be collected on site. If you’re already there, step outside and refresh your location. | 16/23 w400 Roboto indigo / mauve |
| 20, 698 | 350 × 52 | button | Refresh location | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 20, 760 | 350 × 52 | button | Get directions | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Scan, camera blocked

`screens/ErrorCamera.png`, `screens/ErrorCameraDark.png` · 390 × 844 · background bone / jet · no navigation bar

Follows the mode, because there is no camera picture.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 12, 48 | 48 × 48 | button | (Close scanner) |  |
| 159, 230 | 72 × 72 | art | drawing |  |
| 32, 320 | 326 × 64 | h2 | Lakbay can’t use your camera | 26/32 w600 Jost jet / white center |
| 32, 402 | 326 × 69 | text | Turn on Camera in your phone settings to scan markers. Or type the code printed under the QR. | 16/23 w400 Roboto indigo / mauve center |
| 32, 497 | 326 × 52 | button | Open settings | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 32, 559 | 326 × 52 | button | Enter code by hand | border 2 jet / white; radius 12; text 16/22 w500 Roboto jet / white center |

#### Enter code, wrong length

`screens/FormCode.png`, `screens/FormCodeDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 12, 44 | 48 × 48 | button | (Back to scanner) |  |
| 24, 100 | 342 × 37 | h1 | Enter the marker code | 32/37 w600 Jost jet / white |
| 24, 145 | 342 × 23 | text | It’s printed under the QR code. | 16/23 w400 Roboto indigo / mauve |
| 24, 190 | 89.7 × 24 | text | Marker code | 16/24 w500 Roboto jet / white |
| 325.1, 190 | 40.9 × 24 | text | 6 of 8 | 16/24 w500 Roboto jet / pink |
| 24, 224 | 36 × 56 | input | value "S" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 66, 224 | 36 × 56 | input | value "K" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 108, 224 | 36 × 56 | input | value "Y" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 150, 224 | 36 × 56 | input | value "R" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 200, 224 | 36 × 56 | input | value "4" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 242, 224 | 36 × 56 | input | value "K" | bg white / jet; border 1 violet; radius 10; text 24/auto w700 Roboto jet / white center |
| 284, 224 | 38 × 56 | input | empty | light: bg white; border 2 jet; radius 10; 4 px pink ring outside; text 24/auto w700 Roboto jet center. dark: bg jet; border 2 pink; radius 10; text 24/auto w700 Roboto white center |
| 328, 224 | 38 × 56 | input | empty | light: bg white; border 2 jet; radius 10; 4 px pink ring outside; text 24/auto w700 Roboto jet center. dark: bg jet; border 2 pink; radius 10; text 24/auto w700 Roboto white center |
| 24, 290 | 342 × 40 | text | Enter the last 2 characters. Codes use zero, never the letter O. | 14/20 w400 Roboto jet / pink |
| 24, 352 | 342 × 52 | button | Check code | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Medal reveal, after scan

`screens/MedalReveal.png`, `screens/MedalRevealDark.png` · 390 × 844 · background bone / jet · no navigation bar

The last frame of the animation in section 7. Rays, floor shadow, rim and gleam are layers, listed in section 7.2.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 70, 121 | 250 × 250 | image | PROJECT MEDAL Sky Ranch Tagaytay | radius 50% |
| 44.4, 436 | 301.2 × 40 | h1 | Sky Ranch Tagaytay | 34/40 w600 Jost jet / white center |
| 44.4, 482 | 301.2 × 25 | text | New medal. That’s 3 of 10 collected. | 17/25 w400 Roboto indigo / mauve center |
| 27, 523 | 342 × 32 | art | (3 of 10 medals collected) |  |
| 24, 577 | 342 × 80 | box |  | bg lavender / indigo; radius 16 |
| 44, 593 | 43 × 48 | art | drawing |  |
| 101, 594 | 193.2 × 24 | text | Demo Collector | 16/24 w700 Roboto jet / white |
| 101, 618 | 193.2 × 22 | text | Received December 13, 2026 | 15/22 w400 Roboto indigo / lavender |
| 24, 756 | 134.8 × 52 | button | Share | border 2 jet / white; radius 12; text 16/22 w500 Roboto jet / white center |
| 168.8, 756 | 197.2 × 52 | button | View medal case | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 12, 48 | 48 × 48 | button | (Close) |  |
| 330, 48 | 48 × 48 | button | (Replay animation) |  |

### 8.4 Medals

#### Medals, collection

`screens/Medals.png`, `screens/MedalsDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

Collected medals first, then the rest by distance. The grid scrolls under the navigation bar.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 246.6, 60 | 119.4 × 24 | text | 3 of 10 collected | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (3 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 137 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 20, 214 | 168 × 226 | button |  |  |
| 43.5, 213.5 | 121 × 135 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 20, 356 | 168 × 21 | h2 | Aguinaldo Shrine | 16/21 w700 Roboto jet / white center |
| 65.8, 379 | 97.3 × 20 | text | Collected Dec 6 | 14/20 w400 Roboto indigo / lavender center |
| 219, 214 | 134 × 134 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 202, 356 | 168 × 42 | h2 | Tagaytay Ridge & Picnic Grove | 16/21 w700 Roboto jet / white center |
| 243.9, 400 | 105.2 × 20 | text | Collected Dec 13 | 14/20 w400 Roboto indigo / lavender center |
| 222.9, 402 | 16 × 16 | icon | icon |  |
| 37, 440 | 134 × 134 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 20, 582 | 168 × 21 | h2 | Sky Ranch Tagaytay | 16/21 w700 Roboto jet / white center |
| 61.9, 605 | 105.2 × 20 | text | Collected Dec 13 | 14/20 w400 Roboto indigo / lavender center |
| 40.9, 607 | 16 × 16 | icon | icon |  |
| 225.5, 439.5 | 121 × 135 | image | PROJECT MEDAL Corregidor Island (locked) |  |
| 202, 582 | 168 × 21 | h2 | Corregidor Island | 16/21 w700 Roboto jet / white center |
| 202, 605 | 168 × 20 | text | 38 km away | 14/20 w400 Roboto indigo / mauve center |
| 37, 666 | 134 × 94 | image | PROJECT MEDAL People’s Park in the Sky (locked) |  |
| 20, 808 | 168 × 42 | h2 | People’s Park in the Sky | 16/21 w700 Roboto jet / white center |
| 225.5, 666 | 121 × 94 | image | PROJECT MEDAL Kaybiang Tunnel (locked) |  |
| 202, 808 | 168 × 21 | h2 | Kaybiang Tunnel | 16/21 w700 Roboto jet / white center |

#### Medals, case

`screens/MedalCase.png`, `screens/MedalCaseDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

The row at the bottom opens the closest landmark that isn’t collected. The Aguinaldo slot opens its detail page.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 246.6, 60 | 119.4 × 24 | text | 3 of 10 collected | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (3 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | text 16/24 w500 Roboto indigo / mauve |
| 195, 137 | 171 × 48 | button | Medal case | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 31, 221 | 96 × 107 | button |  |  |
| 28, 218 | 102 × 113 | art | drawing |  |
| 31, 221 | 96 × 107 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 139, 219 | 112 × 112 | art | drawing |  |
| 142, 222 | 106 × 106 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 255, 219 | 112 × 112 | art | drawing |  |
| 258, 222 | 106 × 106 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 89, 329 | 96 × 107 | art | drawing |  |
| 200, 330 | 106 × 106 | art | drawing |  |
| 31, 437 | 96 × 107 | art | drawing |  |
| 147, 437 | 96 × 107 | art | drawing |  |
| 258, 438 | 106 × 106 | art | drawing |  |
| 89, 545 | 96 × 107 | art | drawing |  |
| 200, 546 | 106 × 106 | art | drawing |  |
| 20, 678 | 350 × 64 | button |  | bg lavender / indigo; radius 12 |
| 34, 688 | 44 × 44 | image | PROJECT MEDAL People’s Park in the Sky (locked) | radius 50% |
| 90, 689 | 232 × 42 | text | People’s Park in the Sky | 16/21 w500 Roboto jet / white |
| 90, 712 | 172.8 × 16 | text | Closest to you, 4.2 km away | 14/21 w400 Roboto indigo / lavender |

#### Medal detail, Aguinaldo Shrine

`screens/MedalDetail.png`, `screens/MedalDetailDark.png` · 390 × 2440 · background bone / jet · no navigation bar

A scrolling page. Front of the medal, at rest. The two “gradient” rows are the shine, section 6.7.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 440 | box |  | bg bone / jet |
| 12, 44 | 48 × 48 | button | (Back to medals) |  |
| 330, 44 | 48 × 48 | button | (Share this medal) |  |
| 87, 96 | 216 × 240 | button | (Aguinaldo Shrine medal, front. Flip to see the back) |  |
| 83, 92 | 223 × 248 | art | medal rim or back |  |
| 87, 96 | 216 × 240 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 87, 96 | 216 × 240 | box |  | gradient |
| 87, 96 | 216 × 240 | box |  | gradient |
| 84, 92 | 223 × 248 | art | medal rim or back |  |
| 87, 96 | 216 × 240 | button | (Back of the medal: June 12, 1898, independence declared in this house. Earned by Demo Collector. Flip to the front) |  |
| 87, 96 | 216 × 240 | art | medal rim or back |  |
| 87, 96 | 216 × 240 | box |  | gradient |
| 171, 268 | 48 × 48 | button | (A tiny door) |  |
| 24, 350 | 342 × 40 | h1 | Aguinaldo Shrine | 34/40 w600 Jost jet / white center |
| 24, 396 | 342 × 24 | text | Collected December 6, 2026 | 16/24 w400 Roboto indigo / mauve center |
| 24, 468 | 342 × 75 | text | The medal shows the house where Philippine independence from Spain was declared, with its tower and the flag flying above. | 16/25 w400 Roboto jet / white |
| 24, 564 | 22 × 22 | icon | icon |  |
| 60, 563 | 212.3 × 23 | text | Tirona Highway, Kawit, Cavite | 16/23 w700 Roboto jet / white |
| 60, 586 | 212.3 × 23 | text | 21 km from you | 16/23 w400 Roboto indigo / mauve |
| 24, 624 | 22 × 22 | icon | icon |  |
| 60, 623 | 240.5 × 23 | text | Tuesday to Sunday, 8 AM to 4 PM | 16/23 w700 Roboto jet / white |
| 60, 646 | 240.5 × 23 | text | Free entry | 16/23 w400 Roboto indigo / mauve |
| 24, 689 | 342 × 52 | button | Directions | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 781 | 342 × 78 | h2 | The house that kept its secrets | 34/39 w600 Jost jet / white |
| 24, 867 | 342 × 54 | text | History was made at the window. The best stories are under the floor. | 18/27 w400 Roboto indigo / mauve |
| 24, 933 | 342 × 20 | text | 2 min read | 14/20 w400 Roboto indigo / mauve |
| 24, 973 | 342 × 220 | text | Photo of the house | bg lavender / indigo; radius 12; text 15/24 w400 Roboto indigo / lavender |
| 24, 1201 | 342 × 20 | text | The balcony came years after the declaration. | 14/20 w400 Roboto indigo / mauve |
| 24, 1241 | 342 × 186 | text | On June 12, 1898, Ambrosio Bautista stood at a window in Kawit and read out the declaration of independence from Spain. The house belonged to Emilio Aguinaldo. He was born here, and he became the country’s first president. | 19/31 w400 Source Serif 4 jet / white |
| 24, 1461 | 342 × 30 | h3 | It wasn’t the balcony | 24/30 w600 Jost jet / white |
| 24, 1505 | 342 × 186 | text | Most visitors take their photo of the balcony and assume it happened there. The words were actually read from the front window of the grand hall. Aguinaldo added the balcony and the tower later, when he remodeled the house. | 19/31 w400 Source Serif 4 jet / white |
| 24, 1725 | 342 × 30 | h3 | A house built for vanishing | 24/30 w600 Jost jet / white |
| 24, 1769 | 342 × 124 | text | Aguinaldo designed the mansion himself, and he planned for trouble. It has secret passages, and hiding places for documents and weapons. Not all of them were for war. | 19/31 w400 Source Serif 4 jet / white |
| 24, 1919 | 342 × 140 | text | One floorboard in his bedroom leads down to a one-lane bowling alley and a pool. | 27/35 w600 Jost indigo / lavender |
| 24, 2085 | 342 × 93 | text | He gave the house to the nation in 1963, a year before he died. His tomb is in the garden, and the rooms are now a museum. | 19/31 w400 Source Serif 4 jet / white |
| 24, 2212 | 342 × 30 | h3 | Before you leave | 24/30 w600 Jost jet / white |
| 24, 2256 | 342 × 124 | text | Look for the flag worked into the decoration. And if you like secret doors, flip the medal at the top of this page and find the tiny one. Three knocks should do it. | 19/31 w400 Source Serif 4 jet / white |

#### Medal detail, back of the medal

`screens/MedalDetail-back.png`, `screens/MedalDetail-backDark.png` · 390 × 2440 · background bone / jet · no navigation bar

The same page after a tap: the back of the medal. Section 6.7.

Everything below the header is the same as Medal detail.

#### Medal detail, secret door open

`screens/MedalDetail-secret-open.png`, `screens/MedalDetail-secret-openDark.png` · 390 × 2440 · background bone / jet · no navigation bar

The same page after three knocks on the tiny door. Section 6.7.

Everything below the header is the same as Medal detail.

#### Collection, new collector

`screens/EmptyCollection.png`, `screens/EmptyCollectionDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

Shown at 0 medals. The three steps are a real sequence, so the numbers stay.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 246.6, 60 | 119.4 × 24 | text | 0 of 10 collected | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (0 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 137 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 20, 224 | 350 × 273 | box |  | bg lavender / indigo; radius 16 |
| 40, 246 | 310 × 29 | h2 | Earn your first medal | 24/29 w600 Jost jet / white |
| 40, 289 | 34 × 34 | text | 1 | 30/34 w600 Jost jet / pink center |
| 88, 294 | 198 × 24 | text | Pick a landmark on the map | 16/24 w400 Roboto jet / white |
| 40, 333 | 34 × 34 | text | 2 | 30/34 w600 Jost jet / pink center |
| 88, 338 | 256.5 × 24 | text | Go there and find the Lakbay marker | 16/24 w400 Roboto jet / white |
| 40, 377 | 34 × 34 | text | 3 | 30/34 w600 Jost jet / pink center |
| 88, 382 | 120.6 × 24 | text | Scan its QR code | 16/24 w400 Roboto jet / white |
| 40, 425 | 310 × 52 | button | Open map | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 43.5, 531.5 | 121 × 135 | image | PROJECT MEDAL Aguinaldo Shrine (locked) |  |
| 20, 674 | 168 × 21 | h2 | Aguinaldo Shrine | 16/21 w700 Roboto jet / white center |
| 20, 697 | 168 × 20 | text | 21 km away | 14/20 w400 Roboto indigo / mauve center |
| 219, 532 | 134 × 134 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove (locked) |  |
| 202, 674 | 168 × 42 | h2 | Tagaytay Ridge & Picnic Grove | 16/21 w700 Roboto jet / white center |
| 202, 718 | 168 × 20 | text | 5.1 km away | 14/20 w400 Roboto indigo / mauve center |

#### Medal case, no medals

`screens/EmptyCase.png`, `screens/EmptyCaseDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

Shown at 0 medals.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 246.6, 60 | 119.4 × 24 | text | 0 of 10 collected | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (0 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | text 16/24 w500 Roboto indigo / mauve |
| 195, 137 | 171 × 48 | button | Medal case | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 41, 222 | 76 × 84 | art | drawing |  |
| 153, 222 | 84 × 84 | art | drawing |  |
| 269, 222 | 84 × 84 | art | drawing |  |
| 99, 307 | 76 × 84 | art | drawing |  |
| 211, 307 | 84 × 84 | art | drawing |  |
| 41, 392 | 76 × 84 | art | drawing |  |
| 157, 392 | 76 × 84 | art | drawing |  |
| 269, 392 | 84 × 84 | art | drawing |  |
| 99, 477 | 76 × 84 | art | drawing |  |
| 211, 477 | 84 × 84 | art | drawing |  |
| 0, 565 | 390 × 195 | box |  | bg bone / jet |
| 20, 587 | 350 × 29 | h2 | Your case is empty | 24/29 w600 Jost jet / white center |
| 20, 630 | 350 × 46 | text | Scan the QR code at a landmark and its medal lands here. | 16/23 w400 Roboto indigo / mauve center |
| 20, 690 | 350 × 52 | button | Find the closest landmark | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |

#### Medals, loading

`screens/LoadingMedals.png`, `screens/LoadingMedalsDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 252.1, 60 | 113.9 × 24 | text | Loading medals | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (Loading) |  |
| 24, 137 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 137 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 43.5, 214 | 121 × 134 | art | drawing |  |
| 38.5, 358 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 62, 384 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |
| 219, 214 | 134 × 134 | art | drawing |  |
| 220.5, 358 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 244, 384 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |
| 43.5, 440 | 121 × 134 | art | drawing |  |
| 38.5, 584 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 62, 610 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |
| 219, 440 | 134 × 134 | art | drawing |  |
| 220.5, 584 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 244, 610 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |
| 37, 666 | 134 × 134 | art | drawing |  |
| 38.5, 810 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 62, 836 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |
| 225.5, 666 | 121 × 134 | art | drawing |  |
| 220.5, 810 | 131 × 16 | box |  | bg lavender / indigo; radius 6 |
| 244, 836 | 84 × 13 | box |  | bg lavender / indigo; radius 6 |

#### Medals, failed to load

`screens/ErrorMedals.png`, `screens/ErrorMedalsDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 342 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 24, 95 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 95 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 120, 212 | 150 × 166 | art | drawing |  |
| 55.8, 398 | 278.4 × 32 | h2 | Your medals didn’t load | 26/32 w600 Jost jet / white center |
| 32, 450 | 326 × 46 | text | The connection dropped. Medals you’ve earned are saved to your account. | 16/23 w400 Roboto indigo / mauve center |
| 32, 516 | 326 × 52 | button | Try again | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 32, 576 | 326 × 52 | button | Back to map | radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Collection, imperfect data

`screens/MixedData.png`, `screens/MixedDataDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

Edge cases: a scan waiting to sync, a missing picture, a very long name (cut after 2 lines), and an unavailable landmark at 55% opacity.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 243.5, 60 | 122.5 × 24 | text | 1 of 10, 1 waiting | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (1 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 137 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 43.5, 213.5 | 121 × 135 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 20, 356 | 168 × 21 | h2 | Aguinaldo Shrine | 16/21 w700 Roboto jet / white center |
| 65.8, 379 | 97.3 × 20 | text | Collected Dec 6 | 14/20 w400 Roboto indigo / lavender center |
| 44.8, 381 | 16 × 16 | icon | icon |  |
| 219, 214 | 134 × 134 | image | PROJECT MEDAL Sky Ranch Tagaytay (locked) |  |
| 309, 302 | 46 × 46 | box |  | bg pink; border 3 bone / jet; radius 50% |
| 320, 313 | 24 × 24 | icon | icon |  |
| 202, 356 | 168 × 21 | h2 | Sky Ranch Tagaytay | 16/21 w700 Roboto jet / white center |
| 202, 379 | 168 × 20 | text | Waiting to sync | 14/20 w400 Roboto jet / white center |
| 43.5, 440 | 121 × 134 | art | (Medal picture unavailable) |  |
| 20, 582 | 168 × 42 | h2 | Mount Palay-Palay Mataas-na-Gulod Protected Landscape | 16/21 w700 Roboto jet / white center |
| 20, 626 | 168 × 20 | text | 31 km away | 14/20 w400 Roboto indigo / mauve center |
| 225.5, 439.5 | 121 × 135 | box |  | opacity 0.55 |
| 225.5, 439.5 | 121 × 135 | image | PROJECT MEDAL Corregidor Island (locked) |  |
| 202, 582 | 168 × 21 | h2 | Corregidor Island | 16/21 w700 Roboto jet / white center |
| 202, 605 | 168 × 20 | text | No ferries today | 14/20 w400 Roboto jet / pink center |
| 37, 666 | 134 × 94 | image | PROJECT MEDAL People’s Park in the Sky (locked) |  |
| 20, 808 | 168 × 42 | h2 | People’s Park in the Sky | 16/21 w700 Roboto jet / white center |
| 225.5, 666 | 121 × 94 | image | PROJECT MEDAL Kaybiang Tunnel (locked) |  |
| 202, 808 | 168 × 21 | h2 | Kaybiang Tunnel | 16/21 w700 Roboto jet / white center |

#### Collection, largest text size

`screens/LargeText.png`, `screens/LargeTextDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

The largest system text size.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 20, 48 | 350 × 51 | h1 | Medals | 44/51 w600 Jost jet / white |
| 20, 109 | 350 × 32 | text | 3 of 10 collected | 26/32 w500 Roboto jet / white |
| 16, 151 | 342 × 32 | art | (3 of 10 medals collected) |  |
| 20, 193 | 175 × 60 | button | Collection | border-bottom 3 indigo / pink; text 24/24 w700 Roboto jet / white |
| 195, 193 | 175 × 60 | button | Medal case | text 24/24 w500 Roboto indigo / mauve |
| 20, 290 | 105 × 117 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 141, 316 | 229 × 32 | h2 | Aguinaldo Shrine | 26/32 w700 Roboto jet / white |
| 141, 352 | 229 × 29 | text | Collected Dec 6 | 22/29 w400 Roboto indigo / lavender |
| 20, 433 | 105 × 105 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 141, 437 | 229 × 64 | h2 | Tagaytay Ridge & Picnic Grove | 26/32 w700 Roboto jet / white |
| 141, 505 | 229 × 29 | text | Collected Dec 13 | 22/29 w400 Roboto indigo / lavender |
| 20, 564 | 105 × 105 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 141, 568 | 229 × 64 | h2 | Sky Ranch Tagaytay | 26/32 w700 Roboto jet / white |
| 141, 636 | 229 × 29 | text | Collected Dec 13 | 22/29 w400 Roboto indigo / lavender |

#### Toast in place, medal added

`screens/ToastSaved.png`, `screens/ToastSavedDark.png` · 390 × 844 · background bone / jet · navigation bar, Medals active

The Medals screen with a toast in place.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 24, 48 | 103.7 × 37 | h1 | Medals | 32/37 w600 Jost jet / white |
| 246.6, 60 | 119.4 × 24 | text | 3 of 10 collected | 16/24 w500 Roboto jet / white |
| 20, 95 | 342 × 32 | art | (3 of 10 medals collected) |  |
| 24, 137 | 171 × 48 | button | Collection | border-bottom 3 indigo / pink; text 16/24 w700 Roboto jet / white |
| 195, 137 | 171 × 48 | button | Medal case | text 16/24 w500 Roboto indigo / mauve |
| 20, 214 | 168 × 226 | button |  |  |
| 43.5, 213.5 | 121 × 135 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 20, 356 | 168 × 21 | h2 | Aguinaldo Shrine | 16/21 w700 Roboto jet / white center |
| 65.8, 379 | 97.3 × 20 | text | Collected Dec 6 | 14/20 w400 Roboto indigo / lavender center |
| 219, 214 | 134 × 134 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 202, 356 | 168 × 42 | h2 | Tagaytay Ridge & Picnic Grove | 16/21 w700 Roboto jet / white center |
| 243.9, 400 | 105.2 × 20 | text | Collected Dec 13 | 14/20 w400 Roboto indigo / lavender center |
| 222.9, 402 | 16 × 16 | icon | icon |  |
| 37, 440 | 134 × 134 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 20, 582 | 168 × 21 | h2 | Sky Ranch Tagaytay | 16/21 w700 Roboto jet / white center |
| 61.9, 605 | 105.2 × 20 | text | Collected Dec 13 | 14/20 w400 Roboto indigo / lavender center |
| 40.9, 607 | 16 × 16 | icon | icon |  |
| 225.5, 439.5 | 121 × 135 | image | PROJECT MEDAL Corregidor Island (locked) |  |
| 202, 582 | 168 × 21 | h2 | Corregidor Island | 16/21 w700 Roboto jet / white center |
| 202, 605 | 168 × 20 | text | 38 km away | 14/20 w400 Roboto indigo / mauve center |
| 37, 666 | 134 × 94 | image | PROJECT MEDAL People’s Park in the Sky (locked) |  |
| 20, 808 | 168 × 42 | h2 | People’s Park in the Sky | 16/21 w700 Roboto jet / white center |
| 225.5, 666 | 121 × 94 | image | PROJECT MEDAL Kaybiang Tunnel (locked) |  |
| 202, 808 | 168 × 21 | h2 | Kaybiang Tunnel | 16/21 w700 Roboto jet / white center |
| 16, 676 | 358 × 68 | box |  | bg indigo / lavender; radius 12 |
| 32, 692 | 36 × 36 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 80, 684 | 162.9 × 52 | text | Sky Ranch Tagaytay added | 16/22 w400 Roboto white / jet |
| 254.9, 688 | 55.1 × 44 | button | View | text 16/auto w700 Roboto pink / indigo center |
| 322, 688 | 44 × 44 | button | (Dismiss) |  |

### 8.5 Profile

#### Profile

`screens/Profile.png`, `screens/ProfileDark.png` · 390 × 844 · background bone / jet · no navigation bar

No navigation bar. The back arrow returns to the map.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 272 | box |  | bg bone / jet |
| 12, 44 | 48 × 48 | button | (Back to map) |  |
| 24, 104 | 65 × 72 | art | drawing |  |
| 105, 109.5 | 261 × 33 | h1 | Demo Collector | 28/33 w600 Jost jet / white |
| 105, 146.5 | 261 × 24 | text | demo@lakbay.test | 16/24 w400 Roboto indigo / mauve |
| 24, 196 | 342 × 52 | button |  |  |
| 21, 193 | 53 × 59 | art | drawing |  |
| 24, 196 | 47 × 52 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 82, 193 | 58 × 58 | art | drawing |  |
| 85, 196 | 52 × 52 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 148, 193 | 58 × 58 | art | drawing |  |
| 151, 196 | 52 × 52 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 217, 210 | 115 × 24 | text | 3 of 10 medals | 16/24 w500 Roboto jet / white |
| 24, 290 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 310.5 | 266 × 22 | text | Edit profile | 16/22 w400 Roboto jet / white |
| 24, 354 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 374.5 | 266 × 22 | text | Change password | 16/22 w400 Roboto jet / white |
| 24, 418 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 438.5 | 266 × 22 | text | Offline map | 16/22 w400 Roboto jet / white |
| 24, 482 | 342 × 64 | button |  |  |
| 64, 503 | 214.5 × 22 | text | Appearance | 16/22 w400 Roboto jet / white |
| 294.5, 503 | 35.5 × 22 | text | Light | 16/22 w400 Roboto indigo / mauve |
| 24, 706 | 342 × 52 | button | Sign out | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 764 | 342 × 48 | button | Delete account | text 16/24 w500 Roboto jet / pink |

#### Profile, long name and email

`screens/LongProfile.png`, `screens/LongProfileDark.png` · 390 × 844 · background bone / jet · no navigation bar

The name wraps up to 3 lines. The email breaks anywhere.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 360 | box |  | bg bone / jet |
| 12, 44 | 48 × 48 | button | (Back to map) |  |
| 24, 104 | 65 × 72 | art | drawing |  |
| 105, 104 | 261 × 84 | h1 | Maria Concepcion Evangelista-Villanueva de los Santos | 24/28 w600 Jost jet / white |
| 105, 192 | 261 × 72 | text | maria.concepcion.evangelista-villanueva@alumni.cavite-heritage-society.test | 16/24 w400 Roboto indigo / mauve |
| 24, 284 | 342 × 52 | button |  |  |
| 21, 281 | 53 × 59 | art | drawing |  |
| 24, 284 | 47 × 52 | image | PROJECT MEDAL Aguinaldo Shrine |  |
| 82, 281 | 58 × 58 | art | drawing |  |
| 85, 284 | 52 × 52 | image | PROJECT MEDAL Tagaytay Ridge & Picnic Grove |  |
| 148, 281 | 58 × 58 | art | drawing |  |
| 151, 284 | 52 × 52 | image | PROJECT MEDAL Sky Ranch Tagaytay |  |
| 217, 298 | 115 × 24 | text | 3 of 10 medals | 16/24 w500 Roboto jet / white |
| 24, 380 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 400.5 | 266 × 22 | text | Edit profile | 16/22 w400 Roboto jet / white |
| 24, 444 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 464.5 | 266 × 22 | text | Change password | 16/22 w400 Roboto jet / white |
| 24, 508 | 342 × 64 | button |  | border-bottom 1 indigo 24% / lavender 26% |
| 64, 528.5 | 266 × 22 | text | Offline map | 16/22 w400 Roboto jet / white |
| 24, 572 | 342 × 64 | button |  |  |
| 64, 593 | 214.5 × 22 | text | Appearance | 16/22 w400 Roboto jet / white |
| 294.5, 593 | 35.5 × 22 | text | Light | 16/22 w400 Roboto indigo / mauve |
| 24, 706 | 342 × 52 | button | Sign out | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |
| 24, 764 | 342 × 48 | button | Delete account | text 16/24 w500 Roboto jet / pink |

#### Edit profile

`screens/EditProfile.png`, `screens/EditProfileDark.png` · 390 × 844 · background bone / jet · no navigation bar

Shown before any change.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 12, 44 | 48 × 48 | button | (Back to profile) |  |
| 24, 100 | 342 × 37 | h1 | Edit profile | 32/37 w600 Jost jet / white |
| 24, 155 | 80 × 89 | art | (Your initials, no photo yet) |  |
| 168, 162.5 | 95.4 × 48 | text | Upload photo | border 2 indigo / lavender; radius 12; text 16/24 w500 Roboto indigo / lavender |
| 140, 176.5 | 20 × 20 | icon | icon |  |
| 124, 164.5 | 155.4 × 44 | input | empty | opacity 0; text 0/auto w400 Roboto indigo / lavender |
| 122, 216.5 | 244 × 20 | text | JPG or PNG, up to 5 MB | 14/20 w400 Roboto indigo / mauve |
| 24, 262 | 342 × 24 | text | Name | 16/24 w500 Roboto jet / white |
| 24, 292 | 342 × 52 | input | value "Demo Collector" | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 362 | 342 × 24 | text | Email | 16/24 w500 Roboto jet / white |
| 24, 392 | 342 × 52 | input | value "demo@lakbay.test" | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 462 | 342 × 52 | button | Save changes | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Change password

`screens/ChangePassword.png`, `screens/ChangePasswordDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 12, 44 | 48 × 48 | button | (Back to profile) |  |
| 24, 100 | 342 × 37 | h1 | Change password | 32/37 w600 Jost jet / white |
| 24, 155 | 342 × 24 | text | Current password | 16/24 w500 Roboto jet / white |
| 24, 185 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 24, 255 | 342 × 24 | text | New password | 16/24 w500 Roboto jet / white |
| 24, 285 | 342 × 52 | input | empty | bg white / jet; border 1 violet; radius 10; text 16/auto w400 Roboto jet / white |
| 316, 287 | 48 × 48 | button | (Show password) |  |
| 50, 351 | 128.2 × 20 | text | At least 8 characters | 14/20 w400 Roboto indigo / mauve |
| 24, 352 | 18 × 18 | icon | icon |  |
| 50, 375 | 125.2 × 20 | text | At least one number | 14/20 w400 Roboto indigo / mauve |
| 24, 376 | 18 × 18 | icon | icon |  |
| 24, 413 | 342 × 52 | button | Save password | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Offline map

`screens/OfflineMap.png`, `screens/OfflineMapDark.png` · 390 × 844 · background bone / jet · no navigation bar

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 12, 44 | 48 × 48 | button | (Back to profile) |  |
| 24, 100 | 342 × 37 | h1 | Offline map | 32/37 w600 Jost jet / white |
| 24, 155 | 342 × 180 | box |  | radius 16 |
| 4, -95 | 450 × 846.3 | image | live map |  |
| 24, 353 | 342 × 27 | h2 | Cavite | 22/27 w600 Jost jet / white |
| 24, 380 | 342 × 23 | text | Saved today at 2:10 PM | 16/23 w400 Roboto indigo / mauve |
| 24, 421 | 342 × 46 | text | Landmarks and roads stay visible without a signal. Directions still need a connection. | 16/23 w400 Roboto indigo / mauve |
| 24, 485 | 342 × 56 | text | Update over Wi-Fi only | 16/24 w500 Roboto jet / white |
| 340, 500 | 26 × 26 | input | [checked] | 26 square, `text.link` with a `background` check when on |
| 24, 559 | 342 × 52 | button | Update map | bg indigo / pink; radius 12; text 16/22 w500 Roboto white / jet center |
| 24, 629 | 342 × 52 | button | Remove from phone | border 2 indigo / lavender; radius 12; text 16/22 w500 Roboto indigo / lavender center |

#### Appearance, light and dark

`screens/Appearance.png`, `screens/AppearanceDark.png` · 390 × 844 · background bone / jet · no navigation bar

Changing the choice recolors the app at once. The picture shows Light chosen in light mode and Dark chosen in dark mode.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 844 | box |  | bg bone / jet |
| 12, 44 | 48 × 48 | button | (Back to profile) |  |
| 24, 100 | 342 × 38 | h1 | Appearance | 32/38 w600 Jost jet / white |
| 24, 158 | 342 × 98 | box |  | border 1 violet; radius 16 |
| 41, 195 | 24 × 24 | input | radio button, off | `text.link` when on, `border.control` ring when off |
| 81, 186 | 110.3 × 19 | text | Same as phone | 16/22 w700 Roboto jet / white |
| 81, 209 | 188.3 × 18 | text | Follows your phone’s setting | 15/22 w400 Roboto indigo / mauve |
| 297, 171 | 52 × 72 | art | drawing |  |
| 24, 268 | 342 × 100 | box |  | light: border 2 jet; radius 16. dark: border 1 violet; radius 16 |
| 42, 306 | 24 × 24 | input | radio button, selected in the light picture | `text.link` when on, `border.control` ring when off |
| 82, 297 | 36.4 × 19 | text | Light | 16/22 w700 Roboto jet / white |
| 82, 320 | 156.5 × 18 | text | Bone white background | 15/22 w400 Roboto indigo / mauve |
| 296, 282 | 52 × 72 | art | drawing |  |
| 24, 380 | 342 × 98 | box |  | light: border 1 violet; radius 16. dark: border 2 white; radius 16 |
| 41, 417 | 24 × 24 | input | radio button, selected in the dark picture | `text.link` when on, `border.control` ring when off |
| 81, 408 | 33.4 × 19 | text | Dark | 16/22 w700 Roboto jet / white |
| 81, 431 | 143.1 × 18 | text | Jet black background | 15/22 w400 Roboto indigo / mauve |
| 297, 393 | 52 × 72 | art | drawing |  |
| 24, 498 | 342 × 48 | text | Changes right away on this phone. The scanner stays dark in both. | 16/24 w400 Roboto indigo / mauve |

#### Delete account, confirm

`screens/DeleteAccount.png`, `screens/DeleteAccountDark.png` · 390 × 844 · background bone / jet · no navigation bar

Profile stays visible behind the scrim. Shown with a wrong username typed.

| x, y | w × h | What | Content | Style |
|---|---|---|---|---|
| 0, 0 | 390 × 844 | box |  | bg jet 64% |
| 0, 476 | 390 × 368 | box |  | bg bone / jet; radius 20 top; in dark, border-top 1 violet |
| 334, 488 | 48 × 48 | button | (Close) |  |
| 20, 500 | 350 × 32 | h2 | Delete your account? | 26/32 w600 Jost jet / white |
| 20, 540 | 350 × 46 | text | Your profile and 3 medals will be removed. This can’t be undone. | 16/23 w400 Roboto indigo / mauve |
| 20, 606 | 350 × 24 | text | Type 'username' to confirm | 16/24 w500 Roboto jet / white |
| 20, 636 | 350 × 20 | text | Your username is Demo Collector | 14/20 w400 Roboto indigo / mauve |
| 20, 662 | 350 × 52 | input | value "Demo Colector" | light: bg white; border 2 jet; radius 10; 4 px pink ring outside; text 16/auto w400 Roboto jet. dark: bg jet; border 2 pink; radius 10; text 16/auto w400 Roboto white |
| 20, 720 | 18 × 18 | icon | icon |  |
| 44, 720 | 215.9 × 20 | text | That doesn’t match your username | 14/20 w400 Roboto jet / pink |
| 20, 760 | 350 × 52 | button | Delete account | bg lavender / indigo; radius 12; text 16/22 w500 Roboto indigo / lavender center |


---

## 9. Data

### 9.1 Landmarks

| Landmark | Town | Medal shape | Medal image |
|---|---|---|---|
| Aguinaldo Shrine | Kawit | hexagon | project folder |
| Tagaytay Ridge & Picnic Grove | Tagaytay | circle | project folder |
| Sky Ranch Tagaytay | Tagaytay | circle | project folder |
| Corregidor Island | Cavite City | hexagon | project folder |
| People’s Park in the Sky | Tagaytay | circle | project folder |
| Kaybiang Tunnel | Ternate | hexagon | project folder |
| 4 more | from the project | from the project's image | project folder |

The design shows 10 landmarks but only had names for 6. **Take all names, places and shapes from the project's data.** Text like "[Landmark 7 name]" is a placeholder and must never ship.

### 9.2 Sample content, not real data

Replace these with live values: names, emails, dates, distances, counts, "2 tries left", "Saved today at 2:10 PM", "No ferries today", and the QR code in the scanner pictures.

"Mount Palay-Palay Mataas-na-Gulod Protected Landscape" is there to test long names. Don't add it as a landmark because of this file.

### 9.3 Ask the owner before you build these

These are designed but may not exist in the app yet:

- Google sign-in, and its official logo.
- Reset password, sign-in attempt limits, change password and profile photos.
- The 8-character marker code and the check that a person is at the landmark.
- Offline map and offline scan sync.
- Opening hours, entry fees and articles for each landmark. The Aguinaldo Shrine hours and history came from news and reference pages and need checking.
- The photo in the Aguinaldo Shrine article. Leave the `surface.card` box until one is supplied.

---

## 10. Check your work

For every screen:

1. Render it at 390 × 844 at 2x with the sample content. Use the project's screenshot test tool, or add one if the owner agrees.
2. Compare it with `lakbay-design/screens/<name>.png` and `<name>Dark.png`. Ignore the medal images, map tiles, system bars and scroll bars.
3. Fix any difference over 1 px in position or size, and any difference in color, font, weight or wording.
4. Report what still differs and why.

Before you call the work done:

- [ ] Every medal comes from the project's folder. Nothing was copied from `lakbay-design/`, and no "PROJECT MEDAL" placeholder is in the app
- [ ] Every screen was compared in light and in dark, and switching mode loses nothing
- [ ] Every background is `#F9F6EE` or `#030303`. No old green, gold, orange or indigo-night color is left
- [ ] Confetti plays once and leaves nothing behind. The medal flips on the reveal and on medal detail
- [ ] No raw hex values outside the theme and the vector files
- [ ] Jost, Roboto and Source Serif 4 are bundled and really used
- [ ] No default framework colors, ripples or shadows show where they aren't listed
- [ ] The navigation bar is hidden wherever section 3 says so
- [ ] Main buttons stay grey until the form is valid
- [ ] The flip, tilt shine, secret door and reveal match sections 6.7 and 7
- [ ] Reduced motion, the largest text size, TalkBack or VoiceOver, and a keyboard were all tried
- [ ] Every empty, loading, error, offline and long-text screen in section 8 exists
- [ ] No sample data or bracketed placeholder is left

---

## 11. App icon

The mascot leans in from the right with one hand up, on pink `#F7BFE0`. The files are in `lakbay-app-icon/`. Use them as they are.

1. List the launcher icon files the project has now and which ones you will replace. Wait for approval.
2. Copy `lakbay-app-icon/android/res/` into the app module's `res/`. Remove old launcher files that would conflict.
3. The manifest must point to `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`.
4. If the app sends notifications, use `ic_stat_lakbay` as the small icon.
5. `store/` holds the Google Play and App Store images. They don't go into the app.
