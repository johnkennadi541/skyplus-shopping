package com.skyplus.shopping.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.UUID

/**
 * The two halves of sign-in, kept together so the flow cannot be half-implemented.
 *
 * [start] leaves the app; [complete] comes back. Between them the user is in a browser, which may
 * outlive this process — so everything the return trip needs is written down before the browser
 * opens, not held in memory.
 */
object CognitoSignIn {

    fun isConfigured(): Boolean = CognitoAuth.isConfigured

    /**
     * Opens the Cognito hosted UI in the browser.
     *
     * Returns false when the build has no Cognito values, so the button can say so instead of
     * opening a blank page.
     */
    fun start(context: Context, store: AuthTokenStore): Boolean {
        if (!isConfigured()) return false
        val pkce = CognitoAuth.newPkce()
        val state = UUID.randomUUID().toString()
        store.saveVerifierForState(state, pkce.verifier)

        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(CognitoAuth.authorizeUrl(pkce, state)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Finishes the flow: code plus verifier become tokens, or nothing happens at all. */
    suspend fun complete(
        context: Context,
        store: AuthTokenStore,
        uri: Uri?,
    ): Result<CognitoAuth.Tokens> {
        val (state, code) =
            CognitoAuth.stateAndCode(uri)
                ?: return Result.failure(IllegalArgumentException("Not a sign-in redirect"))
        val verifier =
            store.takeVerifierForState(state)
                ?: return Result.failure(IllegalStateException("No verifier for this sign-in attempt"))

        return CognitoAuth.exchangeCode(code, verifier).onSuccess { store.save(it) }
    }

    /** A usable ID token: refreshed when the 60-minute one is close to expiring. */
    suspend fun validIdToken(store: AuthTokenStore): String? {
        val tokens = store.tokens() ?: return null
        if (tokens.isFresh()) return tokens.idToken
        val refresh = tokens.refreshToken ?: return null
        return CognitoAuth.refresh(refresh).getOrNull()?.also { store.save(it) }?.idToken
    }

    fun signOut(store: AuthTokenStore) {
        store.clear()
    }
}
