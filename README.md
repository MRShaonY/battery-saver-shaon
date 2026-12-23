# Battery Saver Shaon — Android APK (Samsung Galaxy S24 Ultra-র জন্য)

চরম ব্যাটারি সেভার অ্যাপ। Play Store-এর বাইরে থেকে সরাসরি APK ইনস্টল (sideload) করার জন্য তৈরি।
প্যাকেজ: `com.muse.batterysaver` · সংস্করণ: 1.11 · Publisher: Muse · Android 8.0 (API 26) বা তার উপরে চলবে।

## v1.11-এ নতুন — "Restricted setting" ধূসর টগলের সমাধান

**সমস্যা ছিল:** Usage data access স্ক্রিনে **Allow permission** টগলটা ধূসর
(greyed out) দেখাচ্ছিল, নিচে লেখা **"Controlled by restricted setting"**, আর
চাপ দিলে **"App was denied access"** ডায়ালগ আসছিল। কারণ: Play Store-এর বাইরে
থেকে ইনস্টল (sideload) করা অ্যাপের জন্য Android কিছু বিশেষ পারমিশন প্রথমে
**restricted** করে রাখে — সরাসরি চালু করা যায় না।

**সমাধান (Samsung, একবারই করতে হবে):**
1. অ্যাপের setup wizard-এর Usage access ধাপে **Open App info** বোতাম চাপুন
   (অথবা ফোনের Settings > Apps > Battery Saver Shaon-এ যান)।
2. App info স্ক্রিনের **উপরে ডানদিকের তিনটি ডট (⋮)** মেনু চাপুন।
3. **Allow restricted settings** চেপে **Allow** করুন (PIN/প্যাটার্ন চাইতে পারে)।
4. অ্যাপে ফিরে **Open Usage access settings** চেপে এবার টগলটা চালু করুন —
   এখন আর ধূসর থাকবে না। Setup নিজে নিজে পরের ধাপে যাবে।

v1.11-এ wizard-এর Usage access ধাপেই এই নির্দেশনা পরিষ্কার করে লেখা আছে,
**Open App info** বোতামও পাশেই আছে। পারমিশন না দিয়ে ফিরে এলে অ্যাপ সেটা
বুঝে "Still not granted" বলে এই সমাধানটাই আবার দেখাবে — নীরবে ঘুরপাক খাবে না।
Do Not Disturb / Modify system settings টগল ধূসর হলেও একই সমাধান, ওই
ধাপগুলোতেও নোট ও Open App info বোতাম আছে। Settings ট্যাবের Permissions
অংশেও একই নোট ও বোতাম যোগ হয়েছে।

English summary: v1.11 fixes Android "restricted settings" blocking Usage
access for this sideloaded app (greyed toggle, "Controlled by restricted
setting" / "App was denied access"). The wizard's Usage access step now
explains the one-time fix up front and adds an **Open App info** button:
App info > overflow menu (three dots, top right) > **Allow restricted
settings** > Allow, then return and turn on Usage access. Returning without
granting shows a prominent "Still not granted" warning with the same fix
instead of silently looping. The same note + App info button appear on the
Do Not Disturb / Modify system settings steps and in Settings > Permissions.
Everything else unchanged; installs as an update over v1.10 keeping settings,
Publisher: Muse, same signing key.

## v1.10-এ নতুন — Home স্ক্রিনেই Version ও Update বোতাম

আগে version আর **Check for updates** শুধু Settings ট্যাবের ভিতরে ছিল। এখন
**Home ট্যাবের একদম উপরে** অ্যাপের নামের নিচেই **Version 1.10** চিপ আর পাশে
বড় **Check for updates** বোতাম থাকবে। নতুন version পাওয়া গেলে Home-এর
শুরুতেই **"Update available: vX.Y"** ব্যানার আসবে **Update now** বোতামসহ
(চাইলে Dismiss করা যাবে)। Settings-এর Updates অংশও আগের মতোই আছে।

English summary: v1.10 puts the version chip ("Version 1.10") and a
"Check for updates" button at the top of the Home tab, plus a prominent
dismissible "Update available" banner with "Update now" when a newer
GitHub release is found. Settings > Updates is unchanged.

## v1.9-এ নতুন — Guided Setup (পারমিশন ঠিকমতো চাওয়া)

**সমস্যা ছিল:** ইনস্টলের সময় অ্যাপ পারমিশন চায়নি, তাই Usage access, Do Not
Disturb, Modify system settings, Ignore battery optimisation — সবই
"not granted" থেকে গিয়েছিল, আর guard কাজ করছিল না। সত্যি কথা হলো, Android
এই বিশেষ পারমিশনগুলো ইনস্টলের সময় বা চুপিচুপি (silently) দেওয়ার অনুমতি দেয়
না — প্রতিটা সিস্টেম স্ক্রিনে নিজে **Allow** চাপতে হয়। v1.9-এ অ্যাপ নিজেই
ধাপে ধাপে চাইবে:

- প্রথমবার খুললে (ইনস্টল/আপডেটের পর) এবং জরুরি পারমিশন বাকি থাকলে
  **"Setup required"** স্ক্রিন আসবে — ৭টি ধাপ, প্রতিটায় কেন লাগবে এক লাইনে
  বলা আছে, একটা বড় বোতাম সরাসরি ঠিক সিস্টেম স্ক্রিনে নিয়ে যাবে। Allow করে
  ফিরে এলেই টিক (✓) পড়বে আর নিজে নিজে পরের ধাপে যাবে।
- ধাপের ক্রম: 1) Notifications, 2) Usage access, 3) Ignore battery
  optimisation, 4) Do Not Disturb access, 5) Modify system settings,
  6) Install unknown apps (আপডেটের জন্য), 7) Shizuku force-close।
