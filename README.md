# Boostify

**Boostify** is a modern, Xposed module that supercharges WhatsApp with smart extras, adding advanced features and fine-grained customization and privacy. — inspired by **WaEnhancer** and **MdgWa**.  
It focuses on a clean, preference-first UX, safe guards for power actions, and tools that respect your device.

> ⚠️ **Not affiliated with WhatsApp**. Use at your own risk. Some features require root and may violate app/platform terms.

---

## Highlights

- **Simple home** — the **General** screen is the main entry point.
- **Fast preference search** — toolbar search like WhatsApp Settings.
- **Clean navigation** — **Home**, **Privacy**, **Media**, **Customization**, **Status**, **About**, **Import & Export**, **Backup & Restore**.
- **Consistent theming** — ActionBar, Status Bar, and Nav Bar adopt your theme; status-bar text auto-contrasts when supported.
- **About** screen with project info and links.

---

## Boostify — Feature Catalog

### **Privacy**

- **Hide Forwarded Tag** — Removes the “Forwarded” label from messages you share by intercepting the metadata before it’s shown.
- **Remove Forward Limit** — Lets you forward messages to more chats than WhatsApp’s default cap by bypassing the client-side limit.
- **Disable Pinned Chats Limit** — Increases or removes the maximum number of chats you can pin by lifting the UI restriction.
- **Freeze Last Seen** — Shows your last seen as a fixed time while you continue using WhatsApp; presence updates are held back.
- **Hide Status View** — Lets you watch statuses without notifying the poster by blocking the “viewed” receipt.
- **Hide Blue Ticks** — Prevents sending read receipts even after you open messages by suppressing the acknowledgment event.
- **Hide View Once and Audio Seen** — Stops “opened” for view-once media and “seen” for voice notes from being sent.
- **Hide Delivered** — Masks the double-grey ticks by holding delivery receipts from your client.
- **Hide Typing** — Prevents “typing…” indicators from appearing to others by filtering the composing signal.
- **Hide Recording Audio** — Blocks the “recording…” indicator while you capture a voice note.
- **Disable View Once** — Converts view-once photos/videos into regular media so you can replay them.
- **Send Blue Ticks upon Reply** — Holds read receipts and only sends them when you reply, not when you read.
- **Delete for everyone on all messages** — Expands “Delete for Everyone” to older/unsupported messages by forcing the option and request.
- **Show Edited Message History** — Keeps a local log of edits so you can view previous versions of messages.
- **Remove See More Button** — Expands long messages automatically by removing the truncation gate in chat.
- **Anti Revoke Status** — Keeps revoked statuses visible locally by caching them before the revoke lands.
- **Anti Revoke Message** — Preserves deleted messages in your view by retaining their content and blocking the hide.
- **Anti Disappearing Messages** — Prevents timed messages from auto-deleting on your device by ignoring the expiry event.
- **Custom Privacy per Contact** — Apply per-contact rules (ticks, typing, last seen, etc.) via match-based overrides.
- **Ghost Mode** — Read chats and browse without broadcasting presence, typing, or read states.
- **Always Online** — Keeps your presence shown as online by periodically pinging while the app is idle.
- **Call Privacy & Blocking** — Choose who can call you and auto-block unwanted calls at the client level.
- **Call Information** — Shows extra details (e.g., unknown caller hints) by exposing more call metadata in the UI.
- **Call Contact Whitelist/Blocklist** — Maintain explicit allow/deny lists to let calls through or block them automatically.

### **Security**

**Link Safety**

- **Enhanced Link Safety** — Adds a protective check when you tap any link, showing a clear risk summary and safe actions (Open, Copy, Share, Block) before handing off to the browser.
- **Link Safety Screen Location** — Lets you choose where the safety sheet appears (inline in chat, as a full-screen overlay, or only before external open) for the smoothest workflow.
- **Silent Mode** — Suppresses pop-ups; suspicious links are quietly flagged or auto-blocked based on your rules, ideal while presenting or chatting quickly.
- **Strip Tracking Parameters (UTM)** — Automatically removes tracking tags (e.g., `utm_*`, `fbclid`, `gclid`, `ref`) from URLs so you open cleaner, privacy-safer links.
- **Warn on Short Links** — Detects shortened URLs (bit.ly, t.co, etc.), expands them first, then warns if the final destination looks risky before you decide.
- **Blocked Domains** — Maintain a blocklist with wildcard/subdomain support; matching links are prevented from opening or require an explicit bypass.
- **Trusted Domains** — Build an allowlist for sites you trust; matching links skip non-critical warnings while still checking for dangerous protocols.
- **Short-Link Hosts** — Editable list of known shorteners used for expansion; add or remove hosts to fine-tune how aggressively short links are resolved.

