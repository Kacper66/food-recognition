package com.example.rozpoznawaniedan

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.text.HtmlCompat
import com.bumptech.glide.Glide
import org.jsoup.Jsoup
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class RecipeDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recipe_detail)

        val recipe = intent.getParcelableExtra<Recipe>("recipe")
        if (recipe == null) {
            finish()
            return
        }
        
        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = recipe.title
        }

        val imageViewDetailRecipe: ImageView = findViewById(R.id.imageViewDetailRecipe)
        val textViewDetailTitle: TextView = findViewById(R.id.textViewDetailTitle)
        val textViewDetailIngredients: TextView = findViewById(R.id.textViewDetailIngredients)
        val textViewDetailInstructions: TextView = findViewById(R.id.textViewDetailInstructions)

        textViewDetailTitle.text = recipe.title


        Glide.with(this)
            .load(recipe.image)
            .placeholder(R.drawable.placeholder_image)
            .error(R.drawable.error_image)
            .into(imageViewDetailRecipe)


        fetchRecipeDetails(recipe.id.toInt())
    }

    private fun fetchRecipeDetails(recipeId: Int) {
        val recipeApiService = RecipeApiService.create()
        recipeApiService.getRecipeDetails(recipeId).enqueue(object :
            Callback<RecipeDetailsResponse> {
            override fun onResponse(call: Call<RecipeDetailsResponse>, response: Response<RecipeDetailsResponse>) {
                if (response.isSuccessful) {
                    val recipeDetails = response.body()
                    if (recipeDetails != null) {
                        updateRecipeDetails(recipeDetails)
                    } else {
                        showError("Błąd: pusta odpowiedź z API")
                    }
                } else {
                    showError("Błąd: ${response.code()}")
                }
            }

            override fun onFailure(call: Call<RecipeDetailsResponse>, t: Throwable) {
                showError("Błąd połączenia: ${t.message}")
                Log.e("RecipeDetailActivity", "API call failed", t)
            }
        })
    }

    private fun updateRecipeDetails(recipeDetails: RecipeDetailsResponse) {
        val textViewDetailTitle: TextView = findViewById(R.id.textViewDetailTitle)
        val textViewDetailIngredients: TextView = findViewById(R.id.textViewDetailIngredients)
        val textViewDetailInstructions: TextView = findViewById(R.id.textViewDetailInstructions)


        TranslationUtils.translateText(recipeDetails.title) { translatedTitle ->
            textViewDetailTitle.text = translatedTitle
            supportActionBar?.title = translatedTitle
        }


        val ingredientsText = recipeDetails.extendedIngredients.joinToString("\n") { ingredient ->
            val amount = if (ingredient.amount == ingredient.amount.toInt().toDouble()) {
                ingredient.amount.toInt().toString()
            } else {
                String.format("%.2f", ingredient.amount)
            }
            "• ${ingredient.name}: $amount ${ingredient.unit}"
        }


        TranslationUtils.translateText(ingredientsText) { translatedIngredients ->
            textViewDetailIngredients.text = HtmlCompat.fromHtml(
                translatedIngredients.replace("•", "<br>•"),
                HtmlCompat.FROM_HTML_MODE_LEGACY
            )
        }


        val instructionsText = if (recipeDetails.instructions.isNullOrEmpty()) {
            "No preparation instructions available."
        } else {
            val document = Jsoup.parse(recipeDetails.instructions)
            val steps = document.select("ol li, ul li")
            steps.joinToString("\n\n") { step -> "• ${step.text()}" }
        }


        TranslationUtils.translateText(instructionsText) { translatedInstructions ->
            textViewDetailInstructions.text = translatedInstructions
        }
    }

    private fun showError(errorMessage: String) {
        val textViewDetailIngredients: TextView = findViewById(R.id.textViewDetailIngredients)
        val textViewDetailInstructions: TextView = findViewById(R.id.textViewDetailInstructions)

        textViewDetailIngredients.text = errorMessage
        textViewDetailInstructions.text = errorMessage
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}