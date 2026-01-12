package com.example.rozpoznawaniedan

import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface DeepLApiService {
    @FormUrlEncoded
    @POST("v2/translate")
    fun translateText(
        @Field("text") text: String,
        @Field("target_lang") targetLang: String = "PL",
        @Field("source_lang") sourceLang: String = "EN",
        @Field("auth_key") authKey: String = DEEPL_API_KEY
    ): Call<DeepLTranslationResponse>

    companion object {
        private const val BASE_URL = "https://api-free.deepl.com/"
        private const val DEEPL_API_KEY = "API-KEY"

        fun create(): DeepLApiService {
            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            return retrofit.create(DeepLApiService::class.java)
        }
    }
}

data class DeepLTranslationResponse(
    val translations: List<Translation>
)

data class Translation(
    val detected_source_language: String,
    val text: String
)