package com.skyplus.shopping.auth

import android.util.Log
import com.skyplus.shopping.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Native Cognito sign-up and passwordless sign-in, without Amplify and without the Hosted UI.
 *
 * The user-facing Cognito operations (`SignUp`, `ConfirmSignUp`, `ResendConfirmationCode`,
 * `InitiateAuth`, `RespondToAuthChallenge`) are **public** endpoints: they are secured by the app
 * client id, not by AWS credentials, so this needs no SigV4 signing and no AWS SDK. The call is a
 * JSON POST with an `X-Amz-Target` header, which is all this file does.
 *
 * Choice-based sign-in (`USER_AUTH`, enabled on this app client as `ALLOW_USER_AUTH`) is what makes
 * a passwordless flow possible:
 * - New account: `SignUp` with a random password the user never sees, then `ConfirmSignUp` with the
 *   emailed or texted code.
 * - Existing account: `InitiateAuth` with `USER_AUTH` and `PREFERRED_CHALLENGE`, then
 *   `RespondToAuthChallenge` with the code.
 *
 * The random password is deliberate: Cognito still requires one at sign-up, and a generated one
 * means the account cannot be entered by password at all — the code is the only way in.
 */
object CognitoNativeAuth {

    private const val TAG = "SkyplusCognito"
    private val REGION: String = BuildConfig.COGNITO_REGION
    private const val CLIENT_ID = BuildConfig.COGNITO_CLIENT_ID

    private val endpoint: String
        get() = "https://cognito-idp.$REGION.amazonaws.com/"

    /** Which code Cognito should send. */
    enum class Channel(val challenge: String, val attribute: String, val responseKey: String) {
        // Custom auth: the Lambda issues CUSTOM_CHALLENGE and expects the answer under ANSWER.
        // Email only, because the custom flow sends through SES itself.
        EMAIL("CUSTOM_CHALLENGE", "email", "ANSWER"),
        SMS("CUSTOM_CHALLENGE", "phone_number", "ANSWER"),
    }

    /** What the caller should do next. The flow is a conversation, so the reply names the step. */
    sealed interface Step {
        /**
         * A code was sent. [signUp] says which call confirms it, and [challengeName] is what
         * Cognito asked for — passing it back unchanged is what makes the second call match.
         */
        data class CodeSent(
            val identifier: String,
            val channel: Channel,
            val signUp: Boolean,
            val challengeName: String? = null,
            val session: String? = null,
            /**
             * The masked address Cognito says it sent to, straight from the response.
             *
             * Shown on screen because it is the one fact that separates "Cognito sent it somewhere
             * else" from "the mail was lost after Cognito". Without it, both look identical.
             */
            val destination: String? = null,
        ) : Step

        data class SignedIn(val tokens: CognitoAuth.Tokens) : Step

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
        /** The account exists but the code was never entered — Cognito will not sign it in yet. */
        NOT_CONFIRMED,
        /**
         * Cognito refused the challenge: the Session expired, or the code was issued by a
         * different call than the one answering it.
         */
        SESSION_EXPIRED,
        /** The app client does not allow this sign-in flow at all. A console setting, not a bug. */
        FLOW_NOT_ENABLED,
        /**
         * One of the challenge Lambdas threw or returned something unusable. The message names the
         * function and often the syntax error, which is exactly what is needed to fix it.
         */
        LAMBDA_FAILED,
        CODE_WRONG,
        CODE_EXPIRED,
        RATE_LIMITED,
        INVALID_INPUT,
        NETWORK,
        UNKNOWN,
    }

    val isConfigured: Boolean
        get() = CLIENT_ID.isNotBlank()

    /**
     * Sends a code, whichever kind of account this is.
     *
     * **Sign-up is tried first, deliberately.** This pool has "prevent user existence errors" on, so
     * `InitiateAuth` for an address with no account does not return `UserNotFoundException` — it
     * returns a perfectly normal-looking `EMAIL_OTP` challenge and sends nothing. An app that asked
     * Cognito first would therefore show the code screen to a brand-new user and leave them waiting
     * for an email that was never sent.
     *
     * `SignUp` is the honest question: it creates the account and sends the code, or it says
     * `UsernameExistsException` — and only then do we sign in. One extra call buys a deterministic
     * answer, whatever that privacy setting is set to.
     */
    suspend fun requestCode(identifier: String, channel: Channel): Step =
        when (val attempt = signUp(identifier, channel)) {
            is Step.Failed ->
                when (attempt.reason) {
                    Reason.ALREADY_EXISTS -> signInOrResend(identifier, channel)
                    else -> attempt
                }
            else -> attempt
        }

