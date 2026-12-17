# InkRelay

**Use an Android phone or tablet as a pen tablet for your Windows or Linux computer.**

InkRelay sends stylus movement, contact, and pressure from the Android screen to your computer over Wi-Fi or USB. Write, sketch, annotate, or move the desktop pointer with your pen. The drawing app runs on your computer while the Android app acts as the pen surface.

![InkRelay desktop dashboard showing connection settings, display mapping, and the live pen preview](docs/screenshots/desktop.png)

## Device support

InkRelay works with Android 8.0 or later on phones and tablets that report pen input to Android. The BOOX Note Air 4C is one example. Hover, pressure, and eraser support depend on the device and pen. A pen that registers as a finger touch cannot send stylus input through InkRelay.

| Desktop | Input |
| --- | --- |
| Windows x64, Windows 10 version 1809 or later | Use **Windows Ink** for pressure-aware apps or **Mouse only** for cursor movement and clicks. |
| Linux desktop | InkRelay creates a virtual tablet through `/dev/uinput`. The host needs desktop Java 17 or later and write access to the device node. Configure tablet handling in your desktop environment or drawing app as needed. |

## Install

1. Get the Windows EXE or Linux ZIP and the Android APK. The [release guide](Release/Release.md) lists the files and requirements.
2. Open `InkRelay.exe` on Windows. It includes Java. On Linux, extract the ZIP and run `sh inkrelay.sh` from the extracted directory.
3. Install the APK on your Android device. Open the app, then press Back to open connection settings.

## Connect over Wi-Fi

1. Connect both devices to the same trusted network.
2. On the desktop, select **Wi-Fi (UDP)**, choose the target display, and select **Start server**. The default port is `9999`.
3. On Android, select **Wi-Fi (UDP)**. Enter the host IP shown in **Tablet setup** and put the port in its separate field. Replace the example `192.168.1.X` with the address shown on your computer.
4. Tap **Save & Connect**. To reuse an address later, tap **Recent Wi-Fi addresses**. The Android app keeps up to 10 saved addresses.

<img src="docs/screenshots/android-wifi.png" alt="Android Wi-Fi settings with the host address, port, and recent-address button" width="300"> <img src="docs/screenshots/android-history.png" alt="Android recent Wi-Fi address menu with two selectable example addresses" width="300">

The screenshots use example addresses. If several devices share the network, enter your Android device’s IP in the optional **Tablet IP filter** before starting the host. Wi-Fi traffic is unauthenticated and unencrypted.

## Connect over USB

1. Install [ADB from Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), enable USB debugging on Android, plug in the device, and approve the computer.
2. On the desktop, select **USB (ADB)** and start the server. Run the command shown in **Tablet setup**. For the default port, run

   ```sh
   adb reverse tcp:9999 tcp:9999
   ```

3. On Android, select **USB (TCP via adb)**, enter the matching port, then tap **Save & Connect**. The USB host address is set automatically.

## Map the pen and check pressure

- **Fit proportions** preserves the shape of your strokes and centers the active area. **Fill display** maps the pen surface across the full target display.
- Set **Tablet rotation** to match how you hold your Android device.
- Draw lightly and then firmly. The desktop **Tablet pressure** meter shows the samples sent by the Android device.
- On Windows, select **Windows Ink** and enable **Variable pen pressure**. In your drawing app, choose its Windows Ink or Windows Pointer input option and a brush that uses pressure for size or opacity.

## Build from source

Use JDK 17 or 21. Build the desktop host with Maven from the repository root.

```sh
mvn -f host-server/pom.xml package
java --enable-native-access=ALL-UNNAMED -jar host-server/target/virtual-tablet-server-1.0-SNAPSHOT.jar
```

You can also run the Gradle wrapper in `host-server/` with `gradlew.bat jar` on Windows or `sh gradlew jar` on Linux. That JAR lands in `host-server/build/libs/`.

Open `android-client/` in Android Studio with Android SDK Platform 34 installed, or run its Gradle wrapper from that directory with `gradlew.bat assembleDebug` on Windows or `sh gradlew assembleDebug` on Linux. The debug APK is written to `android-client/app/build/outputs/apk/debug/app-debug.apk`. For an in-place update, Android requires the existing and new APKs to use the same signing key.

## License

InkRelay is licensed under the [GNU General Public License v3.0 only](LICENSE). Bundled dependencies and runtimes retain their own license notices.
