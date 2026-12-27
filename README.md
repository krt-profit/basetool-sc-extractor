# Basetool SC Extractor

A **Kotlin desktop app** (Compose for Desktop) that reads Star Citizen data
**locally** and exports it as JSON for the Basetool. Reading stays entirely local
and **nothing is uploaded automatically** — the only thing ever sent is the
optional **"Send to Basetool"** button that you press yourself: it transmits the
generated export JSON over an encrypted connection to your own Basetool account
(screenshots never leave your machine).
Two workflows under one roof (top tabs: Start · Blueprints · Refinery, language via
the DE/EN switch in the title bar):

- **Blueprints** — reads the `Game.log` files to extract **which blueprints a
  player has received** (inspired by the "SCMDB Log Watcher", deliberately focused
  on blueprints — mission data is not evaluated).
- **Refinery** — reads **refinery work-order data from SETUP screenshots** using
  built-in local OCR and produces a `RefineryExtract` JSON that
  pre-fills the Basetool's form when you create a refinery work order (epic
  krt-profit/basetool#439).

<table>
<tr>
<td width="120" align="center">
<img width="88" alt="Made by the Community" src="docs/img/MadeByTheCommunity_White.png#gh-light-mode-only"><img width="88" alt="Made by the Community" src="docs/img/MadeByTheCommunity_Black.png#gh-dark-mode-only">
</td>
<td>
<b>Unofficial Star Citizen fan tool</b> — not affiliated with the Cloud Imperium group of companies.<br>
Star Citizen®, Roberts Space Industries® and Cloud Imperium® are registered trademarks of Cloud Imperium Rights LLC
</td>
</tr>
</table>

The app ships with an **installer** (MSI) and can be **uninstalled** like any
normal Windows program (entries in "Apps & features", Start menu, desktop
shortcut).