- জরুরি (essential): Notifications, Usage access, Ignore battery optimisation।
  বাকিগুলো ঐচ্ছিক — **Skip for now** করা যাবে, পরে Home-এর **Continue setup**
  বোতাম থেকে শেষ করা যাবে। Home-এ সবসময় **x/7 done** অগ্রগতি দেখা যাবে।
- **Usage access ছাড়া কোনো মোডই চালু হবে না** — অ্যাপ "Usage access is
  required" বলে সরাসরি setup-এর ওই ধাপে নিয়ে যাবে। Battery optimisation
  চালু থাকলে সতর্ক করবে (Samsung সার্ভিস মেরে ফেলতে পারে)।

English summary: v1.9 adds a guided 7-step setup wizard. Android cannot grant
these special accesses at install time or silently, so on first launch/update
and whenever essential permissions (Notifications, Usage access, battery
optimisation exemption) are missing, the app walks you through each system
screen in order, ticks steps off on return and auto-advances. Optional steps
(DND, write settings, install unknown apps, Shizuku) can be skipped and
finished later from Home > Continue setup (x/7 progress). Starting any mode
without Usage access is blocked with a dialog straight into setup; battery
optimisation still on triggers a warning. Installs as an update over v1.8
keeping settings; Publisher: Muse, same signing key.

## v1.8-এ যা ছিল — আসল Force-Close (Shizuku)

**সমস্যা ছিল:** Android সাধারণ অ্যাপকে অন্য অ্যাপ জোর করে বন্ধ (force-stop) করতে
দেয় না। আগের সংস্করণের background limit আধুনিক Android-এ প্রায় কাজই করত না,
তাই কোনো অ্যাপই সত্যিকারে বন্ধ হচ্ছিল না।

**সমাধান:** v1.8-এ **Shizuku** দিয়ে আসল force-close (`am force-stop`) যোগ করা
হয়েছে। Shizuku ফ্রি, **root লাগবে না, PC-ও লাগবে না** — Wireless debugging দিয়ে
ফোন থেকেই চালু করা যায়।

### Shizuku সেটআপ (একবার, Samsung)
1. অ্যাপের **Settings > Force-close engine > Install Shizuku** চেপে Shizuku ইনস্টল করুন।
2. Developer options চালু করুন: Settings > About phone > Software information >
   **Build number**-এ ৭ বার ট্যাপ।
3. Settings > Developer options > **Wireless debugging** চালু করুন (Wi-Fi-তে থাকুন)।
4. Shizuku অ্যাপ খুলুন > **Start via Wireless debugging** > Pairing। Wireless
   debugging সেটিংসে **Pair device with pairing code** চেপে ৬ ডিজিটের কোডটা
   Shizuku-র নোটিফিকেশনে দিন।
5. Shizuku-তে **Start** চাপুন। তারপর এই অ্যাপে এসে
   **Grant Shizuku permission** চেপে অনুমতি দিন।
6. Status-এ **Ready** দেখালে General / Selected Apps / Custom / Tour মোডে
   অন্য অ্যাপগুলো সত্যিকারে force-close হবে।

মনে রাখবেন: ফোন **restart** হলে Shizuku বন্ধ হয়ে যায় — Shizuku খুলে আবার
Start চাপতে হবে (pairing মনে থাকে)। Settings, আনইনস্টলার, লঞ্চার, কীবোর্ড,
ডায়ালার, জরুরি কল, System UI ও Shizuku নিজে কখনোই force-close করা হয় না।

### যাচাই করার উপায়
- Home ট্যাবে **Setup checklist** আছে: Usage access, Notifications, Unrestricted
  battery ও Shizuku — কোনটা বাকি আছে দেখা যাবে। **Usage access না থাকলে guard
  কাজই করবে না।**
- Settings ট্যাবে **Diagnostics**: শেষ দেখা foreground অ্যাপ, শেষ কয়টি অ্যাপ
  force-close হয়েছে, কখন, Shizuku দিয়ে নাকি দুর্বল fallback দিয়ে — সব দেখা যাবে।
- Shizuku না থাকলেও অ্যাপ ইনস্টল ও চলবে, কিন্তু তখন অ্যাপ খোলা আটকানো আর দুর্বল
  background limit-ই হবে; আসল force-close-এর জন্য Shizuku লাগবেই — অ্যাপে সেটা
  স্পষ্ট লেখা আছে।

English summary: v1.8 adds real force-close via Shizuku (`am force-stop`, no
root/PC, Wireless debugging setup in Settings > Force-close engine), a Home
setup checklist, and Settings diagnostics. Without Shizuku the app still runs
with the weaker fallback and says so honestly. All modes, English tabbed UI,
GitHub updater preset `MRShaonY/battery-saver-shaon`, Publisher: Muse, same
signing key — installs as an update over v1.7 keeping settings.

## v1.7-এ যা ছিল

