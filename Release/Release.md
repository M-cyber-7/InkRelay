# InkRelay 1.0.0

InkRelay connects a BOOX stylus to a Windows or Linux desktop over Wi-Fi or USB. This release adds a live pressure meter, a pressure history graph, and an animated desktop interface. The Windows host supports pressure-sensitive Windows Ink input and a separate mouse mode.

## Windows x64

Open `InkRelay.exe` directly from this folder or copy it anywhere on your PC. The executable contains the app and Java runtime. It unpacks the runtime into the Windows temporary directory while InkRelay runs and removes it after a normal exit.

The Windows build is unsigned. Use Windows 10 version 1809 or later.

## Linux

Extract `InkRelay-1.0.0-Linux.zip` or use the `Linux` directory here. Install a desktop Java runtime version 17 or later and grant your user write access to `/dev/uinput`. Open a terminal inside the extracted directory and run

```sh
sh inkrelay.sh
```

The launcher works without an executable bit. You can also run `java -jar InkRelay.jar`. If the device node is missing, check whether the Linux uinput module is loaded. Desktop tablet mapping depends on your compositor.

## Connect your BOOX

1. Open the existing Virtual Tablet Android client on the BOOX. Press Back for connection settings.
2. Select the same transport and port on both devices. The default port is `9999`.
3. For Wi-Fi, enter the host IP from InkRelay and the port in their separate Android fields. The optional desktop **Tablet IP filter** restricts the sender address. Use a trusted network because the UDP protocol has no authentication.
4. For USB, authorize USB debugging and run the ADB command from **Tablet setup** on the computer. The default is `adb reverse tcp:9999 tcp:9999`.
5. Choose the target display and tablet orientation, select **Start server**, then save the settings on the BOOX.

## Check pressure

Make a stroke from light to firm. The meter shows the pressure received from the tablet. For variable brush strokes on Windows, choose **Windows Ink**, enable **Variable pen pressure**, and choose a pressure-sensitive brush in your drawing application. **Mouse only** sends standard cursor movement and clicks.

## Verification and license

The packaged Windows application opened and closed on Windows 11. Local TCP and UDP pressure tests passed. The Linux launcher passed shell syntax checks. Physical tablet input and Linux uinput still need testing on hardware.

InkRelay source is licensed under GPL-3.0-only. The application license is included in each package. Dependencies and the bundled Windows runtime carry their own license notices.

