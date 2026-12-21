# Contact QR

An Android app that works as a **digital business card**. You fill in your contact details inside the app. The app
shows them as a **QR code**. The other person scans it with the camera of any phone, opens a web page, and saves the
card as a new contact.

- You decide what the card contains. Nothing is read from your contacts, your account or the cloud.
- Every field is optional: anything you leave empty is not transferred.
- The recipient does not need the app: a camera and a browser are enough.
- The card is not sent to any server. The data lives in the link's `#` fragment, which the browser never sends.

> **Status:** the app compiles and the web page works on the real domain. A scan between two real phones
> **has not been tested yet** (see [Test status](#6-test-status)).

---

## 1. How it works

```
SENDER (Android + Contact QR)                          RECIPIENT (any phone with a camera)
┌──────────────────────────────┐                       ┌──────────────────────────────────┐
│ «Κοινοποίηση» tab            │   camera scans QR     │ opens the link in the browser    │
│ QR = https://<host>/contactqr/# │ ────────────────────▶ │ page decodes the card locally    │
│        <card payload>        │                       │ «Προσθήκη στις επαφές» → .vcf    │
└──────────────────────────────┘                       └──────────────────────────────────┘
```

1. The sender fills in the card on the **«Κάρτα»** tab. Everything is saved on the phone.
2. The **«Κοινοποίηση»** tab shows a QR code of the card's link.
3. The recipient scans it with the camera. The link opens in the browser.
4. The web page (`docs/index.html`) decodes the card on the phone and offers a `.vcf` file (Android) or opens
   the contact card (iPhone). The recipient saves it.

### Link format

```
https://<cardHost><cardPath>/#<payload>
payload = base64url( deflate-raw( JSON ) )
```

The JSON uses short keys (`f` first name, `l` last name, `p` phones, `e` emails, `o` company, `t` title,
`u` websites, `a` address, `n` notes). Empty fields are left out. Domain and path are set in `gradle.properties`
(`cardHost`, `cardPath`). The same values are used by the app and by the web page.

---

## 2. Requirements

| Side | Requirement |
|---|---|
| Sender | Android 8.0+ (`minSdk 26`) with the app installed |
| Recipient | Any phone with a camera that reads QR codes (iPhone and Android) |

---

## 3. Build

Requirements: JDK 17 and the Android SDK (platform 35, build-tools 35).

```bash
# local.properties is created by Android Studio, or write it yourself:
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/contactqr-v<version>.apk`.

```bash
adb install -r app/build/outputs/apk/debug/contactqr-v<version>.apk
```

---

## 4. Publish the web page

`docs/index.html` is a single static file with no dependencies. It is published with GitHub Pages from the `docs/`
folder of the `main` branch (Settings → Pages → Source: Deploy from a branch → `main` / `/docs`). The page is then
served at `https://<cardHost><cardPath>/`, that is `https://nassoskranidiotis.github.io/contactqr/`.

The page reads the link's `#` fragment. The fragment is never sent to the server.

---

## 5. The app

The app is available in **Greek** and **English**. On the first launch it asks for a language. The choice can be
changed at any time in the **Οδηγίες** (Instructions) tab. The card page (`docs/index.html`) follows the language of the browser: Greek if the browser is Greek, otherwise English.

Three tabs:

- **Κοινοποίηση** (Share): the QR code of the card. Sharing is always on, so there is no switch.
  The QR code is drawn on a white background so that cameras read it in any light and with the dark theme.
- **Κάρτα** (Card): the form, in sections, and a preview of the business card at the top. Each change is saved at once.
  A size meter shows how close the link is to the warning limit (1800 characters).
- **Οδηγίες** (Instructions): short steps for sending and receiving a card.

Opening a card link from another app (for example a message) shows a dialog with the card and a button to save it to
the phone's contacts. The app opens the system «New contact» screen with the fields filled in. The user confirms there,
so the app needs no permission to write contacts.

### Limits

- A very long card makes a dense QR code that is hard to scan. The app shows a warning, and the code is not drawn if
  the link does not fit in a QR code at all.
- The app is Android only. An iPhone can scan and save a card, but cannot show one.

---

## 6. Test status

| Check | Result |
|---|---|
| Build (`assembleDebug`) of the QR version | Passes |
| QR encode/decode round trip (zxing, real link and a 2,300-character link) | Passes |
| Web page with a sample link in headless Chromium (valid, broken, oversized payload) | Passes |
| Link opened on a real Android phone: «Προσθήκη στις επαφές», the file opened in Contacts | **Passed** |
| Scan between two real phones with the app | **Not tested yet** |

---

## 7. Project structure

```
ContactQR/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/contactqr/
│       │   ├── ContactCard.kt     # model, local storage, link encoding
│       │   ├── DesignSystem.kt    # colours, shapes, type, icons, avatar, QR mark
│       │   └── MainActivity.kt    # tabs, QR code, form, instructions, save to contacts
│       └── res/                   # icon, strings, themes
├── docs/
│   └── index.html                 # the card page (static, published with GitHub Pages)
├── build.gradle.kts · settings.gradle.kts · gradle.properties
├── gradle/wrapper/ · gradlew · gradlew.bat
└── README.md
```

---

## 8. Privacy

- Nothing is uploaded. The card lives in the app's private storage on the phone.
- The link carries the card's data in its fragment. Browsers do not send the fragment to the server.
- The web page sets `Content-Security-Policy` to block scripts and requests from other sites, and it writes all card
  data as text, never as HTML.
- The app requests no permissions. It does not use the internet.

---

## 9. Design decisions

| Decision | Why |
|---|---|
| A link rather than a vCard in the QR code | One link works on every phone. The web page makes the `.vcf` file on the phone itself. |
| Data in the fragment | The server never sees the card. The page works without any backend. |
| deflate + base64url + short keys | A shorter link gives a less dense QR code. |
| Save to contacts through the system screen | The user confirms the contact, and no contacts permission is needed. |

---

## 10. Changelog

- **0.3.0:** new design (palette shared with the web page, section cards, avatar, status pill).
- **0.2.1:** fixes from a code review: the dialog no longer returns after a rotation, a card counts as empty only when
  no field would be transferred, blank list rows are kept while editing, and the web page validates its input.
- **0.2.0:** address on the preview, live state updates, versioned APK name.
- **Contact QR (next):** the NFC transfer is replaced with a QR code. The project is renamed from Contact NFC.
