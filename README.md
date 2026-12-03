# Level Capacity Editor

- **Author:** Scott Zastrow
- **University:** University of St. Thomas
- **Course:** SEIS 606 — Vibe Coding, Fall 2026
- **Assignment:** Reverse Engineer Activity
- **Date:** December 2, 2026

I built this prototype during a 20-minute coding challenge for the Reverse Engineer Activity.

A standalone Java Swing level editor with single-shape and area-fill placement,
a 20-shape capacity indicator, reset, and light/dark modes.

## Run with JDK 21

In IntelliJ IDEA, open the project folder, set the Project SDK to JDK 21, and
mark `src` as a Sources Root if necessary. Run `LevelCapacityEditor.main()`
using the gutter icon.

Alternatively, from the project directory in Windows PowerShell:

```powershell
javac -encoding UTF-8 -d out src\LevelCapacityEditor.java
java -cp out LevelCapacityEditor
```

In Single mode, drag a tray shape onto the level. In Fill Area mode, select a
tray shape and drag a rectangle on the level. Use **Reset Map** to clear it.
