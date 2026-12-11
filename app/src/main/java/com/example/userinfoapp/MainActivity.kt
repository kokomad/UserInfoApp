package com.example.userinfoapp

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var etName: EditText
    private lateinit var tvResult: TextView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var actions: View
    private var lastText: String = ""
    private var lat = 0.0
    private var lon = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        fused = LocationServices.getFusedLocationProviderClient(this)
        etName = findViewById(R.id.etName)
        tvResult = findViewById(R.id.tvResult)
        progress = findViewById(R.id.progress)
        actions = findViewById(R.id.actions)

        findViewById<MaterialButton>(R.id.btnSearch).setOnClickListener { search() }
        findViewById<MaterialButton>(R.id.btnGetLocation).setOnClickListener { getLocation() }
        findViewById<MaterialButton>(R.id.btnMap).setOnClickListener { openMap() }
        findViewById<MaterialButton>(R.id.btnCopy).setOnClickListener { copyText() }
        findViewById<MaterialButton>(R.id.btnShare).setOnClickListener { shareText() }

        etName.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_SEARCH) { search(); true } else false
        }
    }

    private fun search() {
        val name = etName.text.toString().trim()
        if (name.isEmpty()) {
            toast("أدخل الاسم أولاً")
            return
        }
        val q = Uri.encode(name)
        val url = when (findViewById<ChipGroup>(R.id.chipEngine).checkedChipId) {
            R.id.chipDuck -> "https://duckduckgo.com/?q=$q"
            R.id.chipFb -> "https://www.facebook.com/search/people/?q=$q"
            else -> "https://www.google.com/search?q=$q"
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("لا يوجد متصفح لفتح الرابط")
        }
    }

    private val permLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.any { it }) getLocation() else toast("يرجى السماح بالوصول للموقع")
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun getLocation() {
        if (!hasPermission()) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        progress.visibility = View.VISIBLE
        try {
            fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
                .addOnSuccessListener { loc ->
                    if (loc == null) {
                        progress.visibility = View.GONE
                        tvResult.text = "تعذر الحصول على الموقع، تأكد من تفعيل GPS"
                        return@addOnSuccessListener
                    }
                    lat = loc.latitude
                    lon = loc.longitude
                    val base = "خط العرض: $lat\nخط الطول: $lon\nالدقة: ${loc.accuracy.toInt()} متر"
                    showResult(base + "\nالعنوان: جارٍ الجلب...")
                    resolveAddress(base)
                }
                .addOnFailureListener {
                    progress.visibility = View.GONE
                    tvResult.text = "فشل تحديد الموقع"
                }
        } catch (e: SecurityException) {
            progress.visibility = View.GONE
            toast("لا توجد صلاحية للموقع")
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveAddress(base: String) {
        Thread {
            val addr = try {
                Geocoder(this, Locale("ar")).getFromLocation(lat, lon, 1)
                    ?.firstOrNull()?.getAddressLine(0)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                progress.visibility = View.GONE
                showResult(base + "\nالعنوان: " + (addr ?: "غير متاح"))
            }
        }.start()
    }

    private fun showResult(text: String) {
        lastText = text
        tvResult.text = text
        actions.visibility = View.VISIBLE
    }

    private fun openMap() {
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps?q=$lat,$lon"))
            )
        }
    }

    private fun copyText() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("location", lastText))
        toast("تم النسخ")
    }

    private fun shareText() {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$lastText\nhttps://www.google.com/maps?q=$lat,$lon")
        }
        startActivity(Intent.createChooser(i, "مشاركة الموقع"))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
