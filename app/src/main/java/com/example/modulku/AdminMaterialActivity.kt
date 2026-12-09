package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Category
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminMaterialActivity : AppCompatActivity() {

    private lateinit var classContainer: LinearLayout
    private var categories: List<Category> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_material)

        classContainer = findViewById(R.id.classContainer)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        loadCategories()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        loadCategories()
    }

    private fun loadCategories() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getCategories(all = 1)
                if (res.isSuccessful && res.body() != null) {
                    categories = res.body()!!.data
                    renderCategories()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminMaterialActivity, res)) return@launch
                    Toast.makeText(this@AdminMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminMaterialActivity,
                    "Gagal memuat daftar kategori: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun renderCategories() {
        classContainer.removeAllViews()

        if (categories.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Belum ada kategori di server. Tambahkan kategori terlebih dahulu."
                textSize = 14f
                setTextColor(Color.rgb(85, 89, 101))
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = getDrawable(R.drawable.bg_home_card)
            }
            classContainer.addView(emptyTv)
            return
        }

        categories.forEach { category ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(16), 0)
                background = getDrawable(R.drawable.bg_home_card)
                isClickable = true
                isFocusable = true
            }

            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_book)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = getDrawable(R.drawable.bg_admin_icon)
                contentDescription = null
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            }

            val name = TextView(this).apply {
                text = category.name
                textSize = 16f
                setTextColor(Color.rgb(32, 33, 39))
                typeface = ResourcesCompat.getFont(this@AdminMaterialActivity, R.font.poppins_semibold)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(16)
                }
            }

            val arrow = TextView(this).apply {
                text = "→"
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(32, 33, 39))
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(48))
            }

            card.addView(icon)
            card.addView(name)
            card.addView(arrow)

            card.setOnClickListener {
                startActivity(Intent(this, AdminSubjectActivity::class.java).apply {
                    putExtra("CATEGORY_ID", category.id)
                    putExtra("CATEGORY_NAME", category.name)
                })
            }

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(80)
            ).apply { bottomMargin = dp(16) }

            classContainer.addView(card, cardParams)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
