package com.example.rozpoznawaniedan

import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface RecipeApiService {
    @GET("recipes/complexSearch")
    fun searchRecipes(
        @Query("query") query: String,
        @Query("number") number: Int = 10,
        @Query("apiKey") apiKey: String = API_KEY
    ): Call<RecipeSearchResponse>

    @GET("recipes/{id}/information")
    fun getRecipeDetails(
        @Path("id") id: Int,
        @Query("apiKey") apiKey: String = API_KEY
    ): Call<RecipeDetailsResponse>

    @GET("recipes/guessNutrition")
    fun guessNutrition(
        @Query("title") title: String,
        @Query("apiKey") apiKey: String = API_KEY
    ): Call<GuessNutritionResponse>

    companion object {
        private const val BASE_URL = "https://api.spoonacular.com/"
        private const val API_KEY = "API-KEY"

        fun create(): RecipeApiService {
            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            return retrofit.create(RecipeApiService::class.java)
        }
    }
}

data class RecipeSearchResponse(
    val results: List<RecipeResult>,
    val offset: Int,
    val number: Int,
    val totalResults: Int
)

data class RecipeResult(
    val id: Int,
    val title: String,
    val image: String,
    val imageType: String,
    val summary: String
)

data class GuessNutritionResponse(
    val calories: NutritionEstimate,
    val carbs: NutritionEstimate,
    val fat: NutritionEstimate,
    val protein: NutritionEstimate
)

data class NutritionEstimate(
    val value: Double,
    val unit: String
)