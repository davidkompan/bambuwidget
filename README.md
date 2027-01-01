# Bambu Widget

Live status of your **Bambu Lab 3D printers** on your **Android** home screen and on your **Garmin watch**. The app signs in
to one or more Bambu Lab accounts and reads every printer bound to them through **Bambu Cloud**, so the printers do not
have to be on the same network as your phone. Read only, no ads, no servers of our own.

**Download for Android:** [releases](https://github.com/davidkompan/bambuwidget/releases), file `BambuWidget-android.apk` (no GitHub account needed).

![Android widget](docs/images/android-widget.png)

## Print Rings, the Garmin watch face

![Five styles of the watch face](docs/images/garmin-styles.png)

Time, date, steps, battery and the progress of up to 8 printers, in five styles.
The printers, their short names, their order and the style are chosen in the Android app, with a live preview. Names can have any length;
a name that does not fit moves letter by letter, like an LED sign.

Works on Garmin watches with Connect IQ 5 or newer, 72 models:

* **Forerunner** 70, 165, 170, 255, 265, 570, 955, 965, 970
* **fēnix** 7, 8, 9 and E in all sizes, **epix** (Gen 2) and Pro, **Enduro** 3 and 4, **MARQ** (Gen 2, Gen 3)
* **Venu** 2, 3, 4, X1 and Sq 2, **vívoactive** 5 and 6, **Instinct** 3 AMOLED
* **Approach** S50, S70, S72, **Descent** G2 and Mk3, **D2** Air X10, Mach 1 and Mach 2

Older watches (fēnix 6, Forerunner 245 and 945, Venu 1, Instinct 2 and similar) lack the graphics functions it needs.

1. Install the Android app and sign in (see below).
2. In the section **Garmin watch** turn on *Send printers to the watch*, tick the printers and pick a style.
3. Turn off battery optimization for Bambu Widget, otherwise Android may stop the connection to the watch.
4. Install the watch face and choose it on the watch. **It is being tested and is not in the
   Connect IQ store yet**; the link will be added here.

The phone must be near and Garmin Connect must be running. The watch reads the printers about every 5 minutes, the app itself
updates in the interval you choose. It works with Android only, not with an iPhone.

The watch face is a separate app and is not part of this repository or its license.

## Android app

* Home screen widget, resizable, one block per printer with a colour coded progress bar
  (blue printing, amber paused, green finished, red **Error**, grey idle / offline).
* **Error** only when a fault stopped or paused the print (failed job, filament run out, nozzle clog, …);
  warnings that do not interrupt the print are ignored.
* Optional permanent status bar notification: all printers in one row when collapsed, one block per printer when expanded.
* Update interval from *only when tapped* to every 2, 5, 15, 30 or 60 minutes, with an explanation of the battery
  impact of each option and a shortcut to the battery optimization setting.
* Appearance: System, Dark or Light. Read only, no controls.
* **Printers in the widget**: tick the printers to show in the widget and the notification, change their order with the arrows.
* **Several accounts**: *Add account* in the Accounts section; printers of all accounts are shown together. If one
  account's sign-in expires, its last known state stays visible until you sign in again.

![Android settings: printers and accounts](docs/images/android-settings.png)

![Android notification, collapsed and expanded](docs/images/android-notification.png)

> The images are design renders made with demo data; layouts on real phones differ slightly by manufacturer.

### Install (Android 6.0 and newer)
1. Download `BambuWidget-android.apk` on the phone and open it; allow installing apps from that source when asked.
2. Open **Bambu Widget**, sign in, choose the update interval.
3. Long-press the home screen › Widgets › **Bambu Widget**. Tap the widget to update it now.

If Android refuses to install a new version over the old one ("App not installed" or "package conflicts"), the new APK
is signed with a different key: uninstall Bambu Widget first, then install the new APK and sign in again.

## Signing in

Sign in with your Bambu Lab email and password. To watch printers of more accounts, add them in the settings
(*Add account*); every account signs in the same way. If Bambu asks for it, enter the code sent by email or the code from
your authenticator app. Choose *China* only for accounts on bambulab.cn.

### Sign in with a token

For accounts that use Google or Apple, or if you do not want to type your password in the app. You need a computer for about
two minutes; the same guide is in the app under *Sign in with a token instead*.

1. Open [bambulab.com](https://bambulab.com) or [makerworld.com](https://makerworld.com) (the same account) in Chrome, Edge or
   Firefox, sign in as usual and stay on that page.
2. Press **F12** (Fn + F12 on some laptops, Cmd + Option + I on a Mac).
3. Chrome and Edge: open the **Application** tab (it can be behind the **»** arrow). Firefox: open the **Storage** tab.
   On the left open **Cookies** and click the address of the page.
4. Find the row named exactly **token** and copy its whole value, one long text without spaces.
5. Send it to your phone in a way only you can read, paste it in the app and tap *Use token*.

| Problem | Solution |
|---|---|
| There is no row named token | You are not signed in on that page. Sign in and press F5. |
| The token is refused | It was copied only partly, or you signed out in the browser since then. Copy it again. |
| It stopped working | A token lasts about 3 months. Repeat the steps. |

Keep the token private: anyone who has it can use your Bambu account until it expires.

**Privacy.** The password is only sent to Bambu Lab during sign-in and is never stored. The app keeps only the access token in
its private storage. Nothing is sent anywhere except Bambu Lab's own servers; the watch reads the printer names and states
directly from the phone.

## Limitations

* **No camera and no controls.** The app only reads.
* **Android updates.** Bambu Cloud has no push service for third-party apps, so the Android app polls. Android allows
  battery friendly background work at most every 15 minutes; shorter intervals use alarms that wake the phone and are
  stretched to about 10 minutes while the phone sleeps.
* Unofficial: uses the same cloud API as Bambu Studio and OrcaSlicer, which Bambu Lab may change at any time.

## Repository layout

| Folder | Contents |
|---|---|
| `android/` | Android app (Java, no Gradle), [build notes](android/README.md) |
| `windows/` | Older desktop widget, on hold, [details](windows/README.md) |
| `docs/` | Images and release notes |

## Credits

Sign-in flow based on [bambu-taskbar](https://github.com/Dawn-Of-Justice/bambu-taskbar), error texts and wiki links
from [ha-bambulab](https://github.com/greghesp/ha-bambulab); details in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
Not affiliated with or endorsed by Bambu Lab.

## License

[MIT](LICENSE). Third-party components keep their own licenses, see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
