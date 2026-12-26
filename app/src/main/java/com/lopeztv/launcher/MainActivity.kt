package com.lopeztv.launcher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var wallpaper: ImageView
    private val prefs by lazy { getSharedPreferences("lopez", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radius: Int, border: Boolean = false) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (border) setStroke(dp(3), Color.WHITE)
        }

    private fun label(size: Float) = TextView(this).apply {
        textSize = size
        setTextColor(Color.WHITE)
        setShadowLayer(8f, 0f, 2f, Color.BLACK)
    }

    private fun clock(format: String, size: Float) = TextClock(this).apply {
        format12Hour = format
        format24Hour = format
        textSize = size
        setTextColor(Color.WHITE)
        setShadowLayer(8f, 0f, 2f, Color.BLACK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaper = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaper)
        loadWallpaper()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(40), dp(24), dp(40), dp(24))
        }
        root.addView(column)

        val top = LinearLayout(this)
        val time = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        time.addView(clock("h:mm", 56f))
        time.addView(clock("EEEE, d 'de' MMMM", 16f))
        top.addView(time, LinearLayout.LayoutParams(0, -2, 1f))

        fun pill(name: String, action: () -> Unit) {
            val b = label(14f).apply {
                text = name
                background = shape(0x88222222.toInt(), 30)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                isFocusable = true
                setOnClickListener { action() }
                setOnFocusChangeListener { v, f ->
                    v.background = shape(0x88222222.toInt(), 30, f)
                }
            }
            top.addView(b, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
        }
        pill("Wi-Fi") { open(Settings.ACTION_WIFI_SETTINGS) }
        pill("Bluetooth") { open(Settings.ACTION_BLUETOOTH_SETTINGS) }
        pill("Ajustes") { open(Settings.ACTION_SETTINGS) }
        pill("Foto") { choosePhoto() }
        column.addView(top)

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val title = label(28f)
        column.addView(title)

        val dock = LinearLayout(this).apply { setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val pm = packageManager
        listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }
            .distinctBy { it.activityInfo.packageName }
            .filter {
                val p = it.activityInfo.packageName
                p != packageName && (!p.startsWith("com.amazon.") || p.contains("youtube"))
            }
            .sortedByDescending {
                val p = it.activityInfo.packageName
                p.contains("spotify") || p.contains("youtube")
            }
            .forEach { app ->
                val pkg = app.activityInfo.packageName
                val name = app.loadLabel(pm).toString()
                val banner = app.activityInfo.loadBanner(pm)
                    ?: app.activityInfo.applicationInfo.loadBanner(pm)
                val card = ImageView(this).apply {
                    setImageDrawable(banner ?: app.loadIcon(pm))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = shape(0xEE111111.toInt(), 14)
                    setPadding(dp(5), dp(5), dp(5), dp(5))
                    contentDescription = name
                    isFocusable = true
                    setOnClickListener {
                        val i = pm.getLeanbackLaunchIntentForPackage(pkg)
                            ?: pm.getLaunchIntentForPackage(pkg)
                        if (i != null) startActivity(i)
                    }
                    setOnFocusChangeListener { v, f ->
                        v.background = shape(0xEE111111.toInt(), 14, f)
                        val s = if (f) 1.1f else 1f
                        v.animate().scaleX(s).scaleY(s).setDuration(120).start()
                        if (f) title.text = name
                    }
                }
                dock.addView(card, LinearLayout.LayoutParams(dp(150), dp(86)).apply {
                    setMargins(dp(7), 0, dp(7), 0)
                })
            }

        val scroll = HorizontalScrollView(this).apply {
            background = shape(0x99222222.toInt(), 22)
            isHorizontalScrollBarEnabled = false
            addView(dock)
        }
        column.addView(scroll)
        setContentView(root)
        dock.getChildAt(0)?.requestFocus()
    }

    private fun open(action: String) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun loadWallpaper() {
        val options = BitmapFactory.Options().apply { inSampleSize = 1 }
        val path = prefs.getString("photo", null)
        if (path != null && File(path).exists()) {
            options.inJustDecodeBounds = true
            BitmapFactory.decodeFile(path, options)
            while (options.outWidth / options.inSampleSize > 1920) options.inSampleSize *= 2
            options.inJustDecodeBounds = false
            wallpaper.setImageBitmap(BitmapFactory.decodeFile(path, options))
        } else {
            val id = resources.getIdentifier("fondo", "drawable", packageName)
            if (id != 0) wallpaper.setImageResource(id)
        }
    }

    private fun choosePhoto() {
        val permission = Manifest.permission.READ_EXTERNAL_STORAGE
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(permission), 1)
            return
        }
        val photos = listOf(Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_PICTURES)
            .flatMap {
                Environment.getExternalStoragePublicDirectory(it).walk().maxDepth(3).toList()
            }
            .filter { it.extension.lowercase() in listOf("jpg", "jpeg", "png") }
        if (photos.isEmpty()) {
            Toast.makeText(this, "No hay fotos en Downloads ni Pictures", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Elige tu fondo")
            .setItems(photos.map { it.name }.toTypedArray()) { _, i ->
                prefs.edit().putString("photo", photos[i].absolutePath).apply()
                loadWallpaper()
            }
            .show()
    }
}
