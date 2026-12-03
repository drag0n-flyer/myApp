# Alive pass: motion, feedback and touch (all apps)

Lead's spec, 2026-12-03. The owner asked for a "working, alive, WhatsApp-like UI". Measured on
2026-12-03: only six source files per platform use any animation. Screens change state by
jumping, which is a large part of why the apps feel like templates. This pass adds the small
movements and touches a daily messenger has. It changes no feature, no layout and no words.

## Rules
- Motion explains a change: where something came from, what it became. Nothing moves for
  decoration, nothing loops except "typing", "recording" and "ringing".
- Three timings only. Quick: 120 ms (icon and colour changes). Standard: 200 ms, ease-out
  (things entering or moving). Spring: damping 0.7, stiffness about 400 (things that pop:
  reactions, badges, the send button). Exits are faster than entrances (120 ms).
- Reduce motion / remove animations: every movement becomes a cross-fade or nothing.
- Never animate layout of the whole message list. Animate the item, not the list. Scrolling
  must stay smooth: check with a long chat (500 messages) before and after.
- Haptics are light and rare: send, long-press menu, reaction added, swipe-to-reply threshold,
  toggle changed, call connected, call ended, error (one "reject" tick).

## Chat list
1. A chat that gets a new message moves to the top with an item-placement animation.
2. The unread badge pops in (spring) and its number rolls (old up and out, new in from below).
3. "typing…" replaces the last-message preview in accent with a cross-fade, and back.
4. Delivery ticks in the preview cross-fade between states.
5. The compose button reacts to press (scale 0.94) and hides on scroll down, returns on scroll up.
6. Opening a chat: the platform's push transition; the row keeps its pressed state until it starts.
7. First load shows placeholder rows (avatar circle and two bars, gentle shimmer), not a spinner.

## Chat
1. A sent message rises from the composer: starts 12 pt lower at 98% scale and fades in
   (standard). An incoming message fades in from 8 pt lower.
2. Ticks: clock → one tick → two ticks → blue, each change a quick cross-fade with a small pop.
3. Typing indicator: an incoming bubble with three dots bouncing in sequence; it grows in and
   shrinks out, and the list follows it only when the person is at the bottom.
4. Composer: the microphone and send buttons morph into each other (scale and fade through) when
   text appears or goes; the camera button slides away. The field grows line by line smoothly.
5. Reply and edit bars slide up from behind the composer and slide back.
6. Long-press on a message: haptic, the message lifts slightly, the reaction bar grows out of it
   (spring, emoji staggered by 20 ms), the rest dims.
7. A reaction lands with a pop on its chip; the count rolls.
8. Tapping a quoted reply scrolls to the original and flashes its background once (accent
   container, 600 ms fade).
9. The scroll-to-bottom button scales in when the person scrolls up; its unread count pops.
10. The date pill floats at the top while scrolling and fades 1 s after scrolling stops.
11. Voice message: play and pause morph; the waveform fills as it plays; while recording, the
    microphone pulses and the timer counts.
12. Photo: tapping grows the picture from its bubble into the viewer and back (shared element
    where the platform supports it without a new dependency, else scale and fade from the bubble's
    position). Drag down to dismiss with the background fading.
13. A deleted message collapses its content into the "deleted" line with a cross-fade.

## Calls
1. Ringing: two soft rings pulse out from the avatar; the accept and decline buttons respond to
   press (scale) and decline/accept give a haptic.
2. Connecting → connected: the status text cross-fades to the timer; one haptic.
3. Mute, speaker and camera buttons: icon morph and fill change (quick), with a light haptic.
4. Ending: the screen fades out over 200 ms after "Call ended" shows briefly.

## Everywhere
1. Tab bar: the selected icon fills and its indicator slides; content cross-fades between tabs.
2. Sheets, menus and dialogs use the platform's own transitions; nothing appears without one.
3. Switches, checkmarks and selection rows animate their state; pressed states on every row.
4. Lists that load show placeholder rows; content replaces them with a cross-fade.
5. Snackbars and banners (offline, suspended, new messages) slide in and out.
6. Errors in fields: the helper text cross-fades to the error and the field shakes once.

## Checks
- A test (or a screen-recorded walk on the emulator / the UI test tour on Apple) for: send,
  receive, typing, reaction, reply jump, photo open and close, call ring, with frames saved for
  the lead's review.
- Scrolling a 500-message chat and the chat list stays smooth; no dropped-frame regression. On
  Apple the group-chat scroll test (`testScrollingUpInAGroupWithUnreadMarkerKeepsTheAppResponsive`)
  must stay green.
- Everything works with reduce-motion on.
