package com.example.rozpoznawaniedan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.example.rozpoznawaniedan.ml.ConvertedModel
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import org.jsoup.Jsoup
import org.tensorflow.lite.DataType
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MainActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private var currentDisplayDish: String = "Nieznane danie"  // do wyświetlania (po polsku)
    private var currentSearchDish: String = "Unknown dish"     // do wyszukiwania (po angielsku)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        viewPager = findViewById(R.id.viewPager)
        tabLayout = findViewById(R.id.tabLayout)

        val adapter = TabsPagerAdapter(this)
        viewPager.adapter = adapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Zdjęcie"
                1 -> "Przepisy"
                2 -> "Wartości"
                else -> null
            }
        }.attach()
    }

    fun setCurrentDish(displayName: String, searchName: String) {
        currentDisplayDish = displayName
        currentSearchDish = searchName

        // Aktualizuj fragmenty
        supportFragmentManager.fragments.forEach { fragment ->
            when (fragment) {
                is RecipeFragment -> fragment.updateDish(displayName, searchName)
                is NutritionFragment -> fragment.updateDish(displayName)
            }
        }
    }


    fun getCurrentDisplayDish(): String = currentDisplayDish
    fun getCurrentSearchDish(): String = currentSearchDish

    inner class TabsPagerAdapter(fa: FragmentActivity) : FragmentStateAdapter(fa) {
        override fun getItemCount(): Int = 3

        override fun createFragment(position: Int): Fragment {
            return when (position) {
                0 -> CameraFragment()
                1 -> RecipeFragment()
                2 -> NutritionFragment()
                else -> Fragment()
            }
        }
    }
}

class CameraFragment : Fragment() {

    private lateinit var bitmap: Bitmap
    private lateinit var imgview: ImageView
    private lateinit var tv: TextView
    private val GALLERY_REQUEST_CODE = 100
    private val CAMERA_PERMISSION_CODE = 102

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == AppCompatActivity.RESULT_OK && result.data != null) {
            val uri: Uri? = result.data?.data
            if (uri != null) {
                imgview.setImageURI(uri)
                bitmap = MediaStore.Images.Media.getBitmap(requireActivity().contentResolver, uri)
            }
        }
    }

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { imageBitmap ->
        if (imageBitmap != null) {
            imgview.setImageBitmap(imageBitmap)
            bitmap = imageBitmap
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_camera, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imgview = view.findViewById(R.id.imageView)
        tv = view.findViewById(R.id.textView)
        val selectButton: Button = view.findViewById(R.id.button_gallery)
        val cameraButton: Button = view.findViewById(R.id.button_camera)
        val predictButton: Button = view.findViewById(R.id.button_predict)

        val fileName = "labels.txt"
        val townList = requireActivity().application.assets.open(fileName).bufferedReader().use { it.readText() }.split("\n")

        selectButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            galleryLauncher.launch(intent)
        }

        cameraButton.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                cameraLauncher.launch(null)
            } else {
                ActivityCompat.requestPermissions(requireActivity(), arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_CODE)
            }
        }

        predictButton.setOnClickListener {
            if (!::bitmap.isInitialized) {
                tv.text = "Najpierw wybierz lub zrób zdjęcie!"
                return@setOnClickListener
            }
            val resized = Bitmap.createScaledBitmap(bitmap, 224, 224, true)

            try {
                val model = ConvertedModel.newInstance(requireContext())
                val inputFeature0 = TensorBuffer.createFixedSize(intArrayOf(1, 224, 224, 3), DataType.FLOAT32)

                val tensorImage = TensorImage(DataType.FLOAT32)
                tensorImage.load(resized)
                val byteBuffer = tensorImage.buffer

                val normalizedBuffer = ByteBuffer.allocateDirect(224 * 224 * 3 * 4).order(ByteOrder.nativeOrder())
                byteBuffer.rewind()
                while (byteBuffer.hasRemaining()) {
                    val pixelValue = byteBuffer.float / 255.0f
                    normalizedBuffer.putFloat(pixelValue)
                }
                normalizedBuffer.rewind()

                inputFeature0.loadBuffer(normalizedBuffer)

                val outputs = model.process(inputFeature0)
                val outputFeature0 = outputs.outputFeature0AsTensorBuffer

                val probabilities = outputFeature0.floatArray
                probabilities.forEachIndexed { index, prob ->
                    android.util.Log.d("ModelOutput", "Klasa $index: $prob")
                }

                val max = getMax(probabilities)
                val dishName = townList.getOrNull(max) ?: "Nieznane danie"
                TranslationUtils.translateText(dishName) { translatedName ->
                    activity?.runOnUiThread {
                        tv.text = translatedName
                        (activity as MainActivity).setCurrentDish(
                            displayName = translatedName,
                            searchName = dishName  // oryginalna nazwa do wyszukiwania
                        )
                    }
                }

                model.close()
            } catch (e: Exception) {
                e.printStackTrace()
                tv.text = "Błąd podczas predykcji: ${e.message}"
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                cameraLauncher.launch(null)
            } else {
                tv.text = "Brak uprawnień do aparatu"
            }
        }
    }

    private fun getMax(arr: FloatArray): Int {
        var ind = 0
        var max = arr[0]
        for (i in arr.indices) {
            if (arr[i] > max) {
                max = arr[i]
                ind = i
            }
        }
        return ind
    }
}