### **Home Screen**

- **Show Name** — Displays your profile name prominently on the home header by tweaking the layout.
- **Show Bio** — Adds your “About” line to the home screen for quick visibility.
- **Show DND Button** — Adds a one-tap Do-Not-Disturb toggle to mute notifications without leaving the app.
- **Separate Groups** — Splits groups into their own tab/section for cleaner navigation.
- **Hide Archived Chats** — Removes the archived row from the list until you explicitly open archives.
- **Show Online Dot in Conversation List** — Adds a live presence dot beside chats to indicate who’s online.
- **Remove Channel Recommendations** — Hides the Channels recommendation block from the home feed.
- **Hide Tabs on Home** — Collapses or removes top tabs for a minimalist start screen.
- **Enable IGStatus on Home Screen** — Shows Instagram-style circular status rings on the home page.
- **Filter Chats** — Lets you filter by unread, groups, broadcasts, or custom rules directly from home.
- **Wallpaper in Home Screen** — Applies your chat wallpaper or a custom image to the home background.
- **Show Chat Broadcast Icon** — Marks broadcast conversations with a distinct icon for clarity.
- **List Animations** — Enables smoother list/item animations for a modern feel (can be turned off for speed).
- **Disable Channels** — Hides the Channels section entirely for a chats-only experience.

### **General**

- **Time in 12-Hour Format** — Switches timestamps to 12-hour clock regardless of system locale.
- **Seconds on Timestamp** — Adds seconds to message times for precise logging.
- **Buttons Stroke** — Outlines buttons with a subtle stroke for sharper contrast in the UI.
- **Menu Icons** — Reintroduces icons in menus where WhatsApp uses text-only entries.
- **Outlined Icons** — Swaps filled icons for outlined variants to match your aesthetic.
- **New Settings Style** — Reworks the settings page into a cleaner, categorized layout.
- **Theme Mode Selection** — Force light/dark or follow system; applies instantly across screens.
- **Lite Mode** — Disables heavy effects/animations for better performance and battery life.
- **Force English** — Uses English strings in the app regardless of device language.
- **Bootloader Spoofer** — Masks bootloader status to apps that probe it, improving compatibility on rooted devices.
- **Tasker Automation** — Exposes intents/hooks so Tasker can trigger sends, react to events, and toggle features.
- **Show Toast on Contact Online** — Pop-up toast when specific contacts come online via presence monitoring.
- **Toast on Message Delete** — Notifies you when someone deletes a message in your chats.
- **Toast on Viewed Message** — Shows a toast when your message is read (blue ticks event).
- **Google Translate Integration** — Inline translate messages with a quick action that sends text to Translate and returns results.
- **Double Click to React** — Double-tap a message to open or send a quick reaction.
- **Custom Reaction Emoji** — Choose which emojis appear in the quick-reaction row.
- **Disable Auto Status** — Stops WhatsApp from auto-posting device activity statuses.
- **Enable Copy Status** — Allows copying text statuses with a long-press, even if normally restricted.
- **Toast on Viewed Status** — Notifies you when someone views your status (where metadata permits).

### **Media**

- **Download Status** — Save friends’ photo/video statuses locally via the status viewer actions.
- **Download View Once** — Save view-once media to your gallery by capturing it before it’s locked.
- **HD Quality Videos** — Forces high-bitrate video sending by raising internal quality flags.
- **HD Quality Images** — Sends photos with less compression by bypassing aggressive downscaling.
- **Send videos in 60FPS** — Preserves or converts to 60 fps for smoother playback.
- **Send videos in original resolution** — Avoids automatic resizing so recipients get full resolution.
- **Increased Video Size Limit** — Lifts client-side size caps to allow sharing larger files.
- **Disable Audio Sensor (Proximity)** — Stops the proximity sensor from switching audio to the earpiece.
- **Audio Transcription** — Converts voice notes to text using on-device/linked engines for quick reading.
- **Voice Note Speed Control** — Adds 1.5x/2x or custom speeds to voice-note playback controls.
- **Send Audio as Voice/Audio Note** — Toggle whether an audio file sends as a voice note (with waveform) or plain audio.
- **Enable Media Preview** — Shows big previews before sending so you can review/trim as needed.
- **Custom Download Location** — Choose where media saves (e.g., a specific folder) instead of WhatsApp’s default.