- **Selected Apps Mode (নতুন মোড ৭):** আপনি নিজে **২, ৩ বা ৪টি অ্যাপ** সিলেক্ট করে
  দেবেন — শুধু ওই অ্যাপগুলোই খোলা থাকবে (সামনে ও ব্যাকগ্রাউন্ডে চলবে, ইন্টারনেট
  চালু থাকবে, বেসিক কল সবসময় চলবে)। ওগুলো বাদে আর কোনো অ্যাপ খোলা থাকবে না:
  বাকিগুলো ব্যাকগ্রাউন্ডে বন্ধ করে রাখা হবে এবং খুলতে গেলে সেভার স্ক্রিনে ফিরিয়ে
  আনা হবে, যাতে ব্যাটারি বাঁচে।
  - Home ট্যাবে বড় **“Selected Apps Mode”** কার্ড আছে (**Start Selected Apps Mode**
    ও **Choose apps (max 4)** বোতামসহ), আর Modes ট্যাবেও মোডটি আছে।
  - Apps ট্যাবে উপরে **“Selected Apps (max 4)”** বেছে নিয়ে অ্যাপে টিক দিন; উপরে
    **x/4 selected** দেখাবে। ৫ম অ্যাপ টিক দিতে গেলে অ্যাপ বলবে আগে একটি অ্যাপের
    টিক তুলতে হবে (সর্বোচ্চ ৪টি)। সার্চ ও আইকন আগের মতোই আছে।
  - এই সিলেকশন Custom / Mode 4-এর তালিকা থেকে **আলাদা**: আগের Custom-এ ৪টির বেশি
    অ্যাপ বেছে থাকলে সেটা নষ্ট হবে না। প্রথমবার Selected Apps-এর তালিকা আগের
    তালিকা থেকে প্রথম ৪টি দিয়ে শুরু হতে পারে — Apps ট্যাবে নিজের মতো বদলে নিন।
  - এই মোডে **Usage access** অনুমতি লাগবে। সেভার স্ক্রিনে সিলেক্ট করা অ্যাপগুলোর
    বোতাম থাকবে; নোটিফিকেশনের **Stop** বা ৩ সেকেন্ড লং-প্রেসে বের হওয়া যাবে।
    Settings, আনইনস্টলার, লঞ্চার, কীবোর্ড, ডায়ালার/টেলিকম, জরুরি কল ও System UI
    কখনোই বন্ধ/ব্লক করা হয় না। ক্যামেরা সিলেক্ট থাকলে Gallery/media/photo-picker
    পথ খোলা থাকে। ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করা best-effort — Android কিছু
    অ্যাপ/সার্ভিস আবার চালু করতে পারে, সিস্টেম অ্যাপ স্থিতিশীলতার জন্য বন্ধ করা হয় না।
- বাকি সব v1.6-এর মতোই (General Mode, Custom/Tour, English ট্যাব UI, GitHub আপডেট
  `MRShaonY/battery-saver-shaon` আগে থেকে সেট, Publisher: Muse, একই key) —
  v1.6-এর উপর আপডেট ইনস্টল হবে, সেটিংস থেকে যাবে।

## v1.6-এ যা ছিল

- **GitHub আপডেট এখন নিজে থেকেই চালু:** আপডেটার রিপোজিটরি আগে থেকেই
  `MRShaonY/battery-saver-shaon` সেট করা আছে, তাই আলাদা করে কিছু লিখতে হবে না —
  **Settings > Updates > Check for updates** চাপলেই GitHub থেকে নতুন সংস্করণ আসবে,
  আর অ্যাপ খুললেও নিজে থেকে খুঁজবে। চাইলে Settings > Updates থেকে রিপোজিটরি
  বদলানো যাবে; আগে নিজে অন্য রিপোজিটরি সেভ করে থাকলে সেটাই থাকবে।
- বাকি সব v1.5-এর মতোই (General Mode, English ট্যাব UI, সব মোড, Publisher: Muse,
  একই key) — v1.5-এর উপর আপডেট ইনস্টল হবে, সেটিংস থেকে যাবে।

## v1.5-এ যা ছিল

- **General Mode — One app at a time (নতুন মোড ৬):** সাধারণ/দৈনন্দিন ব্যবহারের জন্য।
  আপনি যে অ্যাপে ঢুকবেন শুধু সেই অ্যাপটাই চলবে; অন্য কোনো অ্যাপ ব্যাকগ্রাউন্ডে চলবে না।
  কোনো অ্যাপ থেকে বের হলেই (ব্যাকগ্রাউন্ডে গেলেই) সেটি বন্ধ করে দেওয়া হবে, যাতে ব্যাটারি
  বাঁচে। শুধু **ইন্টারনেট আর বেসিক কল** চালু থাকবে। এই মোডে কালো সেভার স্ক্রিন আসবে না —
  ফোন স্বাভাবিকভাবেই ব্যবহার করবেন; Home চেপে যেকোনো অ্যাপ খুলুন। বন্ধ করতে নোটিফিকেশনের
  **Stop** বোতাম বা অ্যাপের ভিতরের Stop ব্যবহার করুন।
  - Home ট্যাবে **“Start General Mode”** কার্ড আছে, আর Modes ট্যাবেও মোডটি আছে।
  - এই মোডে **Usage access** অনুমতি লাগবে (কোন অ্যাপ সামনে আছে বুঝতে)। অনুমতি না
    থাকলে অ্যাপ English-এ বুঝিয়ে অনুমতি দিতে বলবে; অনুমতি ছাড়া চালালে ব্যাকগ্রাউন্ড
    অ্যাপ বন্ধ করা যাবে না।
  - **সতর্কতা:** অ্যাপ বদলালে ব্যাকগ্রাউন্ডে চলা গান, নেভিগেশন (Maps) আর ডাউনলোড বন্ধ
    হয়ে যাবে।
  - **সীমাবদ্ধতা:** ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করা best-effort — Android কিছু অ্যাপ/সার্ভিস
    আবার চালু করতে পারে, আর স্থিতিশীলতার জন্য সিস্টেম অ্যাপ বন্ধ করা হয় না। Settings,
    আনইনস্টলার, লঞ্চার, কীবোর্ড, ডায়ালার/টেলিকম, জরুরি কল ও System UI কখনোই বন্ধ/ব্লক
    করা হয় না। ক্যামেরা ব্যবহারের সময় Gallery/media/photo-picker পথ খোলা থাকে।
