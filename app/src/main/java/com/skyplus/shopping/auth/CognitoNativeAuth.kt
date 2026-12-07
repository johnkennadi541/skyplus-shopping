package com.skyplus.shopping.auth

import android.util.Log
import com.skyplus.shopping.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Native Cognito sign-up and passwordless sign-in, without Amplify and without the Hosted UI.
 *
 * The user-facing Cognito operations (`SignUp`, `ConfirmSignUp`, `InitiateAuth`,
 * `RespondToAuthChallenge`) are **public** endpoints: they are secured by the app client id, not by
 * AWS credentials, so this needs no SigV4 signing and no AWS SDK. The call is a JSON POST with an
 * `X-Amz-Target` header, which is all this file does.
 *
 * Choice-based sign-in (`USER_AUTH`, enabled on this app client as `ALLOW_USER_AUTH`) is what makes
 * a passwordless flow possible:
 * - Sign-up: `SignUp` with a random password the user never sees, then `ConfirmSignUp` with the
 *   emailed or texted code.
 * - Sign-in afterwards: `InitiateAuth` with `USER_AUTH` and `PREFERRED_CHALLENGE`, then
 *   `RespondToAuthChallenge` with the code the user typed.
 *
 * The random password is deliberate: Cognito still requires a password at sign-up, and a generated
 * one means the account cannot be entered by password at all — the code is the only way in.
 */
object CognitoNativeAuth {

    private const val TAG = "SkyplusCognito"
    private const val REGION = "ap-south-1"
    private const val CLIENT_ID = BuildConfig.COGNITO_CLIENT_ID

    private val endpoint: String
        get() = "https://cognito-idp.$REGION.amazonaws.com/"

    /** Which code Cognito should send. Both are enabled by ALLOW_USER_AUTH on this client. */
    enum class Channel(val challenge: String) {
        EMAIL("EMAIL_OTP"),
        SMS("SMS_OTP"),
    }

    /** What the caller should do next. The flow is a conversation, so the reply names the step. */
    sealed interface Step {
        /** A code was sent. Show the six-digit field. */
        data class CodeSent(val username: String, val channel: Channel, val signUp: Boolean) : Step

        /** Signed in. */
        data class SignedIn(val tokens: CognitoAuth.Tokens) : Step

        /** Cognito needs something else before it can continue. */
        data class Failed(val reason: Reason, val detail: String?) : Step
    }

    /**
     * Failure reasons that need different words on screen.
     *
     * `USER_NOT_FOUND` and `ALREADY_EXISTS` are the two the flow branches on: the first means "sign
     * up instead", the second means "sign in instead". Collapsing them into one message would leave
     * the user stuck on a screen with no way forward.
     */
    enum class Reason {
        USER_NOT_FOUND,
        ALREADY_EXISTS,
        CODE_WRONG,
        CODE_EXPIRED,
        RATE_LIMITED,
        INVALID_INPUT,
        NETWORK,
        UNKNOWN,
    }

    /** True when the build has a client id, so the screen can say so instead of failing on tap. */
    val isConfigured: Boolean
        get() = CLIENT_ID.isNotBlank()

    // --- Sign up ---------------------------------------------------------------------------

    /**
     * Creates the account and asks Cognito to send the first code.
     *
     * `username` is the email or the phone in E.164 (`+919876543210`) — Cognito treats whichever is
     * given as the username, and `attributes` tells it which attribute to verify.
     */
    suspend fun signUp(username: String, channel: Channel): Step =
        call("SignUp", signUpBody(username, channel))

    /** Confirms the account with the code, then signs in so the user does not type it twice. */
    suspend fun confirmSignUp(username: String, code: String, channel: Channel): Step {
        val confirmed = call("ConfirmSignUp", JSONObject().put("ClientId", CLIENT_ID)
            .put("Username", username).put("ConfirmationCode", code))
        if (confirmed is Step.Failed) return confirmed
        return signIn(username, channel)
    }

    // --- Sign in ---------------------------------------------------------------------------

    /** Starts a passwordless sign-in. `USER_AUTH` is the choice-based flow. */
    suspend fun signIn(username: String, channel: Channel): Step =
        call(
            "InitiateAuth",
            JSONObject()
                .put("ClientId", CLIENT_ID)
                .put("AuthFlow", "USER_AUTH")
                .put(
                    "AuthParameters",
                    JSONObject()
                        .put("USERNAME", username)
                        .put("PREFERRED_CHALLENGE", channel.challenge)
                )
        )

