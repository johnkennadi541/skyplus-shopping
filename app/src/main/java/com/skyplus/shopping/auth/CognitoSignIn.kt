package com.skyplus.shopping.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.util.UUID

/**
 * The two halves of sign-in, kept together so the flow cannot be half-implemented.
 *
 * [start] leaves the app; [complete] comes back. Between them the user is in a browser, which may
 * outlive this process — so everything the return trip needs is written down before the browser
 * opens, not held in memory.
 */
object CognitoSignIn {

    private const val TAG = "SkyplusCognito"

    /**
     * Why a sign-in failed, in terms a person can act on.
     *
     * A generic "sign-in failed" is the worst possible message here: every cause has a different
     * fix, and the user is the only one who can do three of them.
     */
    enum class Failure {
        /** The redirect was not ours, or arrived without a state or code. */
        NOT_A_REDIRECT,

        /** The PKCE verifier for this attempt is gone: the flow was abandoned or the app was killed. */
        ATTEMPT_EXPIRED,

        /** Cognito refused the exchange — usually the code was already used, or Google is not set up. */
        REFUSED,

        /** No connection, or the request timed out. */
        NETWORK,
    }

    /** The result of finishing a sign-in, with the failure named rather than guessed at. */
    sealed interface Outcome {
        data class Success(val tokens: CognitoAuth.Tokens) : Outcome

        data class Failed(val failure: Failure, val detail: String?) : Outcome
    }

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

    /** Finishes the flow: code plus verifier become tokens, or the reason is named. */
    suspend fun complete(context: Context, store: AuthTokenStore, uri: Uri?): Outcome {
        val (state, code) =
            CognitoAuth.stateAndCode(uri)
                ?: return Outcome.Failed(Failure.NOT_A_REDIRECT, uri?.toString())

        // Cognito sends ?error=access_denied when the user cancels on the Google screen; that
        // arrives with a state but no code, which the check above already turns into a clear name.
        val verifier =
            store.takeVerifierForState(state)
                ?: return Outcome.Failed(Failure.ATTEMPT_EXPIRED, "no verifier for state $state")

        return CognitoAuth.exchangeCode(code, verifier).fold(
            onSuccess = {
                store.save(it)
                Outcome.Success(it)
            },
            onFailure = { error ->
                val detail = error.message.orEmpty()
                val failure =
                    if (detail.contains("refused", ignoreCase = true)) Failure.REFUSED
                    else Failure.NETWORK
                Log.w(TAG, "token exchange failed: $detail")
                Outcome.Failed(failure, detail)
            },
        )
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