- বাকি সব v1.4-এর মতোই: English ট্যাব UI, GitHub আপডেটার, ৫টি আগের মোড, Custom/Tour,
  Publisher: Muse, একই key — v1.4-এর উপর আপডেট ইনস্টল হবে, সেটিংস থেকে যাবে।

## v1.4-এ যা ছিল

- **অ্যাপের ভিতরের সব লেখা এখন English** (Home, Modes, Apps, Settings — সব স্ক্রিন,
  নোটিফিকেশন ও ডায়ালগ)। এই গাইডটা বাংলাতেই থাকল।
- **নতুন UI, এক লম্বা স্ক্রল নয়:** নিচে ট্যাব বার আছে —
  **Home** (ব্যাটারি %, বর্তমান অবস্থা, বড় Start/Stop বোতাম, Tour কার্ড),
  **Modes** (মোডের কার্ড), **Apps** (প্রিসেট, সার্চ, আইকনসহ অ্যাপ বাছাই),
  **Settings** (অনুমতি, ইন্টারনেটের পছন্দ, আপডেট, Device Owner, About)।
- **অ্যাপের ভিতর থেকে আপডেট (GitHub Releases):** নিচের "GitHub থেকে আপডেট" অংশ দেখুন।
- বাকি সব আগের মতোই: আগের মোডসমূহ, Custom/Tour (শুধু ক্যামেরা), Usage access গার্ড,
  Settings/আনইনস্টল কখনো ব্লক নয়, লং-প্রেসে বের হওয়া, Publisher: Muse।
  একই key দিয়ে সাইন করা, তাই v1.3-এর উপর আপডেট ইনস্টল হবে, সেটিংস থেকে যাবে।

## GitHub থেকে আপডেট (ইন-অ্যাপ আপডেটার)

অ্যাপটি GitHub Releases থেকে নিজে আপডেট খুঁজতে, ডাউনলোড করতে ও ইনস্টল করতে পারে।

**একবারের সেটআপ (ফোনে):**

1. অ্যাপ খুলে **Settings** ট্যাবে যান, **Updates** অংশে আপনার GitHub রিপোজিটরি
   `MRShaonY/battery-saver-shaon` আগে থেকেই সেট করা আছে — কিছু লিখতে হবে না।
   অন্য রিপোজিটরি ব্যবহার করতে চাইলে `owner/repo` আকারে লিখে **Save repository**
   চাপুন। পুরো লিংক (`https://github.com/owner/repo`) দিলেও চলবে।
2. **Check for updates** চাপুন। নতুন সংস্করণ থাকলে ডায়ালগ আসবে — সংস্করণ ও
   release notes দেখে **Download & install** চাপুন। ডাউনলোডের অগ্রগতি দেখাবে,
   তারপর ফোনের ইনস্টলার খুলবে।
3. প্রথমবার ফোন "Install unknown apps" অনুমতি চাইতে পারে: Settings-এ গিয়ে
   Battery Saver Shaon-এর জন্য অনুমতি দিন, ফিরে এসে Settings ট্যাবের
   **Install downloaded update** বোতাম চাপুন।
4. এরপর থেকে অ্যাপ খুললেই নিজে থেকে আপডেট খুঁজবে (সর্বোচ্চ ৬ ঘণ্টায় একবার,
   শুধু ইন্টারনেট থাকলে; নতুন কিছু না থাকলে কিছু দেখাবে না)।

**GitHub-এ নতুন সংস্করণ প্রকাশের নিয়ম (খুব গুরুত্বপূর্ণ):**

- রিপোজিটরি **PUBLIC** হতে হবে। Private রিপো হলে লগইন ছাড়া ডাউনলোড হবে না,
  আর অ্যাপে কোনো GitHub token রাখা হয় না (রাখা উচিতও নয়)।
- প্রতিটি Release-এর **tag** হতে হবে `vX.Y` আকারে এবং অ্যাপের versionName-এর
  সঙ্গে মিলতে হবে — যেমন versionName 1.9 হলে tag হবে `v1.9`।
