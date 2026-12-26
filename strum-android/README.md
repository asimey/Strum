# Strum (stage 1)
Open this folder in Android Studio (JDK 17), let Gradle sync, run on a phone. Tests: MusicTest.

Samples: put 16-bit PCM WAV single notes in app/src/main/assets/samples, named by MIDI number
(40.wav = low E2, 45, 50, 55, 59, 64, ...). One every 3-4 semitones up to about 80 is a good start.
Use recordings whose licence allows use in your app.

Not yet: Oboe (uses AudioTrack), audio focus, metronome, next-bar/instant switching, progressions,
songs, favorites, custom patterns, search, extended chords, Room, DataStore, Hilt.
