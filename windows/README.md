# Bambu Widget for Windows

> **On hold.** The Windows version works, but it is not developed at the moment; the last one is part of
> [release 1.1.0](https://github.com/davidkompan/bambuwidget/releases/tag/v1.1.0) (`BambuWidget-windows.zip`).
> A simpler version with one window like the Android app may follow later.

Printers of two accounts in one widget, and the Settings screen (⚙) where you choose which printers to show, their
order and the signed-in accounts. Screenshots of the app running with demo data.

| Widget | Settings |
|---|---|
| <img src="../docs/images/windows-widget.png" alt="Windows widget with printers of two accounts" width="380"> | <img src="../docs/images/windows-settings.png" alt="Windows settings: printers and accounts" width="380"> |
| **Sign in** | **Add account** |
| <img src="../docs/images/windows-login.png" alt="Windows sign-in" width="380"> | <img src="../docs/images/windows-add-account.png" alt="Windows: add another account" width="380"> |

## Features

* One card per printer: state, job name, colour coded progress bar, time left, finish time, layer, nozzle and bed temperatures.
* Print errors and HMS messages with their code, description and a link to the Bambu wiki.
* Windows notifications when a print fails, pauses, finishes or reports a new error.
* Pause, Resume, Stop (confirmed with a second click) and Error resolved buttons. See *Limitations*.
* Tray icon coloured by the worst state of all printers; always on top and start with Windows options.
* **Settings** (⚙ in the title bar or *Settings…* in the tray menu): tick the printers to show and move them up or down.
* **Several accounts**: *Add account* signs in to another Bambu Lab account; printers of all accounts are shown together,
  with the account name next to the model. Each account can be removed on its own.

## Install

1. Download `BambuWidget-windows.zip` from [release 1.1.0](https://github.com/davidkompan/bambuwidget/releases/tag/v1.1.0) and extract it.
2. Run `install.bat`. It installs Node.js through winget if needed, copies the app to `%LOCALAPPDATA%\BambuWidget`,
   downloads Electron (about 100 MB) and creates *Bambu Widget* shortcuts on the desktop and in the Start menu.
3. Start the widget from the shortcut and sign in. Running `install.bat` again updates an existing installation;
   version 1.0 sign-ins and settings are kept.

## Limitations

* **Control on new firmware.** Bambu Lab's *Authorization Control* firmware (2025) accepts control commands only when
  they are signed by Bambu Lab software. Such printers reject Pause, Resume, Stop and Error resolved from this app;
  the Windows widget then switches that printer to read-only and points to Bambu Handy / Bambu Studio.
  Reading the status keeps working. [Bambu Lab announcement](https://blog.bambulab.com/firmware-update-introducing-new-authorization-control-system-2/)

## Development

Electron app. `install.bat` copies this folder to `%LOCALAPPDATA%\BambuWidget`, installs the dependencies and creates
shortcuts that start the widget through `launch.vbs` (detached from any console window).

Development: `npm install` then `npx electron .`

| File | Purpose |
|---|---|
| `main.js` | Window, tray, notifications, settings, accounts (one hub per account, printers merged in the chosen order) |
| `src/cloud.js` | Bambu Lab account sign-in and printer list |
| `src/hub.js` | One MQTT connection to Bambu Cloud per account, carrying all its printers; commands |
| `src/state.js` | Turns printer reports into what the widget shows |
| `renderer/` | Widget UI |
| `assets/errors.json.gz` | HMS / print error texts and wiki links (from ha-bambulab, MIT) |
