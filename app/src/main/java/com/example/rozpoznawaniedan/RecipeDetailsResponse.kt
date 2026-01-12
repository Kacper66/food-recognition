package com.example.rozpoznawaniedan

data class RecipeDetailsResponse(
    val id: Int,
    val title: String,
    val summary: String,
    val image: String,
    val extendedIngredients: List<ExtendedIngredient>,
    val instructions: String
)

data class ExtendedIngredient(
    val name: String,
    val amount: Double,
    val unit: String
)