class RecipeFragment : Fragment() {

    private lateinit var dishNameTextView: TextView
    private lateinit var emptyStateTextView: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var recipeAdapter: RecipeAdapter
    private val recipeApiService = RecipeApiService.create()
    private var recipes: MutableList<Recipe> = mutableListOf()


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_recipe, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dishNameTextView = view.findViewById(R.id.textViewDishName)
        emptyStateTextView = view.findViewById(R.id.textViewEmptyState)
        recyclerView = view.findViewById(R.id.recyclerViewRecipes)
        progressBar = view.findViewById(R.id.progressBar)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recipeAdapter = RecipeAdapter(recipes)
        recyclerView.adapter = recipeAdapter

        val currentDishDisplay = (activity as MainActivity).getCurrentDisplayDish()
        val currentDishSearch = (activity as MainActivity).getCurrentSearchDish()
        updateDish(currentDishDisplay, currentDishSearch)
    }

    fun updateDish(displayName: String, searchName: String) {
        dishNameTextView.text = displayName

        if (searchName != "Unknown dish") {
            fetchRecipes(searchName)
        } else {
            showEmptyState()
        }
    }

    private fun fetchRecipes(query: String) {
        showLoading()

        recipeApiService.searchRecipes(query).enqueue(object : Callback<RecipeSearchResponse> {
            override fun onResponse(call: Call<RecipeSearchResponse>, response: Response<RecipeSearchResponse>) {
                if (response.isSuccessful) {
                    val searchResults = response.body()
                    if (searchResults != null && searchResults.results.isNotEmpty()) {
                        processRecipes(searchResults.results)
                    } else {
                        showNoRecipesFound()
                    }
                } else {
                    showError("Błąd: ${response.code()}")
                }
            }

            override fun onFailure(call: Call<RecipeSearchResponse>, t: Throwable) {
                showError("Błąd połączenia: ${t.message}")
                Log.e("RecipeFragment", "API call failed", t)
            }
        })
    }


    private fun processRecipes(recipeResults: List<RecipeResult>) {

        val recipeList = recipeResults.map { result ->
            val cleanSummary = parseHtml(result.summary ?: "Brak opisu")

            Recipe(
                id = result.id.toString(),
                title = result.title,
                image = "https://spoonacular.com/recipeImages/${result.id}-312x231.${result.imageType}",
                description = cleanSummary.take(150) + if (cleanSummary.length > 150) "..." else "",
                ingredients = listOf("Składnik 1", "Składnik 2", "Składnik 3"),
                instructions = listOf("Krok 1", "Krok 2", "Krok 3")
            )
        }

        recipes.clear()
        recipes.addAll(recipeList)
        recipeAdapter.updateRecipes(recipes)

        showRecipes()
    }

    private fun parseHtml(html: String?): String {
        return html?.let {
            Jsoup.parse(it).text()
        } ?: ""
    }

    private fun showLoading() {
        progressBar.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        emptyStateTextView.visibility = View.GONE
    }

    private fun showRecipes() {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        emptyStateTextView.visibility = View.GONE
    }

    private fun showEmptyState() {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.GONE
        emptyStateTextView.visibility = View.VISIBLE
        emptyStateTextView.text = "Najpierw zidentyfikuj danie w zakładce 'Zdjęcie', aby wyświetlić przepisy."
    }

    private fun showNoRecipesFound() {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.GONE
        emptyStateTextView.visibility = View.VISIBLE
        emptyStateTextView.text = "Nie znaleziono przepisów dla tego dania."
    }

    private fun showError(errorMessage: String) {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.GONE
        emptyStateTextView.visibility = View.VISIBLE
        emptyStateTextView.text = errorMessage
    }
}

