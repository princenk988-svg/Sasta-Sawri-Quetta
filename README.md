# Sasta Sawari Quetta — Android v0.6 (DEMO)

This is an Android WebView wrapper around the v0.5 HTML customer + driver prototype. It uses AndroidX WebViewAssetLoader to serve the local HTML under a secure HTTPS origin so WebView geolocation permission can be requested. Leaflet map tiles and Leaflet CDN require internet. Rides and accounts are demo data stored on the device, not a live ride-hailing service.

## Build APK using only an Android phone
1. In Chrome open github.com, sign in, and create a **private** repository, e.g. `sasta-sawari-demo`.
2. Upload the **contents of this ZIP**, preserving directories (GitHub mobile web upload can be cumbersome; use a Git client or upload files through GitHub's web interface in desktop-site mode). Do not upload the ZIP as one file.
3. Open repository > Actions > **Build Sasta Sawari APK** > Run workflow. (A push to main also starts it.)
4. When the build succeeds, open the workflow run > Artifacts > **SastaSawari-v06-debug-apk** and download it.
5. Extract downloaded artifact ZIP in Files, tap `app-debug.apk`, and allow installation from that source if prompted. Turn off that permission afterwards.

This source package is **not itself an APK**. Building requires a GitHub account and access to GitHub Actions; service limits and policy may apply. Do not publish debug APK to Play Store. Debug builds are not production signed. Before real operations implement authenticated backend, driver verification, privacy policy, road routing, fare rules, and safety checks.

If Android build reports errors, share the build log for correction.
