package com.bbva.bbvabiocheck.data.remote

import com.bbva.bbvabiocheck.AppConfig
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class BioCheckApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val cognitoJsonType = "application/x-amz-json-1.1".toMediaType()
    private val displayDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    suspend fun login(username: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = JsonObject().apply {
            addProperty("AuthFlow", "USER_PASSWORD_AUTH")
            addProperty("ClientId", AppConfig.CLIENT_ID)
            add("AuthParameters", JsonObject().apply {
                addProperty("USERNAME", username.trim())
                addProperty("PASSWORD", password)
            })
        }

        val request = Request.Builder()
            .url(AppConfig.COGNITO_ENDPOINT)
            .addHeader("X-Amz-Target", "AWSCognitoIdentityProviderService.InitiateAuth")
            .addHeader("Content-Type", "application/x-amz-json-1.1")
            .post(gson.toJson(payload).toRequestBody(cognitoJsonType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = if (bodyStr.contains("NotAuthorizedException") ||
                        bodyStr.contains("UserNotFoundException")
                    ) {
                        "Usuario o contraseña incorrectos"
                    } else {
                        "No se pudo iniciar sesión. Intenta de nuevo"
                    }
                    return@withContext AuthResult.Error(msg)
                }

                val json = gson.fromJson(bodyStr, JsonObject::class.java)
                val idToken = json
                    .getAsJsonObject("AuthenticationResult")
                    ?.get("IdToken")
                    ?.asString

                if (idToken.isNullOrBlank()) {
                    AuthResult.Error("No se pudo iniciar sesión. Intenta de nuevo")
                } else {
                    AuthResult.Success(idToken = idToken, username = username.trim())
                }
            }
        } catch (_: IOException) {
            AuthResult.Error("Sin conexión, intenta de nuevo")
        } catch (_: Exception) {
            AuthResult.Error("Ocurrió un problema inesperado")
        }
    }

    suspend fun consultByDni(dni: String, idToken: String): LookupResult = withContext(Dispatchers.IO) {
        val customerUrl = AppConfig.BASE_URL + AppConfig.CUSTOMER_URI.replace("{dni}", dni)
        val customerReq = Request.Builder()
            .url(customerUrl)
            .addHeader("Authorization", idToken)
            .get()
            .build()

        try {
            val customer = client.newCall(customerReq).execute().use { resp ->
                when (resp.code) {
                    401 -> return@withContext LookupResult.SessionExpired
                    404 -> return@withContext LookupResult.Error("Cliente no encontrado")
                    400 -> return@withContext LookupResult.Error("Datos inválidos")
                    in 200..299 -> gson.fromJson(resp.body?.string().orEmpty(), CustomerLookupResponse::class.java)
                    else -> return@withContext LookupResult.Error("No se pudo consultar al cliente")
                }
            } ?: return@withContext LookupResult.Error("No se pudo consultar al cliente")

            if (customer.biometricIds.isEmpty()) {
                return@withContext LookupResult.Success(
                    customerName = customer.fullName,
                    records = emptyList()
                )
            }

            val records = mutableListOf<BiometricRecordUi>()
            for (bioId in customer.biometricIds) {
                val retrieveUrl = AppConfig.BASE_URL + AppConfig.RETRIEVE_URI
                    .replace("{partyauthenticationid}", customer.partyAuthenticationId)
                    .replace("{biometricid}", bioId)

                val bioReq = Request.Builder()
                    .url(retrieveUrl)
                    .addHeader("Authorization", idToken)
                    .get()
                    .build()

                client.newCall(bioReq).execute().use { resp ->
                    when (resp.code) {
                        401 -> return@withContext LookupResult.SessionExpired
                        400 -> return@withContext LookupResult.Error("Datos inválidos")
                        in 200..299 -> {
                            val dto = gson.fromJson(
                                resp.body?.string().orEmpty(),
                                RetrieveBiometricResponse::class.java
                            )
                            if (dto != null) records.add(mapToUi(dto))
                        }
                    }
                }
            }

            LookupResult.Success(customerName = customer.fullName, records = records)
        } catch (_: IOException) {
            LookupResult.Error("Sin conexión, intenta de nuevo")
        } catch (_: Exception) {
            LookupResult.Error("Ocurrió un problema al consultar")
        }
    }

    private fun mapToUi(dto: RetrieveBiometricResponse): BiometricRecordUi {
        val visualStatus = when (dto.status.uppercase()) {
            "ACTIVE" -> if (dto.expiringSoon) BiometricVisualStatus.EXPIRING_SOON else BiometricVisualStatus.ACTIVE
            "EXPIRED" -> BiometricVisualStatus.EXPIRED
            "REVOKED" -> BiometricVisualStatus.REVOKED
            else -> BiometricVisualStatus.UNKNOWN
        }

        val typeLabel = when (dto.biometricType.uppercase()) {
            "FINGERPRINT" -> "Huella dactilar"
            "FACE" -> "Reconocimiento facial"
            "VOICE" -> "Voz"
            else -> "Registro biométrico"
        }

        return BiometricRecordUi(
            typeLabel = typeLabel,
            typeCode = dto.biometricType.uppercase(),
            enrollmentDateFormatted = formatIsoDate(dto.enrollmentDate),
            expiresOnFormatted = formatIsoDate(dto.expiresOn),
            daysToExpire = dto.daysToExpire,
            visualStatus = visualStatus
        )
    }

    private fun formatIsoDate(iso: String): String = try {
        LocalDate.parse(iso).format(displayDateFmt)
    } catch (_: Exception) {
        iso
    }
}