### **Customization**

- **Colors Customization** — Pick your own palette for app chrome.
  - **Primary Color** — Changes highlights, accents, and key buttons.
  - **Secondary Color** — Adjusts secondary accents and icons.
  - **Background Color** — Sets base backgrounds for light/dark blends.
- **Bubble Colors Customization** — Set distinct colors for sender/receiver chat bubbles.
  - **Left Bubble Color** — Color for incoming messages.
  - **Right Bubble Color** — Color for outgoing messages.
- **Wallpaper & Transparency Settings** — Control chat wallpaper plus header/footer transparency.
- **Hide Tabs** — Hide specific tabs (e.g., Calls/Status) you don’t use.
- **Custom Filters and Theme** — Combine filters (round corners, blur, shadows) into a reusable theme.
- **Custom CSS Themes** — Apply CSS-like overrides for pixel-level styling.
- **Custom DPI** — Scale UI density for more info per screen or larger touch targets.
- **Theme Manager** — Save, import, and switch themes with one tap.
- **Animation Emojis** — Replace static emojis with animated ones where supported.
- **New Context Menu UI** — Modernizes long-press menus with icons and grouped actions.
- **Show Admin Group Icon** — Highlights admins in group chats with a special badge.
- **Menu with Icons** — Adds icons to overflow/context menus for faster recognition.
- **Status Style Customization** — Tweak status viewer layout, rings, and fonts.
- **Old Statuses UI** — Revert to a classic statuses layout if you prefer the older design.
- **Custom Colors for Text Status** — Choose fonts/background colors for your text statuses.

### **Boostify — Import & Export**

- **Export Settings** — Saves all Boostify preferences to a single JSON so you can back them up or share them.
- **Import Settings (Merge or Replace)** — Loads a JSON config and either merges with your current setup or replaces it entirely.
- **Export Themes** — Exports your active theme (colors, wallpapers, UI tweaks) as a sharable file.
- **Import Themes** — Installs a theme file and applies it instantly across the app.
- **Export Privacy Rules per Contact** — Backs up per-contact privacy overrides (ticks, typing, last seen).
- **Import Privacy Rules per Contact** — Restores those overrides on a new device or after a reset.
- **Export Call Lists** — Saves your call whitelist/blocklist to a portable file.
- **Import Call Lists** — Restores call allow/deny lists in one step.
- **Export Filters (Link Safety, Domains)** — Backs up your custom blocked/allowed domains and short-link hosts.
- **Import Filters (Link Safety, Domains)** — Restores link-safety filters to keep your protections consistent.
- **Export Custom CSS & DPI Profiles** — Saves advanced UI tweaks (CSS themes, DPI/layout profiles) for reuse.
- **Import Custom CSS & DPI Profiles** — Reapplies fine-grained styling and density settings instantly.
- **Share via System Share Sheet** — Sends exported files to Drive/Dropbox/Email with one tap.
- **Version & Compatibility Check** — Validates file schema and shows what will change before applying.
- **Dry-Run Preview** — Presents a summary of incoming changes so you can confirm or cancel safely.

### **WhatsApp — Backup & Restore**

- **One-Tap Full Backup (Root)** — Creates a full archive of WhatsApp data + Boostify config using BusyBox tar/gzip.
- **Chats-Only Backup** — Backs up databases and settings without heavy media to keep the archive small.
- **Media-Only Backup** — Saves WhatsApp/Media folders (images, videos, audio) without chat DBs.
- **Selective Backup** — Pick exactly what to include (stickers, wallpapers, favorites, profiles, etc.).
- **Scheduled Backups (with Tasker)** — Automate periodic backups using Boostify’s Tasker intents.
- **Custom Backup Location** — Stores archives under a folder you choose (default: Download/Boostify/).
- **Retention & Auto-Cleanup** — Keeps a set number of backups and removes older ones to save space.
- **Integrity Check** — Verifies archives after creation to ensure they can be restored.
- **Foreground Notifications** — Shows progress with pause/cancel during long backups to avoid OS kills.
- **Restore Wizard** — Guides you through selecting an archive and mapping it to the correct paths.
- **Selective Restore** — Restore only what you need (e.g., just chats, only media, or only Boostify settings).
- **Pre-Restore Preview** — Lists what will be overwritten and the target app/version before you proceed.
- **Cross-Version Safeguards** — Detects version mismatches and offers safer, partial restore options.
- **Restore Logs** — Produces a detailed report of restored items for troubleshooting.

