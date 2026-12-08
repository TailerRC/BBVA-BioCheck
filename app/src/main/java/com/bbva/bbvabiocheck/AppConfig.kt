package com.bbva.bbvabiocheck

object AppConfig {
    // Infraestructura (Gateway Experience + etapa de despliegue)
    const val BASE_URL = "https://hecnohcvhe.execute-api.us-east-2.amazonaws.com/prod"

    // Contratos URI (separados del ambiente)
    const val CUSTOMER_URI = "/Customer/{dni}"
    const val RETRIEVE_URI = "/party-authentication/v1.0/{partyauthenticationid}/biometric/{biometricid}/retrieve"

    // Amazon Cognito (us-east-2)
    const val REGION = "us-east-2"
    const val USER_POOL_ID = "us-east-2_chL3VXAqi"
    const val CLIENT_ID = "24mtsli5ceefhcncgcihco1qkn"
    const val COGNITO_ENDPOINT = "https://cognito-idp.us-east-2.amazonaws.com/"

    const val ACADEMIC_NOTICE = "Prototipo académico. No es una aplicación oficial de BBVA."
}