    /** Answers the challenge with the code the user typed. */
    suspend fun respondToChallenge(
        username: String,
        code: String,
        session: String?,
        channel: Channel,
    ): Step =
        call(
            "RespondToAuthChallenge",
            JSONObject()
                .put("ClientId", CLIENT_ID)
                .put("ChallengeName", "SELECT_CHALLENGE")
                .put(
                    "ChallengeResponses",
                    JSONObject()
                        .put("USERNAME", username)
                        .put(channel.challenge, code)
                )
                .apply { if (!session.isNullOrBlank()) put("Session", session) }
        )

    // --- Transport -------------------------------------------------------------------------

    private fun signUpBody(username: String, channel: Channel): JSONObject {
        // A password Cognito accepts but nobody knows: the account can only be entered by code.
        val throwaway = java.util.UUID.randomUUID().toString() + "Aa1!"
        val attribute =
            if (channel == Channel.EMAIL) "email" else "phone_number"
        return JSONObject()
            .put("ClientId", CLIENT_ID)
            .put("Username", username)
            .put("Password", throwaway)
            .put(
                "UserAttributes",
                org.json.JSONArray().put(
                    JSONObject().put("Name", attribute).put("Value", username)
                )
            )
    }

    private suspend fun call(target: String, body: JSONObject): Step =
        withContext(Dispatchers.IO) {
            val connection =
                (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 20_000
                    readTimeout = 20_000
                    setRequestProperty("Content-Type", "application/x-amz-json-1.1")
                    setRequestProperty("X-Amz-Target", "AWSCognitoIdentityProviderService.$target")
                }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (status !in 200..299) return@withContext failureFrom(status, text, target)

                parseSuccess(target, JSONObject(text), body)
            } catch (error: Exception) {
                Log.w(TAG, "$target failed: ${error.message}")
                Step.Failed(Reason.NETWORK, error.message)
            } finally {
                connection.disconnect()
            }
        }

    private fun parseSuccess(target: String, json: JSONObject, request: JSONObject): Step {
        json.optJSONObject("AuthenticationResult")?.let { result ->
            return Step.SignedIn(
                CognitoAuth.Tokens(
                    idToken = result.getString("IdToken"),
                    accessToken = result.getString("AccessToken"),
                    refreshToken = result.optString("RefreshToken").takeIf { it.isNotBlank() },
                    expiresAtMillis =
                        System.currentTimeMillis() + result.optLong("ExpiresIn", 3600L) * 1000L,
                )
            )
        }

        val challenge = json.optString("ChallengeName")
        if (challenge.isNotBlank()) {
            val username = request.optString("Username")
            val channel =
                if (json.toString().contains("SMS_OTP")) Channel.SMS else Channel.EMAIL
            return Step.CodeSent(username = username, channel = channel, signUp = false)
        }

        return when (target) {
            "SignUp" -> {
                // Cognito returns UserConfirmed=false and sends the code; the username is echoed in
                // the request, so the caller already knows who is being confirmed.
                Step.CodeSent(
                    username = request.optString("Username"),
                    channel = if (request.toString().contains("phone_number")) Channel.SMS else Channel.EMAIL,
                    signUp = true,
                )
            }
            "ConfirmSignUp" -> Step.CodeSent(request.optString("Username"), Channel.EMAIL, false)
            else -> Step.Failed(Reason.UNKNOWN, "Unexpected response from Cognito")
        }
    }

    private fun failureFrom(status: Int, text: String, target: String): Step {
        val type =
            runCatching { JSONObject(text).optString("__type") }.getOrDefault("").substringAfterLast("#")
        Log.w(TAG, "$target failed ($status): $type ${text.take(160)}")
        val reason =
            when {
                type.contains("UserNotFoundException") -> Reason.USER_NOT_FOUND
                type.contains("UsernameExistsException") -> Reason.ALREADY_EXISTS
                type.contains("CodeMismatchException") -> Reason.CODE_WRONG
                type.contains("ExpiredCodeException") -> Reason.CODE_EXPIRED
                type.contains("TooManyRequests") || type.contains("LimitExceeded") ->
                    Reason.RATE_LIMITED
                type.contains("InvalidParameter") || type.contains("InvalidPassword") ->
                    Reason.INVALID_INPUT
                status >= 500 -> Reason.NETWORK
                else -> Reason.UNKNOWN
            }
        return Step.Failed(reason, type.ifBlank { text.take(160) })
    }
}
