# Artspace Website

This folder contains the self-contained web landing page and shared-post viewer for **Artspace** (`com.aistudio.artspace.kvnqwr`).

## What it does
- **Shared post links (`/post/{id}` & `/p/{id}`):** Opens a protected preview card when someone clicks a link shared from the Android app instead of sending raw image files.
- **Direct app launch:** Tapping **Open in Artspace App** launches `artspace://post/{id}` directly into that post if the user has Artspace installed.
- **Instant install hub:** Shows **Google Play Store**, **Direct Android APK**, and **Other Platforms** download buttons wired to `config.js`.
- **1,200+ artwork browser:** Lets visitors browse, search, and filter the curated Artspace gallery right in the browser.

## 1. Set your published download links
Edit `website/config.js` and paste your live store or APK URLs:
```js
downloads: {
  androidApkUrl: "https://.../Artspace.apk",
  googlePlayUrl: "https://play.google.com/store/apps/details?id=com.aistudio.artspace.kvnqwr",
  otherPlatformUrl: "https://..."
}
```

## 2. Enable verified Android App Links
1. Replace `REPLACE_WITH_YOUR_RELEASE_SIGNING_SHA256_FINGERPRINT` in `website/.well-known/assetlinks.json` with your app's release signing SHA-256 fingerprint (from Google Play Console → App integrity or `keytool -list -v`).
2. Keep `hosting.ignore` allowing `.well-known/assetlinks.json` to be deployed as `application/json`.

## 3. Deploy the website
- **GitHub Pages (Automatic):** Included at `.github/workflows/deploy-website.yml`. In your GitHub repo go to **Settings → Pages → Build and deployment → Source** and pick **GitHub Actions**. Every push touching `website/` automatically publishes it (including `/post/{id}` routing and `.well-known/assetlinks.json`).
- **Firebase Hosting** (preconfigured in `firebase.json` for `https://gen-lang-client-0132589539.web.app`):
  ```bash
  firebase deploy --only hosting
  ```
- **Or any static host** (Netlify, Vercel, Cloudflare Pages): upload the `website/` folder with SPA fallback to `index.html`. If you publish on a GitHub Pages URL or custom domain, update `WEB_BASE_URL` and `WEB_HOST` in `app/src/main/java/com/example/data/ShareLinkHelper.kt`, the `android:host` in `app/src/main/AndroidManifest.xml`, and `webBaseUrl` in `website/config.js`.
