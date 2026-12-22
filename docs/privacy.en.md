# CouplesApp privacy policy

_Last updated: 22 December 2026._

## 1. Who is responsible?

CouplesApp consists of the Android app and a server (backend) that anyone can run themselves. The app shows which server it talks to under Account > Connection.

- **The developer’s server** (`https://cp-be.g3on.de`) is operated by:
  Nicgeon, reachable by email at info@nicgeon.de. This person is the controller under the GDPR.
- **If you connect the app to another server,** its operator is the controller. This policy then describes what the app and the server software do, not what that operator adds.
- **If you run a server yourself** for you and others, you are responsible for it. You can use this policy as a template; fill in your own name, contact, how long your proxy keeps its logs and how you handle backups.

The app contains no advertising, no analytics and no crash-reporting services, and sends nothing to the developer.

## 2. What data is processed and why?

The only purpose is running the app for you and your partner (Art. 6(1)(b) GDPR, providing the service).

| Data | Purpose | Who sees it |
|---|---|---|
| Email address, password (stored only as a hash), display name | Account, sign-in, password reset | you; your partner sees the display name |
| Nickname you give your partner | Shown in your app, your widgets and notifications | only you (your partner never sees it) |
| Link with your partner (invite code, anniversary, language for word games) | Couple features | both of you |
| Mood, answers (daily question, quiz), lists, countdowns, touches, mini games (game states, including drawings and answers; secret parts only for the person they belong to until the game ends; plus the history with kind, outcome and time of each game), pet and streak state, weekly review | App features | both of you (your partner's answers only after your own) |
| What helps right now at your lamp, gestures at your partner's lamp and their answers, reactions to daily-question answers (all fixed choices, no free text) | Responding to moods and answers | both of you |
| Pinboard: dreams (with a date and, once lived, the day and a photo from your memories) and goals with cheers; adventure cards (suggestions, dates, lived and own cards) | Planning together | both of you |
| Weekly talk letters, thank-you notes, good news with replies | Writing to each other | both of you; your partner's letter only once both have sealed, a note to you only once you unfold it |
| Video stories for good news (at most 20 seconds) | Good news; stored encrypted on the server, deleted after 24 hours | both of you |
| "When things get tense": running time-outs (start and end, only in the server's memory) and your reconciliation sentences; the gentle-start sentence stays on your device | Conflict help; never appears in reviews, the timeline or statistics | both of you |
| "Offline together": invitation, start, length and end | Phone-free time together; notifications are held back meanwhile | both of you |
| Points: shared balance with history, wish list, items bought for your home and surprises you gave | Piggy bank and shop | both of you |
| Photos ("Memories") with caption | Memories; encrypted on the server with AES-256-GCM | both of you |
| Credentials for your own Immich server (only if you set it up) | Show photos from there; stored encrypted | the server only |
| Sessions (device name, timestamps, hash of the refresh token) | Sign-in on several devices, remote sign-out | you |
| Delivery address for notifications (UnifiedPush address or Google token), device ID | Live notifications | the server and the delivery service you chose (section 3) |
| Event log (kind and time of actions, no texts) | Pet history, weekly review, mood history, timeline | both of you, as an evaluation |
| Updates: the app asks the server for the latest version and downloads it from there | Keeping the app up to date; the server stores nothing for this | nobody |

The server software writes no content (texts, photos, moods, delivery addresses) to its log. A reverse proxy in front of it (e.g. a web server) may log IP addresses and request times; that is up to the operator (on the developer’s server: 7 days). Without a configured mail service (SMTP), the password-reset code and address end up in the server log.

## 3. Disclosure to third parties

- **Delivery service for live notifications (optional, off by default):** With **UnifiedPush**, the notification passes through the distributor app and the server you chose for it (e.g. ntfy). With **Google (FCM)**, Google receives the device token and the content of the notification: the type, your partner's name (the nickname you gave them, otherwise their display name) for mood notifications the feeling, and for new photos their number. Free text (answers, list items, event names, photo captions, voucher titles, hints and drawings in games, letters, thank-you notes, good news, dreams, reconciliation sentences), photos and videos are never part of a notification; for games it only names the kind of game and the action. With UnifiedPush, name and feeling are only in the payload when it arrives end-to-end encrypted; otherwise the app inserts the name itself. With neither, the app checks in the background by itself.
- **Email:** For password-reset codes the server uses the SMTP service its operator configured; it receives your address and the code.
- **BonBon (vouchers, `https://gift.g3on.de`):** When you open vouchers, the server issues a short-lived credential containing your account ID, display name and the IDs of you and your partner. Vouchers you create there (title, description, status) are stored by BonBon. If you don't use vouchers, nothing is sent.
- **Open-source fonts** ship with the app and are not downloaded.

Data is never sold, tracked or passed on for advertising.

## 4. Retention

- Your data stays until you delete your account. **Delete account** (Account > Data and storage) removes your data, including sessions and delivery addresses. When a couple separates, the shared data is deleted for good after 30 days; a couple without members is removed entirely.
- Invite and reset codes are deleted after they expire; sessions expire after 90 days without use.
- The event log is trimmed after 400 days (the pet running away and returning stay for the timeline). Video stories are deleted after 24 hours, time-outs are forgotten when they end, games without a move are removed after 30 days (the result of finished games stays in the history).
- Server backups (if the operator makes any) are encrypted and deleted after 14 days.

## 5. Your rights

You can request access, rectification, erasure, restriction, portability and object (Art. 15 to 21 GDPR), and complain to a data-protection authority. In the app:

- **Access and take-out:** Account > Data and storage > "Take your data with you" (ZIP with JSON and photos).
- **Rectification:** display name, email and password under Account.
- **Erasure:** Account > Data and storage > Delete account.

For anything else: info@nicgeon.de.

## 6. On your device

The app stores access tokens encrypted (Android Keystore) and a cache (mood, partner, quiz, pet, vouchers) on the device, plus the state for the widgets (only states such as "answered yes/no", never answers), loaded video stories (at most 25 hours) and reminders the device sets itself. It takes nothing into Android backups. Signing out deletes the tokens, the cache and the widget state. Permissions: internet, notifications (only if you want them), vibration and "install apps" (only for an update you confirm yourself). The app has no camera permission; videos are recorded by the camera app.

## 7. Security

Connections are encrypted (https). Passwords are stored only as hashes, photos and videos encrypted. The source code of app and server is public (https://github.com/Nicgeon/couplesapp).

## 8. Changes

If the app gains features that use other data, this policy is updated first; the date above shows its version.
