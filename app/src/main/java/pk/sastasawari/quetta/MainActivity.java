package pk.sastasawari.quetta;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;

import java.util.Collections;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView webView;
    private FirebaseAuth auth;
    private String verificationId;

    private GeolocationPermissions.Callback pendingCallback;
    private String pendingOrigin;

    private static final int LOCATION_REQUEST = 77;

    private static final String HOME =
        "https://appassets.androidplatform.net/assets/index.html";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();

        webView = new WebView(this);
        setContentView(webView);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setGeolocationEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);

        final WebViewAssetLoader loader =
            new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/",
                new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView.setWebViewClient(new WebViewClientCompat() {

            @Override
            public WebResourceResponse shouldInterceptRequest(
                WebView view, WebResourceRequest request) {

                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view, WebResourceRequest request) {

                return request.isForMainFrame()
                    && !HOME.equals(request.getUrl().toString());
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public void onGeolocationPermissionsShowPrompt(
                String origin,
                GeolocationPermissions.Callback callback) {

                android.net.Uri uri = android.net.Uri.parse(origin);

                boolean trusted =
                    "https".equalsIgnoreCase(uri.getScheme())
                    && "appassets.androidplatform.net"
                        .equalsIgnoreCase(uri.getHost());

                if (!trusted) {
                    callback.invoke(origin, false, false);
                    return;
                }

                boolean fine = checkSelfPermission(
                    Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;

                boolean coarse = checkSelfPermission(
                    Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;

                if (fine || coarse) {
                    callback.invoke(origin, true, false);
                } else {
                    pendingCallback = callback;
                    pendingOrigin = origin;

                    requestPermissions(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    }, LOCATION_REQUEST);
                }
            }
        });

        if (WebViewFeature.isFeatureSupported(
            WebViewFeature.WEB_MESSAGE_LISTENER)) {

            WebViewCompat.addWebMessageListener(
                webView,
                "AndroidAuth",
                Collections.singleton(
                    "https://appassets.androidplatform.net"),
                (view, message, origin, isMainFrame, reply) -> {

                    if (!isMainFrame) return;

                    try {
                        JSONObject data =
                            new JSONObject(message.getData());

                        String action = data.optString("action");

                        if ("sendOTP".equals(action)) {
                            sendOTP(data.optString("phone"));
                        } else if ("verifyOTP".equals(action)) {
                            verifyOTP(data.optString("code"));
                        } else if ("logout".equals(action)) {
                            auth.signOut();
                            verificationId = null;
                            notifyPage("logout", "");
                        } else if ("session".equals(action)) {
                            if (auth.getCurrentUser() != null) {
                                notifyPage("verified",
                                    auth.getCurrentUser().getPhoneNumber());
                            } else {
                                notifyPage("logout", "");
                            }
                        }

                    } catch (Exception e) {
                        notifyPage("error", "Invalid request");
                    }
                }
            );
        }

        webView.loadUrl(HOME);
    }

    private void sendOTP(String phone) {

        if (phone.matches("03[0-9]{9}")) {
            phone = "+92" + phone.substring(1);
        }

        if (!phone.matches("\\+923[0-9]{9}")) {
            notifyPage("error", "Enter a valid Pakistani mobile number");
            return;
        }

        verificationId = null;

        PhoneAuthOptions options =
            PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(this)
            .setCallbacks(
                new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

                    @Override
                    public void onVerificationCompleted(
                        PhoneAuthCredential credential) {

                        signIn(credential);
                    }

                    @Override
                    public void onVerificationFailed(
                        FirebaseException e) {

                        notifyPage("error",
                            "OTP failed: " + e.getLocalizedMessage());
                    }

                    @Override
                    public void onCodeSent(
                        String id,
                        PhoneAuthProvider.ForceResendingToken token) {

                        verificationId = id;
                        notifyPage("otpSent", "OTP sent successfully");
                    }
                }
            ).build();

        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void verifyOTP(String code) {

        if (verificationId == null) {
            notifyPage("error", "Request OTP first");
            return;
        }

        if (!code.matches("[0-9]{6}")) {
            notifyPage("error", "Enter the 6-digit OTP");
            return;
        }

        PhoneAuthCredential credential =
            PhoneAuthProvider.getCredential(verificationId, code);

        signIn(credential);
    }

    private void signIn(PhoneAuthCredential credential) {

        auth.signInWithCredential(credential)
            .addOnCompleteListener(this, task -> {

                if (task.isSuccessful()
                    && auth.getCurrentUser() != null) {

                    verificationId = null;

                    notifyPage("verified",
                        auth.getCurrentUser().getPhoneNumber());

                } else {
                    notifyPage("error",
                        "Verification failed. Check OTP and try again.");
                }
            });
    }

    private void notifyPage(String event, String value) {

        runOnUiThread(() -> {
            if (webView == null || isDestroyed()) return;

            String js =
                "if(window.onFirebaseAuth){" +
                "window.onFirebaseAuth(" +
                JSONObject.quote(event) + "," +
                JSONObject.quote(value == null ? "" : value) +
                ");}";

            webView.evaluateJavascript(js, null);
        });
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode,
        String[] permissions,
        int[] grantResults) {

        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults);

        if (requestCode == LOCATION_REQUEST
            && pendingCallback != null) {

            boolean granted = false;

            for (int result : grantResults) {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    granted = true;
                }
            }

            pendingCallback.invoke(pendingOrigin, granted, false);

            pendingCallback = null;
            pendingOrigin = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