> **Note:** Full backups/restores typically require root and BusyBox with tar/gzip. By default, archives are stored in **Download/Boostify/** and large operations run as a foreground service with notifications.


### **Others**

- **Selection of Call Type** — Choose default call action (voice or video) for quicker dialing.
- **Confirmation to Send Sticker** — Adds a confirm step to avoid accidentally sending stickers.
- **Disable Default Emojis** — Use your device/third-party emoji set instead of WhatsApp’s.
- **Stamp Copied Messages** — Auto-append time/source info when you copy messages, useful for citations.

> **Note:** Features rely on Xposed/LSPosed hooks; availability can vary by WhatsApp version and ROM.


## Requirements

- **Android:** 8.0+ recommended (works on newer versions; scoped storage handled via public `Download/Boostify`).
- **Root** (KernelSU / Magisk / equivalent) **for WhatsApp data backup/restore**.
- **BusyBox** with `tar`/`gzip` applets (Boostify can install/update its helper to a private, root-writable path).
- **Notifications** allowed (Android 13+) for foreground operations.
- **Storage access:** writing to `Download/Boostify/` typically needs no special permission; on heavily restricted ROMs you may need to allow file access.

---

## Build & Install

### Android Studio
1. Open the project in Android Studio (latest stable).
2. Sync Gradle, then **Build ➜ Make Project**.
3. Run on device or **Build ➜ Build Bundle(s)/APK(s)**.

### CLI
```bash
# From project root
./gradlew assembleDebug
# or if you use flavors (example)
./gradlew :app:assembleWhatsappDebug
```

Install the resulting APK on your device.

If you rely on runtime hooks, enable Boostify in your chosen root/hooking manager (e.g., KernelSU, LSPosed) and reboot if needed.

---

## Using Boostify

- Open **Boostify** → lands on **General**.
- Use the **search icon** to quickly find any setting.

---

## Troubleshooting

**“BusyBox not installed / tar not available”**  
Open **Backup & Restore ➜ Install/Update**. Ensure your root manager shows a grant dialog and you allow it. Check `Download/Boostify/logs/backup-restore.log`.

**No backup file after “Started backup”**  
Confirm:
- Root was granted,
- Foreground notifications are enabled and not silenced,
- A `tar.gz` appears in `Download/Boostify/`,
- Logs show the invoked command and exit status.

**Import says disabled**  
The **Import** toggle auto-resets to **OFF** every time you re-enter the screen. Turn it on again before tapping a file.

**Renamed export “disappears”**  
By default Boostify lists all `.xml` exports. If you use a custom build that filters by a prefix (e.g. `boostify-prefs-`), either keep that prefix when renaming or relax the filter to show any `.xml`.

**Service killed during long operations**  
Some OEMs are aggressive. Keep the app in foreground, disable battery optimizations for Boostify, or whitelist it in your ROM’s power settings.

---

## Privacy & Safety

- Boostify manipulates **your** app data on **your** device. It does not upload backups.
- Backups may contain sensitive data. Treat them as confidential and store securely.
- Modifying another app’s data can violate terms and may carry ban or data-loss risk. Proceed only if you understand the implications.

---

## Credits

- Inspired by: **WaEnhancer** and **MdgWa** — huge thanks to their authors and contributors.
- Thanks to the Android and open-source communities for the libraries, ideas, and tooling that make projects like this possible.

> If we included code or assets from those projects, keep or add their original licenses where appropriate.

---

## Contributing

Issues and PRs are welcome:
- Keep changes small and focused.
- Explain the “why” in your PR description.
- For feature requests, outline the UX and any risks.
- Please avoid adding proprietary or trademarked assets.

---

## License

This project is licensed under the GNU License.

---

## Final Notes

Boostify aims to be **practical**, **predictable**, and **transparent**:

- Every long operation shows progress (notification) and writes a log line.
- Every risky action asks for confirmation.
- Everything lands in **`Download/Boostify/`** so you can act on it from a file manager.

If you hit rough edges, open an issue with your log file from `Download/Boostify/logs/`.
