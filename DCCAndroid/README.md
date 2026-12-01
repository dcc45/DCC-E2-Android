# DCC Android redesign

This Android project provides the redesigned Jetpack Compose interface for Enigma2/Dreambox control.

## Restored receiver tools

- Telnet command console
- FTP connection test and `/tmp` listing
- Receiver screenshot capture saved to `Pictures/DCC`
- Standalone signal meter with satellite and transponder reference selection, live SNR, AGC, and BER readings
- Remote control, text input, PVR, bouquets, SoftCam, live video, and audio

The signal meter reads the receiver's current tuner values through the Enigma2 Web Interface. Satellite/transponder fields are reference selections; standard WebInterface endpoints cannot tune an arbitrary transponder. FTP, Telnet, screenshot, and signal features require the corresponding services/API endpoints to be enabled and reachable on the configured receiver.
