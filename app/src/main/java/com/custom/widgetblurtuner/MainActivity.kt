package com.custom.widgetblurtuner

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    @SuppressLint("WorldReadableFiles")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = try {
            @Suppress("DEPRECATION")
            getSharedPreferences("blur_prefs", Context.MODE_WORLD_READABLE)
        } catch (e: SecurityException) {
            Toast.makeText(this, "Enable module in LSPosed Manager first!", Toast.LENGTH_LONG).show()
            getSharedPreferences("blur_prefs", Context.MODE_PRIVATE)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 72, 56, 56)
        }

        val title = TextView(this).apply {
            text = "One UI Home Widget Blur"
            textSize = 22f
        }

        val enableSwitch = MaterialSwitch(this).apply {
            text = "Enable Widget Blur Override"
            isChecked = prefs.getBoolean("enabled", true)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("enabled", isChecked).apply()
            }
        }

        val radiusLabel = TextView(this).apply {
            val saved = prefs.getInt("blur_radius", 85)
            text = "Blur Radius: ${saved}px"
            setPadding(0, 40, 0, 8)
        }

        val radiusSlider = Slider(this).apply {
            valueFrom = 0f
            valueTo = 250f
            stepSize = 5f
            value = prefs.getInt("blur_radius", 85).toFloat()
            addOnChangeListener { _, value, _ ->
                val intVal = value.toInt()
                radiusLabel.text = "Blur Radius: ${intVal}px"
                prefs.edit().putInt("blur_radius", intVal).apply()
            }
        }

        val satLabel = TextView(this).apply {
            val saved = prefs.getInt("saturation", 130)
            text = "Saturation: ${saved}%"
            setPadding(0, 40, 0, 8)
        }

        val satSlider = Slider(this).apply {
            valueFrom = 0f
            valueTo = 200f
            stepSize = 5f
            value = prefs.getInt("saturation", 130).toFloat()
            addOnChangeListener { _, value, _ ->
                val intVal = value.toInt()
                satLabel.text = "Saturation: ${intVal}%"
                prefs.edit().putInt("saturation", intVal).apply()
            }
        }

        val applyBtn = Button(this).apply {
            text = "Restart One UI Home to Apply"
            setOnClickListener {
                try {
                    Runtime.getRuntime().exec(arrayOf("su", "-c", "killall com.sec.android.app.launcher"))
                    Toast.makeText(this@MainActivity, "One UI Home restarted", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Root restart failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        root.addView(title)
        root.addView(enableSwitch)
        root.addView(radiusLabel)
        root.addView(radiusSlider)
        root.addView(satLabel)
        root.addView(satSlider)
        root.addView(applyBtn)
        setContentView(root)
    }
}