    /**
     * The account exists. Either it is confirmed and can sign in, or it was never confirmed and
     * needs its code sent again.
     *
     * Without this second branch the app loops: sign-up says "exists", sign-in says "not
     * confirmed", and the user taps Send code forever without a new mail.
     */
    private suspend fun signInOrResend(identifier: String, channel: Channel): Step =
        when (val attempt = signIn(identifier, channel)) {
            is Step.Failed ->
                if (attempt.reason == Reason.NOT_CONFIRMED) signUpResend(identifier) else attempt
            else -> attempt
        }

    /** Re-sends for whichever path is in progress. */
    suspend fun resendCode(identifier: String, channel: Channel, signUp: Boolean): Step =
        if (signUp) signUpResend(identifier) else signInOrResend(identifier, channel)

    /**
     * Verifies the code by whichever call this account needs — and by the other one if the first is
     * refused.
     *
     * The two paths are not interchangeable: a code issued by `SignUp`/`ResendConfirmationCode` is
     * confirmed with `ConfirmSignUp`, while a code issued by `InitiateAuth` is answered with
     * `RespondToAuthChallenge` and needs its Session. The app cannot always be certain which kind it
     * is holding — an account created moments ago by one path can answer the other — so when the
     * first attempt is refused with NotAuthorized the second is tried before giving up. That turns a
     * dead end into a retry the user never sees.
     */
    suspend fun verifyCode(
        identifier: String,
        code: String,
        channel: Channel,
        signUp: Boolean,
        challengeName: String?,
        session: String?,
    ): Step {
        val first = if (signUp) confirmSignUp(identifier, code, channel)
        else respondToChallenge(identifier, code, session, channel, challengeName)

        val failed = first as? Step.Failed ?: return first
        if (failed.reason != Reason.SESSION_EXPIRED && failed.reason != Reason.CODE_WRONG) return failed

        val second =
            if (signUp) respondToChallenge(identifier, code, session, channel, challengeName)
            else confirmSignUp(identifier, code, channel)
        return if (second is Step.Failed) first else second
    }

    // --- Sign up ---------------------------------------------------------------------------

    private suspend fun signUp(identifier: String, channel: Channel): Step =
        call("SignUp", signUpBody(identifier, channel))

    private suspend fun signUpResend(identifier: String): Step =
        call(
            "ResendConfirmationCode",
            JSONObject().put("ClientId", CLIENT_ID).put("Username", identifier),
        )

    private suspend fun confirmSignUp(identifier: String, code: String, channel: Channel): Step {
        val confirmed =
            call(
                "ConfirmSignUp",
                JSONObject()
                    .put("ClientId", CLIENT_ID)
                    .put("Username", identifier)
                    .put("ConfirmationCode", code),
            )
        if (confirmed is Step.Failed) return confirmed
        // Straight into a session: making the user type the same code twice would be cruel.
        return signIn(identifier, channel)
    }

    // --- Sign in ---------------------------------------------------------------------------

    /** Starts a passwordless sign-in. `USER_AUTH` is the choice-based flow. */
    private suspend fun signIn(identifier: String, channel: Channel): Step =
        call(
            "InitiateAuth",
            JSONObject()
                .put("ClientId", CLIENT_ID)
                // CUSTOM_AUTH hands the whole challenge to our Lambdas, which is the only way to
                // control the code's length: Cognito's own email OTP is eight digits.
                .put("AuthFlow", "CUSTOM_AUTH")
                .put("AuthParameters", JSONObject().put("USERNAME", identifier)),
        )

    private suspend fun respondToChallenge(
        identifier: String,
        code: String,
        session: String?,
        channel: Channel,
        challengeName: String?,
    ): Step {
        if (identifier.isBlank()) {
            // Better to say this plainly than to send an empty username and let Cognito answer with
            // a parameter error that names nothing.
            return Step.Failed(Reason.INVALID_INPUT, "missing username for the challenge")
        }
        return call(
            "RespondToAuthChallenge",
            JSONObject()
                .put("ClientId", CLIENT_ID)
                // Cognito tells us which challenge it issued; echoing it back is what makes the
                // answer land on the right challenge.
                .put("ChallengeName", challengeName ?: channel.challenge)
                .put(
                    "ChallengeResponses",
                    JSONObject()
                        .put("USERNAME", identifier.trim())
                        // The answer key is EMAIL_OTP_CODE, not EMAIL_OTP. Sending the challenge
                        // name as the key is what produced InvalidParameterException on every
                        // attempt with a perfectly correct code.
                        .put(channel.responseKey, code.trim()),
                )
                .apply { if (!session.isNullOrBlank()) put("Session", session) },
        )
    }

    // --- Transport -------------------------------------------------------------------------

    private fun signUpBody(identifier: String, channel: Channel): JSONObject {
        // A password Cognito accepts but nobody knows: the account can only be entered by code.
        val throwaway = java.util.UUID.randomUUID().toString() + "Aa1!"
        return JSONObject()
            .put("ClientId", CLIENT_ID)
            .put("Username", identifier)
            .put("Password", throwaway)
            .put(
                "UserAttributes",
                JSONArray().put(JSONObject().put("Name", channel.attribute).put("Value", identifier)),
            )
    }