- Release-এ APK ফাইলটি **`BatterySaverShaon.apk`** নামে attach করতে হবে।
- APK অবশ্যই **একই signing keystore** দিয়ে সাইন করা হতে হবে, নাহলে ফোন
  আপডেট ইনস্টল করতে দেবে না। `debug.keystore` ফাইলটি কখনো GitHub-এ তুলবেন না
  (এটি .gitignore-এ বাদ দেওয়া আছে) এবং যত্নে নিজের কাছে রাখুন — হারালে
  ভবিষ্যতের আপডেট পুরনো অ্যাপের উপর ইনস্টল হবে না।
- Release notes-এ যা লিখবেন, তার প্রথম অংশ আপডেট ডায়ালগে দেখাবে।

**প্রকাশের ধাপ:** সোর্স কোড রিপোতে push করুন → GitHub-এ Releases → "Draft a new
release" → tag `v1.9` (নতুন) → শিরোনাম ও notes লিখুন → `BatterySaverShaon.apk`
attach করুন → "Publish release"। এরপর ফোনের অ্যাপে Check for updates চাপলেই
নতুন সংস্করণ আসবে।

## সবচেয়ে গুরুত্বপূর্ণ নিরাপত্তা প্রতিশ্রুতি

- **Settings, আনইনস্টলার, লঞ্চার (Home screen), কীবোর্ড, ডায়ালার/টেলিকম, জরুরি কল, System UI
  এবং এই অ্যাপটি নিজে কখনোই ব্লক করা হয় না।** আপনি সবসময় Settings-এ ঢুকতে ও অ্যাপটি
  আনইনস্টল করতে পারবেন।
- সেভার স্ক্রিন থেকে বের হওয়া সবসময় সম্ভব: নিচের লাল বোতামটি **৩ সেকেন্ড চেপে ধরে রাখুন**,
  তারপর নিশ্চিত করুন। কোনো PIN নেই, আটকে যাওয়ার ব্যবস্থা নেই।
- নোটিফিকেশনে সবসময় **“বন্ধ করুন”** বোতাম থাকে।
- ফোন রিস্টার্ট হলে সেভার মোড নিজে থেকে আবার চালু হয় না।
- অ্যাপ ক্র্যাশ করলে বা সার্ভিস বন্ধ হয়ে গেলে, পরের বার অ্যাপ খুললেই উজ্জ্বলতা, স্ক্রিন টাইমআউট
  ও Do Not Disturb আগের অবস্থায় ফিরিয়ে দেওয়া হয়।
- ব্যাকগ্রাউন্ড প্রসেস সীমিত করা হয় সর্বোচ্চ প্রতি ৩ মিনিটে একবার, শুধু অনুমোদিত নয় এমন
  ব্যবহারকারীর অ্যাপের ক্ষেত্রে; Samsung/সিস্টেমের জরুরি অ্যাপে হাত দেওয়া হয় না।

## মোডসমূহ (মোড ১–৪ + কাস্টম মোড + General Mode + Selected Apps Mode)

1. **মোড ১: শুধু ON — কিছুই চলবে না**
   কালো স্ক্রিনে শুধু ঘড়ি ও ব্যাটারির শতাংশ, সর্বনিম্ন উজ্জ্বলতা, সম্পূর্ণ নীরব
   (Do Not Disturb), অনুমোদিত নয় এমন অ্যাপ খুলতে গেলে সেভার স্ক্রিনে ফিরিয়ে আনা,
   ব্যাকগ্রাউন্ড প্রসেস সীমিত করা। জরুরি কল সবসময় করা যাবে, তবে সম্পূর্ণ নীরব থাকায়
   অ্যালার্মও বাজবে না — অ্যালার্ম দরকার হলে মোড ২ বা ৩ ব্যবহার করুন।
   সবচেয়ে গভীর সাশ্রয়ের জন্য এর সঙ্গে **Airplane mode** এবং Samsung-এর
   **Maximum power saving (Limit apps and Home screen)** চালু করুন।
2. **মোড ২: শুধু ইনকামিং কল** — নেটওয়ার্ক চালু, শুধু কল আসবে; বাকি সব সীমিত।
3. **মোড ৩: শুধু কল আসা-যাওয়া** — ডায়ালার থেকে কল করাও যাবে।
4. **মোড ৪: ইন্টারনেট + বেছে দেওয়া অ্যাপ** — আপনি যেসব অ্যাপে টিক দেবেন
   (যেমন শুধু WhatsApp, Facebook নয়) কেবল সেগুলোই ব্যাকগ্রাউন্ডে চলতে ও খুলতে পারবে।
5. **কাস্টম মোড: বেছে দেওয়া ১-২টি অ্যাপই চলবে, বাকি সব বন্ধ** — আপনি নিজে ঠিক করে
   দেবেন কোন কোন অ্যাপ চলবে। টিক দেওয়া অ্যাপ ছাড়া অন্য অ্যাপ খুলতে গেলে সেভার স্ক্রিনে
   ফিরিয়ে আনা হবে এবং ব্যাকগ্রাউন্ডে সীমিত করা হবে। তৈরি প্রিসেট আছে:
   **ট্যুর মোড — শুধু ক্যামেরা**, **শুধু WhatsApp**, **কল + ক্যামেরা**, **নিজের পছন্দ**।
   প্রিসেট বেছে নেওয়ার পরও টিক বদলাতে পারবেন। ইন্টারনেট চালু থাকবে নাকি বন্ধ রাখবেন,
   সেটা অ্যাপ বাছাই থেকে আলাদাভাবে বেছে নিতে পারবেন।

