package com.lopeztv.launcher

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File

// Permite leer la carátula de lo que suena
class MusicListener : NotificationListenerService()

class MainActivity : AppCompatActivity() {
    private lateinit var wallpaper: ImageView
    private val prefs by lazy { getSharedPreferences("lopez", MODE_PRIVATE) }
    private val cover by lazy { File(filesDir, "spotify.jpg") }
    private var current = ""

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

    private fun enter(view: View, delay: Long, fromY: Int) {
        view.alpha = 0f
        view.translationY = dp(fromY).toFloat()
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(600).start()
    }

    // Cambia el fondo con un fundido
    private fun background(key: String, image: () -> Drawable?) {
        if (key == current) return
        current = key
        wallpaper.animate().cancel()
        wallpaper.animate().alpha(0.15f).setDuration(150).withEndAction {
            wallpaper.setImageDrawable(image())
            wallpaper.animate().alpha(1f).setDuration(350).start()
        }.start()
    }

    private fun photo(): Drawable? {
        val path = prefs.getString("photo", null)
        if (path != null && File(path).exists()) {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(path, o)
            o.inSampleSize = 1
            while (o.outWidth / o.inSampleSize > 1920) o.inSampleSize *= 2
            o.inJustDecodeBounds = false
            return BitmapDrawable(resources, BitmapFactory.decodeFile(path, o))
        }
        val id = resources.getIdentifier("fondo", "drawable", packageName)
        return if (id != 0) getDrawable(id) else null
    }

    // Degradado con el color del icono de cada app
    private fun gradient(icon: Drawable): Drawable {
        val pixel = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val old = icon.copyBounds()
        icon.setBounds(0, 0, 1, 1)
        icon.draw(Canvas(pixel))
        icon.bounds = old
        val color = pixel.getPixel(0, 0) or 0xFF000000.toInt()
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(color, Color.BLACK))
    }

    // Guarda la carátula actual de Spotify y devuelve el nombre de la canción
    private fun readSpotify(): String? = try {
        val manager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        val data = manager.getActiveSessions(ComponentName(this, MusicListener::class.java))
            .firstOrNull { it.packageName.contains("spotify") }?.metadata
        val art = data?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: data?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (art != null) {
            cover.outputStream().use { art.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val song = data?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (song != null) prefs.edit().putString("song", song).apply()
        prefs.getString("song", null)
    } catch (e: SecurityException) {
        null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        build()
    }

    override fun onResume() {
        super.onResume()
        readSpotify()
        current = ""
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
    }

    private fun build() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaper = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setColorFilter(Color.argb(70, 0, 0, 0))
            setImageDrawable(photo())
        }
        root.addView(wallpaper)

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
        enter(time, 200, -30)

        var first: View? = null
        fun pill(name: String, action: () -> Unit) {
            val b = label(14f).apply {
                text = name
                background = shape(0x88222222.toInt(), 30)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                isFocusable = true
                setOnClickListener { action() }
                setOnFocusChangeListener { v, f ->
                    v.background = shape(0x88222222.toInt(), 30, f)
                    if (f) background("photo") { photo() }
                }
            }
            if (first == null) first = b
            top.addView(b, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
        }
        pill("Wi-Fi") { open(Settings.ACTION_WIFI_SETTINGS) }
        pill("Bluetooth") { open(Settings.ACTION_BLUETOOTH_SETTINGS) }
        pill("Ajustes") { open(Settings.ACTION_SETTINGS) }
        pill("Foto") { choosePhoto() }
        column.addView(top)

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val title = label(28f).apply { maxLines = 1 }
        column.addView(title)

        val dock = LinearLayout(this).apply { setPadding(dp(16), dp(14), dp(16), dp(14)) }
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
                val icon = app.loadIcon(pm)
                val banner = app.activityInfo.loadBanner(pm)
                    ?: app.activityInfo.applicationInfo.loadBanner(pm)
                val card = ImageView(this).apply {
                    setImageDrawable(banner ?: icon)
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
                        val s = if (f) 1.15f else 1f
                        v.animate().scaleX(s).scaleY(s).setStartDelay(0).setDuration(150).start()
                        if (!f) return@setOnFocusChangeListener
                        title.text = name
                        if (pkg.contains("spotify")) {
                            val song = readSpotify()
                            if (song != null) title.text = "$name  •  $song"
                        }
                        background(pkg) {
                            if (pkg.contains("spotify") && cover.exists())
                                Drawable.createFromPath(cover.path)
                            else gradient(icon)
                        }
                    }
                }
                dock.addView(card, LinearLayout.LayoutParams(dp(150), dp(86)).apply {
                    setMargins(dp(8), 0, dp(8), 0)
                })
            }

        val scroll = HorizontalScrollView(this).apply {
            background = shape(0x99222222.toInt(), 22)
            isHorizontalScrollBarEnabled = false
            addView(dock)
        }
        column.addView(scroll)
        enter(scroll, 400, 60)
        setContentView(root)
        first?.requestFocus()
    }

    private fun open(action: String) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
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
                current = ""
                background("photo") { photo() }
            }
            .show()
    }
}
