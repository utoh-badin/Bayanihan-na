# Isla Bayanihan (Android)

A cozy native Android (Kotlin + Jetpack Compose) social game inspired by Filipino barangay life, rewritten from the original React/Web prototype.

## Features
- **Jeepney Intro Cinematic & Fare Choice**: Choose your home barangay (`Brgy. Baybayin`, `Brgy. Bundok-Tala`, or `Brgy. Kanto-Buhay`) and tip generously or short the fare.
- **Character Creator**: Customize your chibi name, Babae/Lalaki style, and 8 ready-made Filipino outfit presets with an interactive draggable turntable preview.
- **3 Playable Barangays & Inter-Barangay Jeepneys**: Explore each barangay's plaza, sari-sari store, mango grove, and pier/creek, then hop on parked jeepneys at the Paradahan to visit rival barangays in Trade-Only Visitor Mode.
- **Real-Time Bayanihan World Feedback**: Sharing (`Ambag`) and cleaning trash raise the Bayanihan meter, brightening the sky and festival banderitas; hoarding lowers it and sparks villager gossip bubbles.
- **Starter Quest Chain & Expressive Villagers**: Talk with Pinsan Miguel, Kapitan Cardo, Aling Bebang, and Kuya Bogart to clean kalat, gather mangoes/fish, check the purok bulletin, and earn rewards.
- **Fishing Mini-Game & Isda Journal**: Cast, wait for the bite, hit the green tension zone twice, and collect 8 Filipino fish species from Bangus and Galunggong to Tanigue and Golden Koi.
- **Procedural Cozy Audio & Orbiting Minimap**: Built-in `AudioTrack` marimba/chime synthesizer with mute toggle, plus a live mini-planet radar globe and local progress saving.

## Limitations / Notes
- The original Three.js WebGL renderer was rewritten as a native Jetpack Compose 2.5D depth-sorted diorama canvas for reliable offline performance on Android without requiring WebView or CDN scripts.
- All data saves locally on-device via `SharedPreferences`.