6. **General Mode — One app at a time (মোড ৬):** আপনি যে অ্যাপটি ব্যবহার করছেন শুধু
   সেটিই চলবে। অন্য অ্যাপে গেলে বা Home-এ ফিরলে আগের অ্যাপটি ব্যাকগ্রাউন্ডে যাওয়ার
   সঙ্গে সঙ্গে বন্ধ করে দেওয়া হবে; বাকি ব্যাকগ্রাউন্ড অ্যাপও নিয়মিত বন্ধ করা হবে।
   ইন্টারনেট ও কল চালু থাকবে, Do Not Disturb চালু হবে না, উজ্জ্বলতা/স্ক্রিন টাইমআউট
   বদলানো হবে না, আর কালো সেভার স্ক্রিন আসবে না। Usage access অনুমতি লাগবে।
   গান/নেভিগেশন/ডাউনলোড ব্যাকগ্রাউন্ডে চলবে না — অ্যাপ বদলালেই বন্ধ হবে।

## ট্যুরে শুধু ক্যামেরা (উদাহরণ)

ট্যুরে থাকলে শুধু ক্যামেরা চালিয়ে বাকি সব বন্ধ রাখলে ব্যাটারি অনেক বাঁচবে:

1. অ্যাপ খুলে উপরের **“ট্যুর মোড চালু করুন — শুধু ক্যামেরা”** বোতামে ট্যাপ করুন।
2. **“ইন্টারনেট বন্ধ রাখতে চাই”** বেছে নিন (ক্যামেরার ইন্টারনেট লাগে না)।
3. সেভার স্ক্রিনে **“ইন্টারনেট বন্ধের সেটিংস খুলুন”** থেকে Mobile data ও Wi-Fi বন্ধ করে
   দিন — কল তখনো আসবে। সবচেয়ে বেশি সাশ্রয়ে Airplane mode চালু করুন (তখন কলও আসবে না)
   এবং Samsung-এর Maximum power saving চালু রাখুন।
4. সেভার স্ক্রিনের বড় **ক্যামেরা** বোতামে ট্যাপ করে ছবি তুলুন। ক্যামেরা থেকে ছবি দেখার
   পথ বন্ধ করা হয় না; চাইলে “কোন অ্যাপ চলবে বেছে নিন” তালিকায় Gallery-তেও টিক দিতে
   পারবেন।
5. বের হতে সেভার স্ক্রিনের নিচের বোতামটি ৩ সেকেন্ড চেপে ধরে নিশ্চিত করুন।

## কোন অ্যাপ চলবে, যেকোনো সময় বদলানো

মূল স্ক্রিনের **“কোন অ্যাপ চলবে বেছে নিন”** অংশে সার্চ করে অ্যাপ খুঁজে টিক দিন বা তুলে
নিন; উপরে বেছে দেওয়া অ্যাপের সংখ্যা দেখায়। আপনার পছন্দ সংরক্ষিত থাকে। কাস্টম মোড ও
মোড ৪ — দুটোতেই এই তালিকা কাজ করে। কল, Settings, আনইনস্টল, কীবোর্ড ও জরুরি কল
সবসময়ই খোলা থাকে, এগুলোতে টিক দেওয়ার দরকার নেই।

## ইন্টারনেট চালু/বন্ধের পছন্দ

কাস্টম/প্রিসেট মোড চালু করার সময় অ্যাপ জিজ্ঞেস করবে ইন্টারনেট চালু থাকবে নাকি বন্ধ
রাখতে চান। সত্যি কথা: সাধারণ APK নিজে মোবাইল ডেটা/Wi-Fi/Airplane mode বন্ধ করতে
পারে না; বন্ধ রাখতে চাইলে সেভার স্ক্রিনের বোতাম থেকে সেটিংসে গিয়ে নিজে বন্ধ করতে
হবে। ট্যুর/ক্যামেরা মোডে ইন্টারনেট বন্ধ রাখাই সুপারিশ করা হয়।

## সত্যি কথা (Android-এর সীমাবদ্ধতা)

- সাধারণ APK — Play Store-এর বাইরে থেকে ইনস্টল করা হলেও — Android-এর সিস্টেম প্রসেস
  পুরোপুরি বন্ধ করতে পারে না, Airplane mode বা মোবাইল ডেটা নিজে থেকে টগল করতে পারে না।
  তাই মোড ১-এ Airplane mode আপনাকে নিজে চালু করতে হবে (অ্যাপে সেটিংস খোলার বোতাম আছে)।
  ADB দিয়ে বিশেষ অনুমতি দিলে অ্যাপটি নিজে Airplane mode টগল করতে পারবে (নিচে দেখুন)।
- Do Not Disturb-এ নির্দিষ্ট অ্যাপকে ছাড় দেওয়া সাধারণ অ্যাপের পক্ষে সম্ভব নয়; তাই মোড ৪-এ
  নোটিফিকেশন চালু থাকে, কিন্তু টিক না দেওয়া অ্যাপ ব্যাকগ্রাউন্ডে সীমিত থাকে।
- কোনো ভুয়া “এত % সাশ্রয় হবে” দাবি করা হয় না।

## ইনস্টল করার উপায়