> **The Basetool's exchange API may only be used by client software approved by
> [@greluc](https://github.com/greluc).** The extractor is its first-party client:
> it sends through `https://ingest.profit-base.online/exchange/v1`, where the
> gateway checks the token's client id (`azp`) against the client registry, the
> capability of each route against the token's scopes and the registry, a DPoP
> proof on every call, and this release's version from the `User-Agent` against
> the client's minimum (`REQ-XCH-*` in `docs/specs/external-exchange.md` of the
> Basetool repo). Anything else is refused — `403 CLIENT_NOT_ALLOWED`,
> `SCOPE_MISSING` or `CLIENT_VERSION_UNSUPPORTED`. This does not change who may
> *use the Basetool* — every member can upload blueprints and refinery work
> orders, just with the approved extractor. So use an official build from the
> [releases page](https://github.com/krt-profit/basetool-sc-extractor/releases).
> `DeviceGrantClient.CLIENT_ID` (`basetool-sc-extractor`) is a contractual
> constant — changing it means a new registry entry first.

---

## For end users

### Installing

1. Download `Basetool.SC.Extractor-<version>.msi` from the
   [releases page](https://github.com/krt-profit/basetool-sc-extractor/releases) and
   double-click it.
2. Follow the installation wizard (you can pick an installation folder). **No
   administrator rights** are required — the installation is per user.
3. Afterwards you get a Start-menu entry under **Basetool** and a desktop
   shortcut.

> A separate Java/JRE is **not** required — the runtime is bundled with the
> installer.

> **Sending to the Basetool needs version 2.9.1 or newer.** On 2026-09-14 the
> Basetool's sign-in moved from its own host onto `profit-base.online/auth`, and
> the address is built into the app. Older builds can still read and save JSON, but
> every send fails with `token refresh failed: (unrecognized_name)`. After the
> update you confirm the sign-in in the browser once more.

> **The move to the exchange API needs one more sign-in.** From **2.10.0**, which
> sends through `/exchange/v1`, the extractor asks for new permissions
> (`exchange.connect`, the two draft capabilities and `offline_access`), which a
> stored sign-in cannot grow into. The first send after that update therefore opens
> the browser once and asks for a **name for this installation** — it is how this PC
> appears in the Basetool under „Verbundene Anwendungen", where you can also
> disconnect it. The old endpoints (`/v1/blueprint-preview`, `/v1/refinery-extract`)
> are switched off when that release goes live; an older build then shows
> „Diese Schnittstelle wurde abgeschaltet. Bitte aktualisiere den SC Extractor auf
> die neueste Version."

### Does Windows Defender warn you?

The MSI is **not signed** — a code-signing certificate costs money every year. To
Microsoft Defender, every new version is therefore an unknown file with no
reputation, and it occasionally reports a **false positive**, usually as
`Trojan:Script/Wacatac.H!ml`. The `!ml` stands for "machine-learning heuristic" —
a guess, not a concrete finding. The fact that the MSI carries a PowerShell
snippet for installing updates (start `msiexec`, clean up afterwards) looks like
an installer trojan to such a classifier, even though it is exactly the documented
update behaviour.

As a counter-check, CI **uploads every release to VirusTotal** automatically
(~70 antivirus engines; a few skip installers this large, which is why the count
in the notes is lower). The release notes carry the link to the report and the
SHA-256 of the MSI — so you can verify that the file you downloaded is exactly the
one the build produced:

```powershell
Get-FileHash <your-file>.msi
```

### Where does the MSI come from?

Every release carries a signed
[build provenance attestation](https://github.com/krt-profit/basetool-sc-extractor/attestations)
(SLSA, via Sigstore). It records which commit, which workflow and which run produced
exactly this file, and it is signed with a short-lived certificate that only GitHub's
build machine can obtain — nobody can create one for an MSI built somewhere else. With
the [GitHub CLI](https://cli.github.com/) installed you can check your download against
it:

```powershell
gh attestation verify <your-file>.msi --repo krt-profit/basetool-sc-extractor
```

That is the strongest statement available without a code-signing certificate: it does
not stop Defender's heuristic, but it does prove the file is the one this repository's
release build produced.

### Updates

On start the app quietly checks
[GitHub releases](https://github.com/krt-profit/basetool-sc-extractor/releases). If
a newer version exists, a banner appears on the start screen offering
**Download & install**:

1. The MSI installer is downloaded into a fresh temporary folder (never into the
   installation folder) and verified by size + SHA-256 checksum.
2. The installer starts and the app exits so the update can replace the program
   folder; afterwards the app starts again by itself. Right before Windows Installer
   opens the file — and again before a retry as administrator — its SHA-256 is checked
   once more, so only the exact file the release published is ever installed.
3. **After the installation the update file is deleted again automatically** —
   even an aborted setup leaves nothing behind.

If the app is installed on a non-system drive (`D:`, `E:`, …), Windows Installer
may fail to set file permissions there (error 1926); the update then offers to
**retry as administrator**, which succeeds.

**Later** hides the offer for this session. The app fetches public release metadata
and the MSI's build attestation from GitHub without sending usage data. Before
offering an update it checks the repository download URL and requires a SHA-256
digest covered by a signed SLSA build provenance statement. Sigstore Java checks
the proof against the bundled public trust root and the GitHub Actions identity
of this repository's `.github/workflows/ci.yml` at that exact release tag.
An unavailable or invalid proof means no update offer. You can still start
the app offline. The downloaded file is checked against that digest again
before installation.

### Using it — Blueprints

1. Start the app and open **Blueprints** on the start screen.
2. Pick the **Star Citizen channel folder** — e.g.
   `C:\Program Files\Roberts Space Industries\StarCitizen\LIVE`. Read are the
   `Game.log` in that folder **and** every log in the `logbackups` subfolder
   (`Game Build(...).log`). Pre-filled is the folder of the last successful run,
   otherwise the default LIVE path if it exists on your machine. If you pick an
   **archive folder** — a folder holding loose `*.log` files, without `Game.log`
   and without `logbackups` — those are read instead. That is meant for logs you
   put aside; Star Citizen itself eventually cleans up its `logbackups`.
3. Optionally adjust the **output JSON (target)** — the path pre-filled when you
   later choose to save the result as a file (default: `Documents\blueprints.json`).
4. Click **Extract blueprints**.

After the run the app shows a summary (the game account, blueprints by category,
the most recently received blueprints). **Nothing is written automatically** — from
the summary you either **Send to Basetool** or **Export as JSON**, which opens the
save dialog at the output path from step 3. One send carries at most 2000
blueprints (the web import takes no more per file); above that the app says so and
sends nothing — use *Sync blueprints* instead, which has no such cap. When the Basetool refuses a send, the message says what
to do and ends with a **reference** — quote it when you report the problem. After
a failure the app waits a few seconds (longer after each further failure, and as
long as the Basetool asks) before it sends again.

**Only your own account is exported.** Each log file names the account that played
it. When the logs come from several accounts — a second account played on the same
PC — the summary lists them all and preselects the one with the most log files;
click another to switch. Only the selected account's blueprints are shown, saved
and sent; the others never leave your PC.

**Sync blueprints (opt-in).** Next to *Send to Basetool* — which stages a preview you
review in the browser — the summary offers **Sync blueprints**: it writes the
selected account's blueprints straight into „Meine Blueprints". The first time it
explains what it does and asks you to switch it on; you then sign in once more,
because the sync needs two more permissions (`exchange.blueprints.read` /
`.write`). The sync:

- **reads your blueprints first**, then adds only products you do not own yet — it
  **never removes** anything (the log proves a blueprint was received, not that it
  is gone);
- matches names with the Basetool's own import matching; names it cannot place
  (unknown, or fitting several products) are listed for the web import instead;
- does **not** add back what you removed in the Basetool or in another program —
  those are listed, and *Add anyway* adds them only when you press it;
- before the first sync of an account in a session, asks the Basetool whether that
  game account belongs to you (`account-check`). The handle goes to that check only
  and is never stored. On a mismatch it stops and asks; without an RSI handle in
  your Basetool profile it cannot check, so it asks you to confirm the account is
  yours before anything is read or written. Your answer holds until the app closes.

Every sync can be undone in the Basetool under „Verbundene Anwendungen".

### Using it — Refinery (screenshot extraction)

The refinery workflow reads the **SETUP view** of a refinery work order
(REFINEMENT CENTER) from screenshots — materials, quality, amount, yield, refine
toggles, location, method, cost and duration — and exports a
`RefineryExtract.json` that pre-fills the creation form in the Basetool under
*Fleet & Logistics → Refinery → New Order → "Import from screenshot extract
(JSON)"* (labels as in the Basetool's English UI). In addition, each screenshot's
**capture time** is exported (from the timestamp in the file name, e.g.
`Screenshot 2026-06-01 213823.png` or `ScreenShot-2026-06-06_15-50-53-C28.jpg`,
otherwise from the file's modification date) — the Basetool takes the capture time
of the last screenshot as the work order's **start time**.

**Local OCR is ready to use.** The app bundles the PP-OCRv6 Small neural text
detector and recognizer. They run locally on the CPU without Ollama, an external
model download or a dedicated GPU. Both optional vision models start disabled.
With both boxes clear, refinery extraction skips Ollama and its model registry.

**Optional checks for uncertain captures.** Select Qwen3-VL, Qwen3.5 or both
in preflight. Install [Ollama](https://ollama.com) locally and start it
(`ollama serve`, default port 11434). The app offers to download missing
models on request. For selected installed models it checks public manifests
at `registry.ollama.ai` using the model name. You can deselect both readers
and continue with OCR if Ollama is unavailable.

Only ambiguous or unreadable panels go to Ollama. The endpoint must be a local
HTTP or HTTPS origin on `localhost`, `127.0.0.1` or `[::1]`, optionally with a
port. LAN addresses, public hosts, credentials and redirects are not supported.
Keep the default loopback address for local inference. With both readers
selected, `qwen3.5:9b` checks only cases left open by Qwen3-VL. You can
also select it on its own. It needs a separate download of about 6.6 GB.

**Qwen3-VL hardware tiers** (estimated time for a model call):

| Tier | GPU VRAM | Model | Time per image (measured) |
|---|---|---|---|
| Recommended | ≥ 12 GB | `qwen3-vl:8b-instruct` | ≈ 4–5 s |
| Minimum | ≥ 8 GB | `qwen3-vl:4b-instruct` | ≈ 4 s |
| Below that | — | `qwen3-vl:4b-instruct`, CPU mode | ≈ 30 s (works, slow) |

**Important for good results:**

- **For optional GPU checks, close Star Citizen first.** The AI model and the game share GPU and VRAM —
  with SC running you risk stutter up to a crash, and very slow extraction. The
  preflight detects a running `StarCitizen.exe` and warns (you can continue, but
  have to confirm deliberately).
- **Press "GET QUOTE" in the game first, then take the screenshot.** Before the
  quote the panel shows no yield, cost and duration (`--`) — such captures are
  detected and marked as incomplete.
- **1 folder = 1 work order.** Put all screenshots of the same work order
  (including scrolled partial views of the material list) into one folder; the app
  stitches the rows together automatically. Resolutions from 1080p to 8K
  (including ultrawide) are supported; alternatively you can use an already
  **manually cropped** panel image (it is detected as "pre-cropped").
- Leave at least one full material row visible in consecutive screenshots. If the
  scrollbar shows a gap, capture the missing part and extract the folder again.
  A hidden or faint scrollbar can prevent the app from detecting a gap.
- **Pasting images without a folder:** in the *Load images* step you can paste
  screenshots straight from the clipboard with **Ctrl+V** (e.g. from the Windows
  Snipping Tool) or **drag & drop** them into the window. If a screenshot folder
  is selected they are saved there; without one they go into a temporary folder
  that is deleted automatically when the app exits.
- **Deselecting individual images:** every tile has a checkbox (clicking the
  thumbnail toggles it too) — only ticked images go into the extraction.
  Deselected images stay visible in the grid but are greyed out and skipped.
- **The folder is watched continuously:** while the *Load images* step is open the
  app checks the selected folder for changes once per second — screenshots added
  later appear in the grid automatically, ones deleted from the folder disappear.
  Ticks you set or cleared are preserved, and images removed via ✕ are not added
  back.
- If several work-order panels sit side by side, the **leftmost** one (= the
  newest work order) is read.

The extraction processes **one image at a time** (throttling), shows the stages
*Locate → Normalize → Read* per image and *Verify* for optional checks.
Review each value
together with its derived confidence, then either **Send to Basetool** (afterwards
**Open in basetool** takes you to the pre-filled form) or **Export as JSON** and
import the file as described
above. Either way the work order is only stored once you confirm it in the
Basetool.

The reader retries missed cells at the positions established by the table
headers and checks ambiguous digits with alternate crops. An optional reader
can fill missing values when the material and other visible numbers match.
It can also recover an unreadable panel for review. Uncertain readings are
flagged even when a model supplies a value. Review the highlighted rows and
check that every material is present.
Check these rows against the screenshots before sending. The reader also fixes
spacing and repeated letters when only one known ore name fits the visible text.

### Uninstalling

Like any Windows program:
**Settings → Apps → Installed apps → "Basetool SC Extractor" → Uninstall** (or the
classic route via *Control Panel → Programs and Features*).

**Residue-free removal — verified.** An install→uninstall test cycle confirms that
uninstalling removes **everything**:

| Artefact | after uninstall |
|---|---|
| Program folder `%LOCALAPPDATA%\Basetool SC Extractor\` (bundled JRE, ~225 files, ~194 MB) | removed |
| Start-menu group "Basetool" including the shortcut | removed |
| Desktop shortcut | removed |
| "Apps & features" / registry entry | removed |

This works **completely** because the app deliberately writes **nothing** into its
own installation folder (no `config.json`, no `logs/` — unlike the Python original
that inspired it). Such files created at runtime are the usual reason an empty
program folder is left behind otherwise.

> Your **exported JSON files** live wherever you chose (default:
> `Documents\blueprints.json`) and are **deliberately not** deleted on uninstall —
> that is your data, not a program leftover.

**What the app does remember.** Two user-specific things live **outside** the
program folder — so the program folder itself stays completely removable:

- a **`config.json`** under `%APPDATA%\Basetool SC Extractor\`, written after the
  first successful blueprint run or the first send (no secret: the channel folder
  of the last successful blueprint run, your consent to send, the name you gave
  this installation, and the Basetool's ingest URL). Roaming data, not a program
  leftover. If settings cannot be saved, the app shows a warning. A damaged
  file is preserved as `config.json.bak` (numbered if needed) before defaults
  take effect. Send and sync accept only the standard gateway or a loopback
  development origin, displayed in the window. Device login discovers the
  endpoints at the pinned issuer, checks their origin and keeps the Keycloak
  routes as a fallback if discovery is unavailable.
- once you use **"Send to Basetool"**, a **refresh token** in the **Windows
  Credential Manager** (DPAPI-protected, per user) — so you do not have to confirm
  again on the next send. The token is bound (DPoP, RFC 9449) to a **private key**
  (EC P-256) that Windows keeps in its own key storage — in the **TPM** when the PC
  has one — and **will not hand out**: the app signs with it but can never read it.
  The Credential Manager entry holds only the token, the key's name and the
  permissions it was granted for, so a **copy of that entry is worthless** on any
  other computer. The key is also what makes this PC *one installation* in the
  Basetool, so it must survive a restart: on a Windows without usable key storage
  the app does **not** send at all (save the JSON and import it in the Basetool
  instead). Neither the entry nor the key is removed on **uninstall**; delete both
  via **Start → "Disconnect from Basetool"** (which revokes the token server-side
  first), or disconnect the installation in the Basetool under „Verbundene
  Anwendungen".

  > Versions up to 2.9.1 stored that key **inside** the Credential Manager entry,
  > which made a copy of the entry as good as the original. The first send after
  > updating therefore asks you to **sign in once more** in the browser; the old
  > sign-in is revoked and deleted.

---

## The JSON output

The blueprint file — and the blueprint draft that **Send to Basetool** stages — is
the Basetool exchange API's **v1 envelope** (`basetool.blueprints` 1.0,
[`blueprint-draft.schema.json`](https://ingest.profit-base.online/exchange/v1/schemas/blueprint-draft.schema.json)):

```jsonc
{
  "format": "basetool.blueprints",
  "formatVersion": "1.0",
  "generator": { "name": "basetool-sc-extractor", "version": "2.10.0" },
  "generatedAt": "2026-09-27T12:00:00Z",        // UTC, when the file was written
  "items": [
    {
      "ref": { "name": "Yubarev \"Mirage\" Pistol" }, // exact item name (quotes included)
      "acquiredAt": "2026-03-26T16:49:31.050Z",       // first receipt any log records (UTC)
      "provenance": { "source": "log", "observedAt": "2026-03-26T16:49:31.050Z" }
    },
    {
      "ref": { "locKey": "Nozzle_FuelGiver_Name", "name": "Tankdüse Secure" }
      // locKey only when the game wrote a raw @key instead of a name
    }
    // … one entry per product, sorted chronologically …
  ]
}
```

**What is not in it, on purpose:** no player handle, no account, no channel folder
(an absolute path can contain your Windows user name) and no log file name. Only
the selected account's blueprints go in, each product once. The Basetool's web
import still reads files of the older format (`{"blueprints": [...]}`) written by
earlier versions.

The refinery file is the unchanged `RefineryExtract` (see below); as a draft it is
sent without the fields a read left empty.

In the app's summary each blueprint also shows a **category**, derived
heuristically from the name — the log itself names no category:
`MiningTool` · `Ammo` (magazines/batteries) · `Armor` (Helmet/Core/Arms/Legs/…) ·
`Weapon` (Pistol/Rifle/Shotgun/…) · `Other`. It stays in the app.

---

## How the extraction works

When you receive a blueprint, Star Citizen writes a notification line:

```
<2026-03-26T16:49:31.050Z> [Notice] <SHUDEvent_OnNotification> Added notification
  "Received Blueprint: Yubarev "Mirage" Pistol: " [19] to queue. New queue size: 2,
  MissionId: [00000000-0000-0000-0000-000000000000], ObjectiveId: [] [...]
```

The parser ([`BlueprintParser.kt`](src/main/kotlin/com/basetool/bpextractor/BlueprintParser.kt))
handles the real-world quirks of these lines:

- **Anchored on `Added notification`** — every blueprint message appears several
  times in the log (the original notification, a queue echo line and several
  `UpdateNotificationItem` follow-ups with `Next`/`StartFade`/`Remove`). Only the
  `Added notification` line is counted, so each blueprint is counted **exactly
  once** (otherwise ~6×).
- **Game language — read from your installation.** The label in front of the name
  (`Received Blueprint`) comes from the game's localisation tables and is
  translated if you use a language patch; the line around it stays English.
  Instead of guessing translations, the app reads the key
  `crafting_hud_notification_received_blueprint` straight out of the
  `data\Localization\*\global.ini` of the folder you picked — that is, exactly the
  text your game is going to write. If the wording changes, that takes effect on
  the next run without a new release. **All** installed languages are read, not
  just the active one: a scan reaches months back. Without a readable `global.ini`
  (an unmodified English game, or an archive folder) the built-in texts for
  English, German and Swiss German apply.
- **Names with quotes** (`Yubarev "Mirage" Pistol`), **parentheses**
  (`Yubarev Pistol Battery (10 cap)`), **slashes** (`Sth/2/C Cirrus`) and
  **hyphens** (`ADP-mk4 Core Woodland`) are captured correctly. The name ends
  reliably at the `: " [<id>]` separator.
- **The player name** comes from the login lines of the same file
  (`User Login Success - Handle[…]`, the character-status line with `geid` and
  `accountId`, or a `nickname="…"` handshake line; first match wins, and only the
  handle is kept) — the `MissionId` on the blueprint line is always `0000…` and
  therefore useless. The same lines decide which **account** a file belongs to;
  the export holds only the account you selected (by default the one with the
  most log files).
- **The build number** comes from the file name (`Game Build(11518367) …`). The
  live `Game.log` has none, so for that one file it is read from the
  `BackupNameAttachment="… Build(<n>) …"` header on line 1 — read once, on the
  first line only. The file name always wins where it carries one.

Large logs (sometimes > 30 MB) are **streamed line by line**, never loaded into
memory as a whole.

---

## Building it yourself (for developers)

**Prerequisite:** JDK 27 (e.g. Eclipse Temurin). Gradle comes via the bundled wrapper.

```powershell
# run the tests
.\gradlew.bat test

# start the app
.\gradlew.bat run

# build the Windows installer (MSI) — ALWAYS via this script (see the WiX note below)
.\package-msi.ps1
```

Gradle verifies dependency and plugin checksums in strict mode with
[`gradle/verification-metadata.xml`](gradle/verification-metadata.xml).
For every dependency change, including Dependabot PRs, use a fresh
`GRADLE_USER_HOME` and run the following from the repository root on Windows.

```powershell
.\gradlew.bat --write-verification-metadata sha256 build createDistributable
git diff -- gradle/verification-metadata.xml
.\gradlew.bat --dependency-verification strict build createDistributable
```

Check new artifacts and hashes against their publishers before committing the
metadata with the dependency change. Investigate unexpected changes to existing
hashes. Do not regenerate checksums just to clear a mismatch.

To refresh `src/main/resources/sigstore-trusted-root.json`, use
`gh attestation trusted-root` and retain only the Sigstore Public Good JSON
record (Fulcio at `https://fulcio.sigstore.dev`). Review key rotations and run
`ReleaseProvenanceTest` against the public release fixture before shipping it.

The finished MSI then sits at `dist\Basetool SC Extractor-<version>.msi` (the
script copies it there; the Gradle original is under
`build\compose\binaries\main\msi\`).

### A note on WiX (MSI creation)

`packageMsi` uses `jpackage`, which since JDK 24 works with modern WiX (**4+**)
([JDK-8319457](https://bugs.openjdk.org/browse/JDK-8319457)): it invokes the first
`wix.exe` on the `PATH` and needs the extensions `WixToolset.Util.wixext` and
`WixToolset.UI.wixext` in the global extension cache. There are two pitfalls:

- **Mixed WiX versions:** jpackage passes the extensions *unversioned*, and
  `wix.exe` resolves them to the *highest* version in the cache. If extensions of
  a newer major are cached there (e.g. v7 next to a v6 toolset), an older
  `wix.exe` aborts with **error WIX0144 / exit code 144** — long misread as a
  jpackage bug ([JDK-8356592](https://bugs.openjdk.org/browse/JDK-8356592)).
- **OSMF EULA:** WiX **v7+** refuses every command until `wix eula accept wix7`
  has been run once per user account (Open Source Maintenance Fee; only payable
  above roughly US$ 10,000 annual revenue — details:
  <https://docs.firegiant.com/wix/osmf/>).

That is why the MSI must **always** be built via the bundled script:

```powershell
.\package-msi.ps1
```

The build is pinned to **WiX 7**: the script takes the newest installed WiX 7.x
and puts it at the front of the `PATH` for this build process only, preflights the
EULA and the extensions with clear error messages (the EULA is accepted
automatically on CI only) and, on machines without WiX 7, bootstraps a local copy
under `tools\wix` (dotnet tool, version 7.0.1) — installed afresh on every run,
and refused unless its NuGet package matches a pinned SHA-512. The two WiX
extensions it needs are checked against pinned hashes as well. The WiX 3.11 that
the Compose plugin would otherwise download is switched off, and `gradlew
packageMsi` on its own refuses to run without a WiX 4+ on the `PATH`. **Nothing**
on the system is changed; the finished MSI lands in `dist\`.

### Adjusting installer behaviour

In [`build.gradle.kts`](build.gradle.kts) under `windows { … }`:

| Option | Effect |
|---|---|
| `perUserInstall = true` | installation without admin rights, per user in "Apps & features" |
| `dirChooser = true` | a step for choosing the installation folder |
| `menu = true` / `menuGroup` | Start-menu entry |
| `shortcut = true` | desktop shortcut |
| `upgradeUuid` | stable id so new versions replace the old one |
| `iconFile` | custom icon (place it at `src/main/resources/app.ico`) |

> The MSI is ~135 MB and installs to ~194 MB. What gets bundled is a **slim** JDK 27
> runtime — only the modules actually needed: `modules("java.instrument",
> "jdk.unsupported", "java.net.http", "jdk.management")` (HTTP client for Ollama,
> memory probe for the hardware preflight) plus the ones the Compose plugin detects
> automatically (`java.desktop` etc.), determined via `gradlew suggestRuntimeModules`.
> The user still needs no Java of their own. On top of that sit the two **PP-OCRv6 small
> ONNX models** (~31 MB) of the classical-OCR cross-reader. ONNX Runtime itself needs
> **no** extra jlink module. Its native libraries ship in the installation folder and are
> loaded from there, so nothing is unpacked into `%TEMP%` per run. Folders that older
> versions left in `%TEMP%` (`onnxruntime-java…`) are removed automatically on start once
> they are a day old.
> (`jvmArgs += "--enable-native-access=ALL-UNNAMED"` silences the JDK 27 "native
> access" warnings that `System.load()` would otherwise write to stderr — from Skiko's
> renderer **and** from ONNX Runtime.)

---

## Project structure

```
basetool-sc-extractor/
├── build.gradle.kts                  # build + Compose/MSI configuration
├── settings.gradle.kts
├── gradle/libs.versions.toml         # dependency and plugin versions
├── gradle.properties
├── gradlew(.bat)                     # Gradle wrapper (9.9.4)
├── package-msi.ps1                   # MSI build (WiX selection, EULA/extension preflight)
├── src/main/kotlin/com/basetool/bpextractor/
│   ├── Main.kt                       # Compose GUI (tabs/shell), entry point
│   ├── BlueprintScreen.kt             # blueprint state and workflow navigation
│   ├── BlueprintSetup.kt              # folder and export configuration
│   ├── BlueprintSummary.kt            # results, file export and exchange actions
│   ├── BlueprintExtraction.kt         # background extraction and progress
│   ├── BlueprintParser.kt            # blueprint line parsing (core)
│   ├── BlueprintExtractor.kt         # folder scan, aggregation, JSON
│   ├── Legal.kt                      # mandatory Fankit texts (trademark notice, verbatim)
│   ├── ScLocalization.kt             # reads the game's own global.ini (blueprint label)
│   ├── config/AppConfig.kt           # %APPDATA% config.json (ingest URL, consent, installation label, sync opt-in, last folder)
│   ├── model/BlueprintEnvelope.kt    # the exchange v1 envelope the blueprint file and draft are
│   ├── net/ExchangeClient.kt         # /exchange/v1: service document, drafts, installation label; DPoP + nonce, User-Agent, Idempotency-Key
│   ├── net/ExchangeSession.kt        # one action: login, label, service-document checks, one retry after UNAUTHENTICATED
│   ├── net/Backoff.kt                # the binding back-off: 5 s doubling to 5 min, jitter, never below Retry-After
│   ├── net/ExchangeBlueprints.kt     # account check, blueprint pages, catalog/resolve, blueprint changes
│   ├── net/BlueprintSync.kt          # the opt-in direct sync: pull, resolve, add only what is missing
│   ├── net/auth/                     # device grant (RFC 8628), exchange login, DPoP (RFC 9449) with a non-exportable CNG key, DPAPI vault
│   ├── update/UpdateChecker.kt       # GitHub release check, verified download, installer handoff
│   ├── refinery/                     # refinery pipeline (pure, no UI)
│   │   ├── Locate.kt                 #   panel detection + normalisation (CV)
│   │   ├── PanelReader.kt / PanelRead.kt  # VLM read + markdown reformat
│   │   ├── Stitcher.kt / Validation.kt    # row stitching + confidence policy
│   │   ├── CrossModelVerify.kt       #   second VLM as a decorrelated reader
│   │   ├── CellRecheck.kt            #   repeat disputed OCR reads with contrast and border changes
│   │   ├── QuotedRowRepair.kt        #   corroborate a disputed digit with OCR and material rates
│   │   ├── TextDetector/DigitOcr/PanelOcr/OcrCrossCheck/OcrModels.kt
│   │   │                             #   classical-OCR cross-reader (PP-OCRv6 small via ONNX Runtime)
│   │   ├── CaptureTime.kt            #   capturedAt from the file name, else mtime
│   │   ├── RefineryPipeline.kt       #   orchestration + JSON export
│   │   ├── Preflight.kt              #   hardware probes + tier decision
│   │   ├── OllamaClient.kt           #   Ollama HTTP API (tags/ps/chat/pull)
│   │   └── model/RefineryExtract.kt  #   frozen JSON contract (v1)
│   ├── ui/Theme.kt                   # KRT theme (colours, fonts, type, shapes)
│   ├── ui/Surfaces.kt                # HUD boxes, section titles, notices
│   ├── ui/KrtComponents.kt           # CTA/ghost buttons, checkbox …
│   ├── ui/Navigation.kt              # CommandStrip (tabs + inline stepper), DE/EN toggle
│   ├── ui/StepScaffold.kt            # step frame: head · scroll body · footer CTA
│   ├── ui/StartScreen.kt             # launcher (workflow cards)
│   ├── ui/RefineryScreen.kt          # refinery workflow host (5 steps)
│   ├── ui/refinery/                  # the five refinery screens, UI state (image selection),
│   │                                 #   ImageIntake (Ctrl+V / drag & drop capture)
│   ├── ui/FilePicker.kt              # KRT file/folder picker (no native dialogs)
│   ├── ui/UpdateBanner.kt            # the start screen's update offer
│   ├── ui/AccountController.kt / AccountStatusBar.kt  # sign-in state, "disconnect"
│   ├── ui/SendController.kt / SendOverlay.kt          # the "Send to Basetool" flow
│   ├── ui/SyncController.kt / SyncOverlay.kt          # the opt-in "Sync blueprints" flow, account check first
│   ├── ui/i18n/Strings.kt            # DE/EN string catalogue
│   ├── ui/WindowChrome.kt            # undecorated title bar + window buttons
│   └── model/Models.kt               # blueprint JSON data models
├── src/main/resources/               # fonts (Lato), app.ico, prompt v1, OCR models (ocr/)
├── src/main/composeResources/drawable/ # Extractor icon + logo, Made-by-the-Community logo
├── src/test/kotlin/…                 # unit tests
├── src/test/resources/sample.log     # test fixture (edge cases; synthetic)
├── src/test/resources/sample-de.log  # the same for a German-localised client
├── .github/workflows/ci.yml          # test + app image + workflow lint; on a v* tag: MSI, attestation, VT scan, release
├── .github/dependabot.yml            # weekly Gradle, Python and action updates
├── .github/requirements/zizmor.txt   # hash-pinned zizmor for the workflow lint
├── .github/scripts/virustotal-scan.ps1 # release scan + the notes section it renders
├── .github/CODEOWNERS                # review routing (@greluc; CI, packaging, net/, update/)
├── docs/refinery-extractor/          # phase 0 findings + dated measurement addenda (bake-offs, skins)
├── docs/img/                         # README images (Made-by-the-Community logo)
├── spike-phase0/                     # the Phase 0 evaluation harness (Python); inputs stay private
└── game-log/                         # private sample logs (not in the repo)
```

## Design

The GUI follows [DAS KARTELL Design 3.0](https://github.com/krt-profit/design-system).
The Compose Material 3 theme pairs a dark canvas with lighter panels and tiles. Lato Bold
headings use sentence case. Uppercase section titles have a short orange mark below them.
The primary action has an orange fill. Secondary buttons brighten on hover, and a frame
and underline distinguish the selected segment. Status notices have a coloured stripe.

The **Extractor mark** from the Basetool logo family serves as the app icon (`app.ico` for
installer and exe, `composeResources/drawable/basetool_extractor_icon.png` for the window)
and appears on the title bar (`basetool_extractor_logo.svg`). The downward wedge represents
data extraction. The logo and the Lato fonts come from the design system.

The window is **undecorated** (no white OS frame): a custom title bar (`ui/WindowChrome.kt`)
carries the Extractor mark, the title, the DE/EN switch and its own minimise/maximise/close
buttons above a 2 px orange rule, with a resize corner at the bottom right.
## Licence

This program is **free software** under the **GNU General Public License, version
3 or (at your option) any later version** (GPL-3.0-or-later). You find the full
licence text in [`LICENSE`](LICENSE).

```
Copyright (C) 2026 Basetool

This program is free software: you can redistribute it and/or modify it under the
terms of the GNU General Public License. It is distributed in the hope that it
will be useful, but WITHOUT ANY WARRANTY.
```

### Third-party components

| Component | Licence |
|---|---|
| Kotlin, Compose Multiplatform, Material 3, Skiko, kotlinx-serialization/-coroutines | Apache-2.0 |
| Skia (via Skiko) | BSD-3-Clause |
| Bundled Java runtime (OpenJDK 27) | GPLv2 **with Classpath Exception** |
| ONNX Runtime (the classical-OCR cross-reader) | MIT |
| The bundled **PP-OCRv6 small** detection/recognition models and dictionary (PaddleOCR, ONNX export by the PaddlePaddle authors) | Apache-2.0 |
| The **Lato** typeface | SIL Open Font License 1.1 |

The OFL licence text of the typeface sits under
[`src/main/resources/fonts/`](src/main/resources/fonts/) (`Lato-OFL.txt`), the
provenance and licence of the two OCR models under
[`src/main/resources/ocr/`](src/main/resources/ocr/) (`NOTICE.txt`). The
**Classpath Exception** of the bundled JRE permits redistribution together with
this (GPL) program without the JRE itself changing its licence because of it; its
notices are in the installation package under `runtime/legal/`.

### Trademarks

The **KRT / "Das Kartell" logo** and the associated trademarks are the property of
their owners. The GPL covers the **source code** of this program, **not** the
brand and logo assets — those are not licensed for free reuse.

### Star Citizen

This is an **unofficial Star Citizen fan tool** and is not affiliated with the
Cloud Imperium group of companies. It uses the **"Made by the Community" logo** and
the trademark notice in accordance with the official **Star Citizen Fankit**
(Fankit Agreement, Fan Style Guide and RSI Terms of Service). **No** Star Citizen
game data or assets are shipped with it; the `Game.log` files it reads and the JSON
data it exports are yours.

> Star Citizen®, Roberts Space Industries® and Cloud Imperium® are registered trademarks of Cloud Imperium Rights LLC

Fankit assets such as the "Made by the Community" logo are the property of Cloud
Imperium Rights LLC / Cloud Imperium Rights Ltd. and are used under the Fankit
terms — this project's GPL does **not** extend to those trademarks and assets.
