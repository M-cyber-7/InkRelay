# InkRelay

See the [release guide](Release/Release.md) for ready-to-run Windows and Linux packages.

Use a BOOX Note Air 4C as a pen tablet for a Windows or Linux computer. The project includes a desktop host and an Android client. It carries pen position, hover, contact, and pressure over local Wi-Fi or USB.

On Windows, choose **Windows Ink** for pressure-aware apps or **Mouse only** for standard cursor movement and clicks. On Linux, the host creates a virtual tablet through `uinput`. Pressure support depends on the drawing application and its selected tablet input mode.

## Requirements

- Windows 10 version 1809 or later, or a Linux desktop with access to `/dev/uinput`
- Java 17 or 21 for the desktop host
- A BOOX Note Air 4C or another Android device with an active stylus and Android 8.0 or later
- A shared Wi-Fi network, or [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) for USB

## Build

### Desktop host

From the repository root, with JDK 17 or 21 and Maven installed:

```sh
mvn -f host-server/pom.xml package
java --enable-native-access=ALL-UNNAMED -jar host-server/target/virtual-tablet-server-1.0-SNAPSHOT.jar
```

You can also run the Gradle wrapper in `host-server/` with `gradlew.bat jar` on Windows or `sh gradlew jar` on Linux. Its runnable JAR is in `host-server/build/libs/`.

On Windows, `run.bat` opens the GUI using the rebuilt JAR. If a release download contains a standalone JAR, you can open it directly with the same `java -jar` command.

On Linux, the user running the host needs write access to `/dev/uinput`. Use your distribution's device-permission mechanism to grant that access, then sign out and back in if your group membership changed. If the device node is missing, check that the `uinput` kernel module is loaded.

### Android client

Open `android-client/` in Android Studio with Android SDK Platform 34 installed. You can also run the wrapper from inside `android-client/` using JDK 17 or 21:

```sh
# Windows
.\gradlew.bat assembleDebug
# Linux
sh gradlew assembleDebug
```

The APK is created at `android-client/app/build/outputs/apk/debug/app-debug.apk`. Install it from Android Studio or with `adb install path/to/app-debug.apk`. An existing build with a different signing key cannot be updated by a debug APK. Use a release signing key kept outside the repository for a public APK intended to support future in-place updates.

## Connect

### Wi-Fi

1. Put both devices on the same trusted network.
2. On the host, select **Wi-Fi (UDP)** and start the server. The default port is `9999`.
3. On the BOOX, open the client and press Back to open its settings. Choose Wi-Fi and enter the host IP and matching port, then select **Save & Connect**. When switching from USB to Wi-Fi, replace the X in the suggested address or choose a saved host from **Recent Wi-Fi addresses**.
4. If you enter a **Tablet IP filter** in the desktop host before starting it, the host filters packets by that address. Wi-Fi packets are unauthenticated and unencrypted. Keep the socket on a trusted network and allow it through the firewall only where needed.

### USB

1. Enable USB debugging on the BOOX, connect it, and approve the computer on the tablet.
2. On the host, select **USB (ADB)** and start the server. Run the command shown in **Tablet setup**. The default is:

   ```sh
   adb reverse tcp:9999 tcp:9999
   ```

3. In the Android app settings, select USB, enter the same port, and save. The USB host listener binds to loopback.

## Test Windows pressure

1. Select **Windows Ink** and enable **Variable pen pressure** on the host.
2. Draw lightly and then firmly. The host's **Tablet pressure** reading should change. This measures the sample received from the BOOX.
3. In your drawing app, select its Windows Ink or Windows Pointer input option and use a brush with pressure enabled for size or opacity. Relaunch the app if it requires that after changing its tablet API.
4. If the live reading changes but the brush does not respond, check the host for an injection error, then confirm the brush and tablet input settings. For a mouse-only app, select **Mouse only** on the host.

The **Fit proportions** mapping keeps circles round and centers the reachable area. **Fill display** uses the entire target display. Set **Tablet rotation** to the orientation in use on the BOOX.

## Source layout

- `host-server/` contains the Java desktop GUI, transport, mapping, and Windows and Linux input backends.
- `android-client/` contains the Android stylus surface and the Wi-Fi and USB senders.
- Both transports use 20-byte little-endian pen samples with a normalized pressure field. The existing Android client protocol is unchanged.

## License

This project's source is licensed under the GNU General Public License, version 3.0 only. See [LICENSE](LICENSE). Bundled dependencies remain under their respective licenses. BOOX is a trademark of its owner. This project is independent.