**আপডেট (v1.3) — Play Protect ব্লক ঠিক করা হয়েছে:** আগের সংস্করণে Accessibility
সার্ভিস থাকায় Google Play Protect ইন্টারনেট থেকে নেওয়া APK-টি সরাসরি ব্লক করে দিচ্ছিল
(“App blocked to protect your device”), ইনস্টলই করা যাচ্ছিল না। v1.3-তে Accessibility
সম্পূর্ণ সরিয়ে দেওয়া হয়েছে; অন্য অ্যাপ আটকানোর গার্ড এখন **ব্যবহারের তথ্যের অনুমতি
(Usage access)** দিয়ে কাজ করে, যা আপনি নিজে Settings থেকে দেবেন। তাই এখন ইনস্টল
হওয়ার কথা। Play Protect তবু সাধারণ “অজানা অ্যাপ” সতর্কতা দেখাতে পারে — তখন
“Install anyway / তবু ইনস্টল করুন” বেছে নিন; Play Store-এর বাইরের অ্যাপের ক্ষেত্রে
এটি স্বাভাবিক। একই key দিয়ে সাইন করা, Publisher নাম Muse-ই আছে, তাই আগের সংস্করণ
ইনস্টল থাকলে তার উপরেই আপডেট হবে এবং সেটিংস থেকে যাবে।

1. `BatterySaverShaon.apk` ফাইলটি ফোনে নিন (ডাউনলোড/কপি করুন)।
2. ফাইলটিতে ট্যাপ করুন। “অজানা উৎস থেকে ইনস্টল” (Install unknown apps) অনুমতি চাইলে,
   যে অ্যাপ দিয়ে ফাইলটি খুলেছেন (যেমন My Files বা ব্রাউজার) সেটির জন্য অনুমতি দিন।
3. Play Protect সতর্কতা দেখালে “Install anyway / তবু ইনস্টল করুন” বেছে নিন
   (এটি আপনার নিজের জন্য বানানো APK, Play Store-এ নেই বলে এমন সতর্কতা স্বাভাবিক)।
4. অ্যাপ খুলে মোড বেছে নিন। ভালো ফল পেতে “অনুমতি সেটআপ” অংশের অনুমতিগুলো দিন:
   - **Do Not Disturb অনুমতি** — কল ছাড়া বাকি নীরব রাখতে।
   - **সিস্টেম সেটিং বদলের অনুমতি** — উজ্জ্বলতা ও স্ক্রিন টাইমআউট কমাতে।
   - **ব্যবহারের তথ্যের অনুমতি (Usage access)** — অন্য অ্যাপ খোলা আটকাতে (গার্ড)। অ্যাপের
     “অনুমতি সেটআপ” অংশের বোতাম থেকে Settings-এ গিয়ে Battery Saver Shaon-কে অনুমতি দিন।
     এটি Settings/আনইনস্টল কখনো ব্লক করে না। অনুমতি না দিলেও সেভার চলবে (কালো স্ক্রিন,
     নীরব, উজ্জ্বলতা কম, ব্যাকগ্রাউন্ড সীমিত), শুধু অন্য অ্যাপ সামনে এলে ফিরিয়ে আনা যাবে না।
   - **Battery optimisation থেকে ছাড়** — সার্ভিসটি টিকে থাকতে।
   - বাকিগুলো ঐচ্ছিক। কোনো অনুমতি না দিলে সেই অংশ বাদ যাবে, অ্যাপ ক্র্যাশ করবে না।

## Samsung Galaxy S24 Ultra-র নিজস্ব Power saving

Settings > Battery > Power saving চালু করুন। অপশনগুলো: Turn off Always On Display,
Limit CPU speed to 70%, Decrease brightness, Turn off 5G। সবচেয়ে গভীর সাশ্রয়ের জন্য
**Limit apps and Home screen (Maximum power saving)**। এ ছাড়া
Settings > Battery > Background usage limits-এ অপ্রয়োজনীয় অ্যাপ Sleeping apps-এ রাখুন।
One UI-এর সংস্করণ অনুযায়ী লেবেল কিছুটা বদলাতে পারে।

Developer options-এ Background process limit কমিয়েও (At most 1 process) ব্যাকগ্রাউন্ড
সীমিত করা যায়; স্বাভাবিক অবস্থায় ফিরতে Standard limit করে দেবেন।

## আনইনস্টল করার উপায়

Settings > Apps > Battery Saver Shaon > Uninstall।

- ব্যবহারের তথ্য (Usage access) অনুমতি দিয়ে থাকলে চাইলে আগে Settings > Apps >
  Special access > Usage access থেকে Battery Saver Shaon-এর অনুমতি বন্ধ করুন;
  Do Not Disturb অনুমতি তুলতে
  Settings > Notifications > Do Not Disturb access দেখুন।
- কোনো কারণে সমস্যা হলে ফোন **Safe Mode**-এ চালু করে (Power বোতাম চেপে ধরে
  Power off-এ লং-প্রেস > Safe mode) অ্যাপটি আনইনস্টল করা যাবে।
- Device Owner (নিচের উন্নত অপশন) চালু করে থাকলে আগে অ্যাপের ভিতরের
  “সব unsuspend করুন ও Device Owner সরান” বোতামটি চাপুন, তারপর আনইনস্টল করুন।

