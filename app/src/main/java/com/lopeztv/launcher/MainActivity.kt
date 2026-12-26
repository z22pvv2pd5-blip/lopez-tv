package com.lopeztv.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.BLACK)
            setPadding(60, 40, 60, 40)
        }
        root.addView(TextClock(this).apply {
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "LOPEZ TV"
            textSize = 36f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun button(name: String, action: () -> Unit) {
            list.addView(Button(this).apply {
                text = name
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(600, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            .flatMap {
                packageManager.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(it), 0)
            }
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != packageName }
            .forEach { app ->
                val pkg = app.activityInfo.packageName
                button(app.loadLabel(packageManager).toString()) {
                    val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
                        ?: packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) startActivity(intent)
                }
            }
        button("Ajustes") { startActivity(Intent(Settings.ACTION_SETTINGS)) }

        root.addView(ScrollView(this).apply { addView(list) })
        setContentView(root)
        list.getChildAt(0)?.requestFocus()
    }
}
