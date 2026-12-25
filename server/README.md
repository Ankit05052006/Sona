# Sona licence server

This is step 2 of the plan. The real model key lives here, not in the APK.
Each phone sends its licence id. The server checks the id, limits the rate and counts each call.

Phase 3 tool calls pass through: the app sends its `tools` list, the server forwards it
to the model, and a `tool_calls` reply comes back to the app. The app checks every tool
call before anything runs. There is no payment tool.

Python 3 only. No packages to install.

## Run it on your computer

```bash
cd D:/Photo/sona/server
set ARK_API_KEY=your-byteplus-key
python sona_server.py
```

Check it:

```bash
curl http://127.0.0.1:8080/health
```

## Daily cap

Each device gets a fixed number of answers per day. The default is 300.
Change it with the `DAILY_CAP` variable. `0` means no limit.

It is safe when many requests arrive at the same time: a lock protects the count, and the slot is taken before the model call. A failed call gives the slot back.

The count comes from `usage.log`, so a restart does not reset the day.

Check it with `python test_cap.py`. The licence rules have their own check: `python test_licence.py`.
When a phone reaches the cap, the app shows: "Daily limit reached. Try again tomorrow."

```bash
set DAILY_CAP=200
python sona_server.py
```

## Rate limit

Each licence gets a fixed number of requests per minute. The default is 30.
Change it with the `RATE_LIMIT` variable. `0` means no limit.
A device over the limit gets HTTP 429 and the app says to wait a minute.
Check it with `python test_proxy.py`.

```bash
set RATE_LIMIT=20
python sona_server.py
```

## Add a licence

The id of a phone is a random number made by the app on the first start.
It is not the Android device id, so a new signing key does not change it.
The user finds the id in the share report ("licence id").

A real uninstall or "clear data" makes a new id. The phone must then send the report again.

## Manage licences with the tool

`admin.py` changes `licenses.txt` and reads `usage.log` next to it.

```bash
cd D:/Photo/sona/server
python admin.py add <licence-id>
python admin.py remove <licence-id>
python admin.py move <old-id> <new-id>
python admin.py today
```

- `add` puts one new licence id in the file. Comment lines stay.
- `remove` takes one licence id out.
- `move` swaps an old id for a new id, for example when a customer has a new phone
  or installed the app again.
- `today` shows how many answers each licence used today (UTC). It also shows ids
  that used answers but are not in the file.

If the server keeps its files in another place, set the same `LICENSES_FILE` and
`USAGE_FILE` variables for the tool. The server reads the file on each request,
so no restart is needed after a change. Check the tool with `python test_admin.py`.

You can also edit `licenses.txt` by hand: one licence id per line.
For testing, one line `*` allows every device. Do not use `*` in production.

The self-test screen has a Share report button. The report shows the licence id,
so a customer can send you the id.

## Old licence lines

In older versions the app sent the Android device id. Those lines in `licenses.txt` still work,
because the app sends its old device id too. Nothing must change for a phone that already paid.

When a phone gets in by its old id, the server prints a line like this:

```
Licensed by the old id 60557296599565db. Add this line to licenses.txt: c3aeb62e-2557-44c8-b12b-f5e66ea53a6d
```

To move a phone to the new id:

1. Ask the customer for the report: **Settings → Self-test → Share report**.
2. Find the `licence id` line in the report.
3. Replace that phone's old line in `licenses.txt` with the new id.
4. Keep one line per phone. A clean file is easier to check.

If a phone is refused, the app shows a red notice with the licence id and a Copy button.

## Refuse old app versions

The app sends its version code with each request. To refuse older builds, set `MIN_VERSION`
to the lowest version code that may still use the server:

```bash
set MIN_VERSION=2
python sona_server.py
```

An older app, or an app that sends no version, gets error 426 with the text
`Please update Sona.` The app shows that sentence to the user. No licence slot is used.
The default is `0`: every version is allowed.

The current version code is in `app/build.gradle.kts` (`versionCode`). Raise it for each new build.
Check the rule with `python test_version.py`.

## Point the app at the server

In Sona: **Settings → Licence server**, type the address, for example:

```
http://192.168.1.5:8080
```

For a phone on the same WiFi, use your computer's local address.
The Android emulator uses `http://10.0.2.2:8080`.

When the field is empty, the app uses the key in Settings instead.

## Put it on the internet

1. Rent a small server (1 CPU, 1 GB is enough).
2. Copy this folder to it.
3. Set `ARK_API_KEY` as a service variable.
4. Put it behind HTTPS. Android can block plain `http` on real phones, so HTTPS is needed.
5. Set the app's Licence server field to `https://your-domain`.

## Files

- `licenses.txt` – allowed licence ids
- `usage.log` – one line per request: time, device, ok or fail, note
