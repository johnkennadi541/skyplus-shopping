package com.skyplus.shopping.auth

/**
 * The session, in one place: who is signed in, and for how long.
 *
 * Everything else in the app asks this object rather than reading the token store directly, so
 * "refresh when stale" cannot be forgotten in one screen and remembered in another.
 */
object CognitoSignIn {

    /** A usable ID token: refreshed when the 60-minute one is close to expiring. */
    suspend fun validIdToken(store: AuthTokenStore): String? {
        val tokens = store.tokens() ?: return null
        if (tokens.isFresh()) return tokens.idToken
        val refresh = tokens.refreshToken ?: return null
        return CognitoAuth.refresh(refresh).getOrNull()?.also { store.save(it) }?.idToken
    }

    fun isSignedIn(store: AuthTokenStore): Boolean = store.tokens() != null

    fun signOut(store: AuthTokenStore) {
        store.clear()
    }
}
