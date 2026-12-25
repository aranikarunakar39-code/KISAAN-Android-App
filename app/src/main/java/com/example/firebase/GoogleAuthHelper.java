package com.example.firebase;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.CancellationSignal;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.example.R;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * Interactive Google Sign-In via Jetpack Credential Manager exclusively.
 * Optional for farmers to enable private Firestore cloud backup & sync while
 * preserving KISAAN's password-free local phone login.
 * Never uses anonymous or email/password auth.
 */
public final class GoogleAuthHelper {
    private static final String TAG = "Auth";

    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onCancelled();
        void onError(String message);
    }

    private GoogleAuthHelper() {
    }

    public static FirebaseUser getCurrentUser() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (Exception e) {
            return null;
        }
    }

    private static Activity findActivity(Context context) {
        Context cur = context;
        while (cur instanceof ContextWrapper) {
            if (cur instanceof Activity) return (Activity) cur;
            cur = ((ContextWrapper) cur).getBaseContext();
        }
        return null;
    }

    public static void signInWithGoogle(Context context, AuthCallback callback) {
        Activity activity = findActivity(context);
        if (activity == null) {
            callback.onError("Unable to launch Google Sign-In without an Activity context.");
            return;
        }
        String clientId;
        try {
            clientId = context.getString(R.string.default_web_client_id);
        } catch (Exception e) {
            callback.onError("Google Sign-In configuration missing: default_web_client_id not found.");
            return;
        }

        // Single credential option per request (responsive on Android 16 / API 36)
        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        CredentialManager credentialManager = CredentialManager.create(context);
        credentialManager.getCredentialAsync(
                activity,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        Credential cred = response.getCredential();
                        if (cred instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(cred.getType())) {
                            try {
                                String idToken = GoogleIdTokenCredential.createFrom(cred.getData()).getIdToken();
                                FirebaseAuth.getInstance()
                                        .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                                        .addOnSuccessListener(authResult -> callback.onSuccess(authResult.getUser()))
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "Firebase Google credential sign-in failed", e);
                                            callback.onError(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Sign-in failed.");
                                        });
                            } catch (Exception e) {
                                Log.e(TAG, "Failed to parse Google ID token", e);
                                callback.onError("Invalid Google credential.");
                            }
                        } else {
                            callback.onError("Unexpected credential type.");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: " + e.getMessage(), e);
                            callback.onCancelled();
                        } else {
                            Log.e(TAG, "Google Sign-In failed", e);
                            callback.onError(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Google Sign-In failed.");
                        }
                    }
                }
        );
    }

    public static void signOut(Context context, Runnable onComplete) {
        CredentialManager credentialManager = CredentialManager.create(context);
        credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                new CancellationSignal(),
                ContextCompat.getMainExecutor(context),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) {
                        FirebaseAuth.getInstance().signOut();
                        if (onComplete != null) onComplete.run();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(TAG, "Failed to clear credential state: " + e.getMessage());
                        FirebaseAuth.getInstance().signOut();
                        if (onComplete != null) onComplete.run();
                    }
                }
        );
    }
}
