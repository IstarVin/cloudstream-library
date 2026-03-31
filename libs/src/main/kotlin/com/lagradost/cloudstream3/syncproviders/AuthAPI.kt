package com.lagradost.cloudstream3.syncproviders

/** Stateless Authentication class used for all personalized content */
abstract class AuthAPI {
    open val name: String = "NONE"
    open val idPrefix: String = "NONE"

    /** Drawable icon of the service */
    open val icon: Int? = null

    /** If this service requires an account to use */
    open val requiresLogin: Boolean = true

    /** Link to a website for creating a new account */
    open val createAccountUrl: String? = null

    /** The sensitive redirect URL from OAuth should contain "/redirectUrlIdentifier" to trigger the login */
    open val redirectUrlIdentifier: String? = null

    /** Has OAuth2 login support, including login, loginRequest and refreshToken */
    open val hasOAuth2: Boolean = false

    /** Has on device pin support, aka login with a QR code */
    open val hasPin: Boolean = false

    /** Has in app login support, aka login with a dialog */
    open val hasInApp: Boolean = false

    /** The requirements to login in app */
    open val inAppLoginRequirement: AuthLoginRequirement? = null

    companion object {
        val unixTime: Long
            get() = System.currentTimeMillis() / 1000L
    }

    /** Is this url a valid redirect url for this service? */
    @Throws
    open fun isValidRedirectUrl(url: String): Boolean =
        redirectUrlIdentifier != null && url.contains("/$redirectUrlIdentifier")

    /** OAuth2 login from a valid redirectUrl, and payload given in loginRequest */
    @Throws
    open suspend fun login(redirectUrl: String, payload: String?): AuthToken? =
        throw NotImplementedError()

    /** OAuth2 login request, asking the service to provide a url to open in the browser */
    @Throws
    open fun loginRequest(): AuthLoginPage? = throw NotImplementedError()

    /** Pin login request, asking the service to provide an verificationUrl to display with a QR code */
    @Throws
    open suspend fun pinRequest(): AuthPinData? = throw NotImplementedError()

    /** OAuth2 token refresh, this ensures that all token passed to other functions will be valid */
    @Throws
    open suspend fun refreshToken(token: AuthToken): AuthToken? = throw NotImplementedError()

    /** Pin login, this will be called periodically while logging in to check if the pin has been verified by the user */
    @Throws
    open suspend fun login(payload: AuthPinData): AuthToken? = throw NotImplementedError()

    /** In app login */
    @Throws
    open suspend fun login(form: AuthLoginResponse): AuthToken? = throw NotImplementedError()

    /** Get the visible user account */
    @Throws
    open suspend fun user(token: AuthToken?): AuthUser? = throw NotImplementedError()

    /** An optional security measure to make sure that even if an attacker gets ahold of the token, it will be invalid. */
    @Throws
    open suspend fun invalidateToken(token: AuthToken): Nothing = throw NotImplementedError()
}

data class AuthLoginPage(
    /** The website to open to authenticate */
    val url: String,
    /** State/control code to verify against the redirectUrl */
    val payload: String? = null,
)

data class AuthToken(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    /** Unix time of when the accessToken expires */
    val accessTokenLifetime: Long? = null,
    /** Unix time of when the refreshToken expires */
    val refreshTokenLifetime: Long? = null,
    val payload: String? = null,
) {
    fun isAccessTokenExpired(marginSec: Long = 10L) =
        accessTokenLifetime != null && (System.currentTimeMillis() / 1000) + marginSec >= accessTokenLifetime

    fun isRefreshTokenExpired(marginSec: Long = 10L) =
        refreshTokenLifetime != null && (System.currentTimeMillis() / 1000) + marginSec >= refreshTokenLifetime
}

data class AuthUser(
    /** Account display-name, can also be email if name does not exist */
    val name: String?,
    /** Unique account identifier */
    val id: Int,
    /** Profile picture URL */
    val profilePicture: String? = null,
    /** Profile picture Headers of the URL */
    val profilePictureHeaders: Map<String, String>? = null
)

/** Stores all information that should be used to authorize access. */
data class AuthData(
    val user: AuthUser,
    val token: AuthToken,
)

data class AuthPinData(
    val deviceCode: String,
    val userCode: String,
    /** QR Code url */
    val verificationUrl: String,
    /** In seconds */
    val expiresIn: Int,
    /** Check if the code has been verified interval */
    val interval: Int,
)

/** The login field requirements to display to the user */
data class AuthLoginRequirement(
    val password: Boolean = false,
    val username: Boolean = false,
    val email: Boolean = false,
    val server: Boolean = false,
)

/** What the user responds to the AuthLoginRequirement */
data class AuthLoginResponse(
    val password: String?,
    val username: String?,
    val email: String?,
    val server: String?,
)
