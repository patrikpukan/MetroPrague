# Metro Prague for iOS

The native SwiftUI app. Feature behavior is specified in
[`../docs/product/features/`](../docs/product/features/), and platform status is in
[`../docs/product/parity.md`](../docs/product/parity.md).

## Requirements

- Xcode 27 or later. The project uses Xcode 27's JSON project format.
- An iPhone simulator running iOS 26 or later. The deployment target is iOS 26.0.

## First-Time Setup

None for the simulator; no API key is needed. To run on a physical device, copy
`Config/Secrets.example.xcconfig` to `Config/Secrets.xcconfig` (gitignored) and set
`DEVELOPMENT_TEAM`.

## Run

Open `MetroPrague.xcodeproj` in Xcode and run the `MetroPrague` scheme on an iPhone simulator.

From the command line, in this directory:

```sh
DEST="$(scripts/simulator-destination.sh)"
xcodebuild build -project MetroPrague.xcodeproj -scheme MetroPrague -destination "$DEST" -derivedDataPath build
xcodebuild test  -project MetroPrague.xcodeproj -scheme MetroPrague -destination "$DEST" -derivedDataPath build
xcrun swift-format lint --strict --recursive MetroPrague MetroPragueTests
```

## Data

All builds, including Release, load live data through the caching proxy in
[`../backend/`](../backend/README.md), which holds the Golemio key. The app contains no key. Unit-test
launches use mock data.
