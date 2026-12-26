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

// Lluvia suave sobre el fondo
class RainView(context: android.content.Context) : View(context) {
    private val paint = android.graphics.Paint().apply {
        color = Color.argb(70, 255, 255, 255)
        strokeWidth = 2f
    }
    private val drops = Array(70) {
        floatArrayOf(Math.random().toFloat(), Math.random().toFloat(), 0.006f + Math.random().toFloat() * 0.01f)
    }

    override fun onDraw(canvas: Canvas) {
        for (d in drops) {
            d[1] = (d[1] + d[2]) % 1f
            val x = d[0] * width
            val y = d[1] * height
            canvas.drawLine(x, y, x - 6f, y + 34f, paint)
        }
        postInvalidateOnAnimation()
    }
}

class MainActivity : AppCompatActivity() {
    private lateinit var greeting: TextView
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

    // Cristal líquido: brillo arriba y abajo, borde de luz
    private fun liquid(radius: Int, strong: Boolean) =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (strong) intArrayOf(0xD9FFFFFF.toInt(), 0x55FFFFFF, 0xA6FFFFFF.toInt())
            else intArrayOf(0x66FFFFFF, 0x26FFFFFF, 0x40FFFFFF)
        ).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(if (strong) 2 else 1), if (strong) Color.WHITE else 0x99FFFFFF.toInt())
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
        if (song != null) prefs.edit().putString("song", song)
            .putString("artist", data?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "").apply()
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
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        greeting.text = when (hour) {
            in 5..11 -> "BUENOS DÍAS"
            in 12..18 -> "BUENAS TARDES"
            else -> "BUENAS NOCHES"
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
    }

    private fun build() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        wallpaper = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setColorFilter(Color.argb(30, 0, 0, 0))
            setImageDrawable(photo())
        }
        current = "photo"
        root.addView(wallpaper)
        // Zoom lento del fondo
        listOf("scaleX", "scaleY").forEach {
            android.animation.ObjectAnimator.ofFloat(wallpaper, it, 1f, 1.1f).apply {
                duration = 18000
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
                start()
            }
        }
        root.addView(RainView(this))

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(40), dp(24), dp(40), dp(24))
        }
        root.addView(column)

        val top = LinearLayout(this)
        val time = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        greeting = label(13f).apply { letterSpacing = 0.2f }
        time.addView(greeting)
        val hourRow = LinearLayout(this)
        hourRow.addView(clock("h:mm", 52f))
        hourRow.addView(clock(" a", 18f))
        time.addView(hourRow)
        time.addView(clock("EEEE, d 'de' MMMM", 15f))
        top.addView(time, LinearLayout.LayoutParams(0, -2, 1f))
        enter(time, 200, -30)

        fun pill(name: String, action: () -> Unit) {
            val b = label(14f).apply {
                text = name
                background = shape(Color.WHITE, 30)
                setTextColor(Color.BLACK)
                setShadowLayer(0f, 0f, 0f, 0)
                setPadding(dp(16), dp(11), dp(16), dp(11))
                isFocusable = true
                setOnClickListener { action() }
                setOnFocusChangeListener { v, f ->
                    v.background = shape(if (f) 0xFF0A84FF.toInt() else Color.WHITE, 30, f)
                    setTextColor(if (f) Color.WHITE else Color.BLACK)
                    val s = if (f) 1.1f else 1f
                    v.animate().scaleX(s).scaleY(s).setStartDelay(0).setDuration(150).start()
                    if (f) background("photo") { photo() }
                }
            }
            enter(b, 300L + top.childCount * 100L, -40)
            top.addView(b, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
        }
        pill("📶  Wi-Fi") { open(Settings.ACTION_WIFI_SETTINGS) }
        pill("🎧  Bluetooth") { open(Settings.ACTION_BLUETOOTH_SETTINGS) }
        pill("⚙️  Ajustes") { open(Settings.ACTION_SETTINGS) }
        pill("🖼️  Foto") { choosePhoto() }
        column.addView(top)

        column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        val art = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val songText = label(22f).apply { maxLines = 2 }
        val artistText = label(15f)
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, 0, 0)
            addView(label(12f).apply { text = "ESCUCHASTE RECIENTEMENTE" })
            addView(songText)
            addView(artistText)
        }
        val player = LinearLayout(this).apply {
            background = shape(0xF21C1C1E.toInt(), 28)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            gravity = android.view.Gravity.CENTER_VERTICAL
            visibility = View.INVISIBLE
            addView(art, LinearLayout.LayoutParams(dp(130), dp(130)))
            addView(info, LinearLayout.LayoutParams(dp(300), -2))
        }
        column.addView(player, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(12) })
        val title = label(30f).apply { maxLines = 1 }
        column.addView(title)

        val dock = LinearLayout(this).apply { setPadding(dp(16), dp(18), dp(16), dp(18)) }
        val lens = View(this).apply {
            background = liquid(34, true)
            visibility = View.INVISIBLE
        }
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
                val picture = ImageView(this).apply {
                    setImageDrawable(banner ?: icon)
                    scaleType = if (banner != null) ImageView.ScaleType.CENTER_CROP
                        else ImageView.ScaleType.FIT_CENTER
                    val inside = if (banner != null) 0 else dp(10)
                    setPadding(inside, inside, inside, inside)
                    background = shape(Color.WHITE, 26)
                    clipToOutline = true
                }
                val card = FrameLayout(this).apply {
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                    addView(picture)
                    contentDescription = name
                    isFocusable = true
                    setOnClickListener {
                        val i = pm.getLeanbackLaunchIntentForPackage(pkg)
                            ?: pm.getLaunchIntentForPackage(pkg)
                        if (i != null) startActivity(i)
                    }
                    setOnFocusChangeListener { v, f ->
                        if (f) v.post {
                            // El lente se estira y se desliza hasta la app
                            val x = (v.left - (dp(208) - v.width) / 2).toFloat()
                            if (lens.visibility != View.VISIBLE) {
                                lens.x = x
                                lens.visibility = View.VISIBLE
                            }
                            lens.scaleX = 1.3f
                            lens.scaleY = 0.85f
                            lens.animate().x(x).scaleX(1f).scaleY(1f).setDuration(380)
                                .setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).start()
                        } else v.post {
                            if (!dock.hasFocus()) lens.visibility = View.INVISIBLE
                        }
                        val s = if (f) 1.15f else 1f
                        v.animate().scaleX(s).scaleY(s).translationY(if (f) -dp(6).toFloat() else 0f)
                            .setStartDelay(0).setDuration(300)
                            .setInterpolator(android.view.animation.OvershootInterpolator(2.5f)).start()
                        if (!f) return@setOnFocusChangeListener
                        title.text = name
                        enter(title, 0, 14)
                        val song = if (pkg.contains("spotify")) readSpotify() else null
                        if (song != null && cover.exists()) {
                            songText.text = song
                            artistText.text = prefs.getString("artist", "")
                            art.setImageBitmap(BitmapFactory.decodeFile(cover.path))
                            player.visibility = View.VISIBLE
                            enter(player, 0, 30)
                            background("cover$song") { Drawable.createFromPath(cover.path) }
                        } else {
                            player.visibility = View.INVISIBLE
                            background("photo") { photo() }
                        }
                    }
                }
                dock.addView(card, LinearLayout.LayoutParams(dp(172), dp(98)).apply {
                    setMargins(dp(10), 0, dp(8), 0)
                })
            }

        val scroll = HorizontalScrollView(this).apply {
            clipToPadding = false
            isHorizontalScrollBarEnabled = false
            addView(FrameLayout(this@MainActivity).apply {
                clipChildren = false
                addView(lens, FrameLayout.LayoutParams(dp(208), dp(120)).apply { topMargin = dp(1) })
                addView(dock)
            })
            background = liquid(40, false)
        }
        column.addView(scroll)
        enter(scroll, 400, 60)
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