    /**
     * What may be written to logcat, and what may not.
     *
     * The rule is simple and absolute: **the OTP never appears in a log**, and neither does a token.
     * The response body is included only for its error type, because a Cognito error message can
     * echo the request, and the request contains the code.
     */
    private fun safeDetail(text: String): String {
        val type =
            runCatching { JSONObject(text).optString("__type") }.getOrDefault("").substringAfterLast("#")
        val message =
            runCatching { JSONObject(text).optString("message") }.getOrDefault("")
        // The message is kept only if it is short and contains no digits that could be a code.
        val safeMessage = message.take(120).replace(Regex("\\d{4,}"), "****")
        return listOf(type, safeMessage).filter { it.isNotBlank() }.joinToString(": ")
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
                Log.w(TAG, "$target failed: ${error.javaClass.simpleName}")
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
                ),
            )
        }

        // SignUp puts the name at the top level; InitiateAuth puts it inside AuthParameters. Reading
        // only the top level gave an empty identifier for every sign-in, so the challenge response
        // went out with USERNAME="" and Cognito answered InvalidParameterException. That was the bug
        // behind "Check what you typed and try again" on a perfectly good code.
        val identifier =
            request.optString("Username").takeIf { it.isNotBlank() }
                ?: request.optJSONObject("AuthParameters")?.optString("USERNAME").orEmpty()
        val channel =
            if (request.toString().contains("phone_number") || request.toString().contains("SMS_OTP")) {
                Channel.SMS
            } else {
                Channel.EMAIL
            }

        val challenge = json.optString("ChallengeName")
        val destination = destinationOf(json)
        if (challenge.isNotBlank()) {
            return Step.CodeSent(
                identifier = identifier,
                channel = channel,
                signUp = false,
                challengeName = challenge,
                session = json.optString("Session").takeIf { it.isNotBlank() },
                destination = destination,
            )
        }

        return when (target) {
            // Cognito returns UserConfirmed=false here and sends the code itself.
            "SignUp" -> Step.CodeSent(identifier, channel, signUp = true, destination = destination)
            "ResendConfirmationCode" ->
                Step.CodeSent(identifier, channel, signUp = true, destination = destination)
            "ConfirmSignUp" -> Step.CodeSent(identifier, channel, signUp = true)
            else -> Step.Failed(Reason.UNKNOWN, "Unexpected response from Cognito")
        }
    }

    /** The masked destination from `CodeDeliveryDetails`, when Cognito includes one. */
    private fun destinationOf(json: JSONObject): String? =
        json.optJSONObject("CodeDeliveryDetails")?.optString("Destination")?.takeIf { it.isNotBlank() }

    private fun failureFrom(status: Int, text: String, target: String): Step {
        val type =
            runCatching { JSONObject(text).optString("__type") }
                .getOrDefault("")
                .substringAfterLast("#")
        Log.w(TAG, "$target failed ($status): ${safeDetail(text)}")
        val reason =
            when {
                type.contains("UserNotFoundException") -> Reason.USER_NOT_FOUND
                type.contains("UsernameExistsException") -> Reason.ALREADY_EXISTS
                type.contains("UserNotConfirmedException") -> Reason.NOT_CONFIRMED
                type.contains("NotAuthorizedException") -> Reason.SESSION_EXPIRED
                type.contains("UserLambdaValidationException") ||
                    type.contains("InvalidLambdaResponseException") -> Reason.LAMBDA_FAILED
                // "CUSTOM_AUTH is not enabled for the client." Naming it saves an hour of looking
                // for a code fault in a request that is perfectly correct.
                type.contains("InvalidParameterException") &&
                    text.contains("not enabled for the client", ignoreCase = true) ->
                    Reason.FLOW_NOT_ENABLED
                type.contains("AliasExistsException") -> Reason.ALREADY_EXISTS
                type.contains("CodeMismatchException") -> Reason.CODE_WRONG
                type.contains("ExpiredCodeException") -> Reason.CODE_EXPIRED
                type.contains("TooManyRequests") || type.contains("LimitExceeded") ->
                    Reason.RATE_LIMITED
                type.contains("InvalidParameter") || type.contains("InvalidPassword") ->
                    Reason.INVALID_INPUT
                status >= 500 -> Reason.NETWORK
                else -> Reason.UNKNOWN
            }
        val detail =
            if (reason == Reason.LAMBDA_FAILED) {
                runCatching { JSONObject(text).optString("message") }.getOrDefault("")
                    .take(200)
                    .replace(Regex("\\d{4,}"), "****")
            } else {
                type.ifBlank { text.take(160) }
            }
        return Step.Failed(reason, detail)
    }
}
