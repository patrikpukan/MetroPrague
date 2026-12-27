# Wear OS app and widget — Android Plan

## Goal

Add a simple Wear OS app that shows the favorites and their next departures, and one widget that shows
a single chosen favorite.

## Spec rules

All **Must match** rules of `docs/product/features/wear-os.md`, which builds on `favorites-home.md`
(rules 1–4) and `metro-data-sync.md` (rules 3 and 5).

## Implementation

- Modules: `:core` holds the code both apps use, moved from `:app` with unchanged packages. `:wear` is
  the watch app, with the phone's application ID, because the Data Layer requires it.
- Sync: the phone publishes the favorites as one Data Layer item on every start and change. The watch
  reads it when the app opens, and through a listener service while closed. `standalone` is `false`.
- Departures: the watch calls the proxy through the shared, paced client with `refreshStations`.
- Widget station: one choice for the whole watch, not one per widget instance. It is simpler to explain
  and works from both the app and the system's widget editor.
- Widget document: the system draws the widget, and the app may not run for hours. So each document
  carries all departures needed until its board expires. The host computes the countdown, the move to
  the next train, and the expiry from its own clock, which costs no app wakeups.
- Expiry alarm: the host's clock starts again every day, so a day-old document would look fresh for
  five minutes. After the board expires, one alarm that does not wake the watch replaces the document
  with an expired one, without a download. A restart and a time zone change do the same. One gap is
  accepted: when clocks go back in autumn, an hour-old document can look fresh between 2:00 and 3:00,
  when the metro does not run.

## What the Wear OS 7.1 host does differently

Found on the emulator (renderer 1.6.1); the library accepts all of these without a warning:

- `dayOfYear`, `dayOfMonth`, `year`, and `utcOffsetSeconds` are 0 when read as integers. Only the time
  of day and the month are right, so the countdown uses the local time of day.
- `spacedBy` in a row is not subtracted from a `weight` child, which cuts off the last child.
- Its picker lists only services that declare the tile action, so the widget service declares both the
  widget and the tile action. The tile schema version keeps old tile renderers away.

## Checks

Unit tests cover the widget state and the station choice. Check the rest on a Wear OS emulator: both
widget sizes, the countdown, the next train, expiry, tap to refresh, and a changed station.