## উন্নত (ঐচ্ছিক, ডিফল্টভাবে বন্ধ): Device Owner

শুধুমাত্র অভিজ্ঞ ব্যবহারকারীর জন্য। Device Owner হিসেবে সেটআপ করা থাকলে এবং অ্যাপের
ভিতরের অপশনটি চালু করলে অন্য অ্যাপ সত্যিই suspend করা যায়।

সতর্কতা: সেটআপে কম্পিউটার ও ADB লাগে, সাধারণত ফোনে কোনো অ্যাকাউন্ট থাকা চলবে না
(অ্যাকাউন্ট সরাতে হতে পারে), এবং সরানো কঠিন হতে পারে। আনইনস্টল করতে না পারার ঝুঁকি
এড়াতে সাধারণ ব্যবহারে এটি চালু করবেন না।

```
adb shell dpm set-device-owner com.muse.batterysaver/.AdminReceiver
```

ঐচ্ছিক: Airplane mode নিজে থেকে টগল করার অনুমতি:

```
adb shell pm grant com.muse.batterysaver android.permission.WRITE_SECURE_SETTINGS
```

## নিজে বিল্ড করা

Gradle/AndroidX ছাড়া, শুধু JDK 17 ও Android SDK (platform android-34, build-tools 34.0.0)
দিয়ে ম্যানুয়াল পাইপলাইনে বিল্ড করা যায়:

```
export ANDROID_HOME=$HOME/workspace/android-sdk
./build.sh
```

APK তৈরি হবে `~/workspace/your_files/battery-saver-android/BatterySaverShaon.apk`-তে।
সাইন করা হয় স্থানীয় debug keystore দিয়ে; আপডেট ইনস্টল করতে একই keystore লাগবে,
তাই `debug.keystore` ফাইলটি যত্নে রাখুন (এটি কারো সঙ্গে শেয়ার করবেন না)।


---

## English summary

**Battery Saver Shaon 1.11** — extreme battery saver APK for Samsung Galaxy S24 Ultra
(and other Android 8.0+ phones), sideloaded outside the Play Store.
Package `com.muse.batterysaver`, publisher **Muse**.

- **English UI with bottom tabs:** Home (battery %, status, Start/Stop, Tour card),
  Modes (mode cards), Apps (presets, search, icon app picker), Settings
  (permissions, internet choice, updates, Device Owner, About). No single long
  scrolling page; only the app list scrolls.
- **Modes:** (1) Just ON, nothing runs; (2) incoming calls only; (3) calls in & out;
  (4) internet + only your chosen apps; (5) Custom — only your chosen one or two
  apps run (Tour preset: Camera only), everything else blocked/background-limited;
  (6) **General Mode — One app at a time:** only the app you are using runs; when
  you leave an app it is closed, and other background apps are closed too. Internet
  and calls stay on, no black saver screen, no Do Not Disturb — use the phone
  normally. Needs Usage access. Warning: background music, navigation and downloads
  stop when you switch apps. Closing background apps is best-effort: Android may
  restart some apps/services, and system apps are not closed, for stability;
  (7) **Selected Apps Mode:** choose 2-4 apps to keep open (maximum 4, shown as
  x/4 selected in the Apps tab; a 5th tick asks you to deselect one first).
  Only those apps stay open in the foreground and background with the internet
  on and basic calls always allowed; everything else is background-closed and
  cannot be opened. The selection is separate from Custom / Mode 4, so an
  older Custom selection of more than 4 apps is preserved. Needs Usage access.
- **Safety:** Settings, uninstaller, launcher, keyboard, dialer, System UI and
  emergency calls are never blocked. Exit any time by press-and-holding the exit
  button for 3 seconds. No auto-restart after reboot; brightness, screen timeout
  and Do Not Disturb are restored on exit. Device Owner suspension is off by default.
- **Guided setup (v1.9):** 7-step permission wizard on first launch/update
  (Notifications, Usage access, battery exemption, DND, write settings,
  install unknown apps, Shizuku) with x/7 progress on Home; modes refuse to
  start without Usage access instead of running a broken guard.
- **Restricted settings fix (v1.11):** if the Usage access toggle is greyed
  out ("Controlled by restricted setting" / "App was denied access"), open
  App info > three dots (top right) > Allow restricted settings > Allow, then
  turn on Usage access. The setup wizard explains this and has an
  Open App info button.
- **Guard:** Usage access (no Accessibility/SMS/notification-listener, so Play
  Protect does not hard-block installation).
- **In-app updates via GitHub Releases:** the repository is preset to
  `MRShaonY/battery-saver-shaon`, so just tap **Check for updates** in
  Settings > Updates (you can still change it to another public `owner/repo`; a
  repository you saved earlier is kept) (also auto-checked on
  open, at most once per 6 hours, online only). A newer release shows a dialog with
  version and release notes; **Download & install** downloads the APK with progress
  and opens the system installer. The repository must be **public** (no token is
  embedded), each release must be tagged `vX.Y` matching the app versionName and
  attach the APK as `BatterySaverShaon.apk`, signed with the same keystore.
  Never commit the keystore to GitHub.
- **Honest limits:** a normal APK cannot fully stop system processes or toggle
  Airplane mode/mobile data itself; combine with Samsung Maximum power saving
  (Limit apps and Home screen) and Airplane mode for the deepest saving.