class NutritionFragment : Fragment() {
    private lateinit var dishNameTextView: TextView
    private lateinit var nutritionTextView: TextView
    private lateinit var allergensTextView: TextView
    private val recipeApiService = RecipeApiService.create()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_nutrition, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dishNameTextView = view.findViewById(R.id.textViewDishName)
        nutritionTextView = view.findViewById(R.id.textViewNutrition)
        allergensTextView = view.findViewById(R.id.textViewAllergens)

        val currentDish = (activity as MainActivity).getCurrentDisplayDish()
        updateDish(currentDish)
    }

    fun updateDish(dishName: String) {
        dishNameTextView.text = dishName

        if (dishName != "Nieznane danie") {
            estimateNutrition((activity as MainActivity).getCurrentSearchDish())
        } else {
            nutritionTextView.text = "Najpierw zidentyfikuj danie w zakładce 'Zdjęcie', aby wyświetlić wartości odżywcze."
            allergensTextView.text = "Najpierw zidentyfikuj danie w zakładce 'Zdjęcie', aby wyświetlić alergeny."
        }
    }

    private fun estimateNutrition(dishName: String) {
        nutritionTextView.text = "Pobieranie danych o wartościach odżywczych..."
        allergensTextView.text = "Analiza alergenów w toku..."

        recipeApiService.guessNutrition(dishName).enqueue(
            object : Callback<GuessNutritionResponse> {
                override fun onResponse(
                    call: Call<GuessNutritionResponse>,
                    response: Response<GuessNutritionResponse>
                ) {
                    if (response.isSuccessful && response.body() != null) {
                        displayNutritionData(response.body()!!)
                    } else {
                        nutritionTextView.text = "Nie udało się oszacować wartości odżywczych"
                        allergensTextView.text = "Brak danych o alergenach"
                    }
                }

                override fun onFailure(call: Call<GuessNutritionResponse>, t: Throwable) {
                    Log.e("NutritionFragment", "Error estimating nutrition", t)
                    nutritionTextView.text = "Błąd podczas szacowania wartości odżywczych"
                    allergensTextView.text = "Błąd podczas analizy alergenów"
                }
            }
        )
    }

    private fun displayNutritionData(nutrition: GuessNutritionResponse) {
        val nutritionText = """
            Szacowane wartości odżywcze:
            
            • Kalorie: ${nutrition.calories.value.toInt()} ${nutrition.calories.unit}
            • Białko: ${nutrition.protein.value.toInt()} ${nutrition.protein.unit}
            • Węglowodany: ${nutrition.carbs.value.toInt()} ${nutrition.carbs.unit}
            • Tłuszcze: ${nutrition.fat.value.toInt()} ${nutrition.fat.unit}
        """.trimIndent()

        nutritionTextView.text = nutritionText
        allergensTextView.text = "Uwaga: Ta funkcja pokazuje tylko szacowane wartości odżywcze. Dokładna lista alergenów nie jest dostępna."
    }
}