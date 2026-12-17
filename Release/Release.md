# InkRelay downloads

InkRelay turns a stylus-capable Android device into a pen tablet for a Windows or Linux computer. It forwards pen input over local Wi-Fi or USB and shows live position and pressure on the desktop.

## Windows x64

Open `InkRelay.exe` on Windows 10 version 1809 or later. This portable executable includes Java and extracts the runtime to a temporary directory while the app runs. It removes the temporary files after a normal exit. The executable is unsigned.

## Linux

Extract `InkRelay-1.0.0-Linux.zip`. Install desktop Java 17 or later and ensure your user has write access to `/dev/uinput`. From the extracted directory, run

```sh
sh inkrelay.sh
```

You can also run `java -jar InkRelay.jar`. If the device node is missing, check whether the `uinput` kernel module is loaded.

## Android

Install the `boox-tablet-debug.apk` client on a stylus-capable device running Android 8.0 or later. The 1.0.1 client suggests an editable Wi-Fi address when you switch from USB and saves up to 10 Wi-Fi addresses for reuse.

See the [setup guide and screenshots](../README.md) for connecting over Wi-Fi or USB, mapping a display, and checking pen pressure.

## Verification and license

The standalone Windows app opened from a folder containing only the EXE and removed its temporary runtime on exit. The desktop host passed local TCP and UDP pressure tests. The Android address history was tested in an emulator. Linux launcher syntax was checked. Physical pen input and Linux uinput still need hardware testing.

InkRelay is licensed under [GPL-3.0-only](../LICENSE). Bundled dependencies and runtimes retain their own license notices.

